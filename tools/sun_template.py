"""Edit the supplied Claude Sun 6 resources offline, preserving widget structure."""
import argparse
import ctypes
import ctypes.util
import hashlib
from pathlib import Path
import secrets

from PIL import Image
from cmfwatch import watchface as wf

SOURCE = Path(__file__).resolve().parents[1] / "android/app/src/main/assets/faces/ClaudeSun.bin"
DIGEST = "1cc1a7862272d07a442afaf782a4ff81452bae0566675a1ba7a00639c7f2db66"
LAYERS = {
    "preview": [0], "always-on-background": [1], "always-on-preview": [89],
    "day-character": range(153, 213), "clouds": range(237, 264),
    "night-character": range(264, 324), "day-scene": [324], "night-scene": [325],
    "sun": range(326, 387), "moon": range(387, 448), "always-on-character": [534],
}
SLOTS = {f"{layer}-{n:02}.png": i for layer, indices in LAYERS.items()
         for n, i in enumerate(indices)}


def original():
    data = SOURCE.read_bytes()
    if hashlib.sha256(data).hexdigest() != DIGEST:
        raise ValueError("Expected unchanged Claude Sun 6 from 58932c5")
    return wf.parse(data)


def compress(raw):
    try:
        return wf.lz4_compress(raw)
    except ModuleNotFoundError:
        # Homebrew / system liblz4 also supports the watch's raw block format.
        path = ctypes.util.find_library("lz4")
        if not path and Path("/opt/homebrew/lib/liblz4.dylib").is_file():
            path = "/opt/homebrew/lib/liblz4.dylib"
        if not path:
            raise RuntimeError("Install python lz4 or system liblz4") from None
        lib = ctypes.CDLL(path)
        dst = ctypes.create_string_buffer(lib.LZ4_compressBound(len(raw)))
        size = lib.LZ4_compress_HC(raw, dst, len(raw), len(dst), 12)
        if not size or wf.lz4_decompress(dst.raw[:size], len(raw)) != raw:
            raise ValueError("Bad compressed block")
        return dst.raw[:size]


def export(folder):
    face = original()
    folder.mkdir(parents=True, exist_ok=False)
    for filename, index in SLOTS.items():
        face.resources[index].image().save(folder / filename)


def build(folder):
    face = original()
    files = sorted(folder.glob("*.png"))
    if not files:
        raise ValueError("Supply edited PNG layers")
    changed = False
    for path in files:
        if path.name not in SLOTS:
            raise ValueError(f"Unknown layer {path.name}")
        r = face.resources[SLOTS[path.name]]
        with Image.open(path, formats=["PNG"]) as im:
            if im.size != (r.w, r.h) or im.is_animated:
                raise ValueError(f"{path.name} requires a still {r.w} × {r.h} PNG")
            if im.convert("RGBA").tobytes() == r.image().tobytes():
                continue
            raw = wf.encode(im, r.cf)
        if raw == wf.lz4_decompress(r.data, len(raw)):
            continue
        data = compress(raw)
        if len(data) + 8 > 65535:
            raise ValueError(f"Simplify {path.name} to fit its 16-bit size entry")
        r.data = data
        changed = True
    if not changed:
        raise ValueError("No changed pixels")
    name = "Sun " + secrets.token_hex(5)
    while wf.dial_id(name) == wf.dial_id(face.name):
        name = "Sun " + secrets.token_hex(5)
    face.set_name(name)
    package = face.build()
    parsed = wf.parse(package)
    if parsed.name != name or parsed.build() != package:
        raise ValueError("Variant failed round trip")
    return package


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    parser.add_argument("--output", type=Path, help="Write a new .bin instead of exporting PNGs")
    args = parser.parse_args()
    if args.output is None:
        export(args.folder)
    else:
        blob = build(args.folder)
        with args.output.open("xb") as stream:
            stream.write(blob)
        name = wf.parse(blob).name
        print(f"{name}, id {wf.dial_id(name)}. Experimental. May restart the watch.")
