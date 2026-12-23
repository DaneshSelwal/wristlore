# /// script
# requires-python = ">=3.12"
# dependencies = ["pillow>=12.2"]
# ///
"""Local stdio MCP. Never accept adb commands, paths outside the inbox, or secrets."""
import base64
import io
import ipaddress
import json
import os
from pathlib import Path
import re
import secrets
import stat
import subprocess
import sys

from PIL import Image, ImageDraw, ImageOps

ROOT = Path(os.environ.get("WRISTLORE_IMAGES", Path.home() / "WristloreImages"))
URI = "content://io.github.daneshselwal.cmfcompanion.wallpaper"
LIMIT = 16 * 1024 * 1024
GUIDE = ("With permission, enable Developer options → Wireless debugging → Pair device "
         "with pairing code. Run adb pair IP:PAIR_PORT privately in a terminal. Enter the "
         "code only at the prompt. Use the main screen's IP:PORT for connect_phone. "
         "Disable debugging and forget the computer afterwards.")


def photo(filename):
    if not re.fullmatch(r"[\w][\w .-]{0,150}\.(?:png|jpe?g)", filename, re.I):
        raise ValueError
    fd = os.open(ROOT / filename, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    with os.fdopen(fd, "rb") as stream:
        meta = os.fstat(fd)
        if not stat.S_ISREG(meta.st_mode) or meta.st_size > LIMIT:
            raise ValueError
        raw = stream.read(LIMIT + 1)
    if len(raw) > LIMIT:
        raise ValueError
    with Image.open(io.BytesIO(raw), formats=["JPEG", "PNG"]) as im:
        if im.width * im.height > 40_000_000 or getattr(im, "is_animated", False):
            raise ValueError
        oriented = ImageOps.exif_transpose(im).convert("RGBA")
        flat = Image.new("RGB", oriented.size)
        flat.paste(oriented, mask=oriented.getchannel("A"))
        return flat


def crop(image, zoom=1, x=.5, y=.5):
    side = max(1, int(min(image.size) / zoom))
    left, top = int((image.width-side)*x), int((image.height-side)*y)
    return image.crop((left, top, left+side, top+side)).resize((466, 466), Image.Resampling.LANCZOS)


def preview(image):
    im = image.convert("RGBA")
    draw = ImageDraw.Draw(im)
    bars = [(9,5,43,12),(38,9,45,39),(38,41,45,71),(9,68,43,75),
            (7,41,14,71),(7,9,14,39),(9,36,43,43)]
    left = 120
    for mask in (6, 63, None, 63, 127):
        boxes = [(5,24,13,32),(5,48,13,56)] if mask is None else [
            box for i, box in enumerate(bars) if mask & (1 << i)]
        for pad, color in ((2, "black"), (0, "white")):
            for l, t, r, b in boxes:
                draw.rectangle((left+l-pad,193+t-pad,left+r+pad-1,193+b+pad-1), color)
        left += 18 if mask is None else 52
    alpha = Image.new("L", im.size)
    ImageDraw.Draw(alpha).ellipse((0, 0, 465, 465), 255)
    im.putalpha(alpha)
    output = io.BytesIO()
    im.save(output, "PNG")
    return {"type": "image", "mimeType": "image/png",
            "data": base64.b64encode(output.getvalue()).decode()}


def adb(*args, data=b""):
    proc = subprocess.run(["adb", *args], input=data, capture_output=True, timeout=20, check=True)
    return proc.stdout.decode(errors="replace")


def state(serial, method, request=None):
    args = ["-s", serial, "shell", "-T", "content", "call", "--uri", URI, "--method", method]
    if request:
        args += ["--arg", request]
    out = adb(*args)
    found = re.search(r"\bwristlore=(connected|disconnected|unknown|receiving|pending|"
                      r"uploading|cancelled|installed|expired|failed)\b", out)
    if not found:
        raise ValueError
    return found[1]


SERIAL = r"[A-Za-z0-9][A-Za-z0-9_.:-]{0,127}"
PHONE = {"serial": {"type": "string", "pattern": "^" + SERIAL + "$"}}
FILE = {"filename": {"type": "string", "description": "JPEG or PNG basename in WristloreImages"}}
CROP = {**FILE, **{k: {"type": "number", "minimum": lo, "maximum": hi, "default": default}
                   for k, lo, hi, default in (("zoom",1,4,1), ("x",0,1,.5), ("y",0,1,.5))}}
TOOLS = {
    "pairing_guide": ("Show private pairing instructions. Never ask for a code.", {}),
    "list_phones": ("List adb serials and authorization state with user permission.", {}),
    "connect_phone": ("Connect an already paired phone with explicit permission.",
                      {"endpoint": {"type": "string", "pattern": r"^[0-9.]{7,15}:[0-9]{1,5}$"}}),
    "phone_status": ("Check app reachability and existing watch link.", PHONE),
    "validate_image": ("Validate a local still photo and return dimensions.", FILE),
    "preview_wallpaper": ("Show a round photo crop with sample time. x and y position the crop.", CROP),
    "send_wallpaper": ("With permission stage a crop for phone approval. Experimental, may restart "
                       "watch and clear daily counters. No automatic installation.", {**PHONE, **CROP}),
    "wallpaper_result": ("Check a staged request on this phone.",
                         {**PHONE, "request": {"type": "string", "pattern": "^[a-f0-9]{32}$"}}),
}


def required(props):
    return [key for key, spec in props.items() if "default" not in spec]


def call(name, args):
    props = TOOLS[name][1]
    if not isinstance(args, dict) or args.keys() - props.keys() or set(required(props)) - args.keys():
        raise ValueError
    for key, value in args.items():
        spec = props[key]
        if spec["type"] == "string":
            if not isinstance(value, str) or not re.fullmatch(spec.get("pattern", ".{1,160}"), value):
                raise ValueError
        elif type(value) not in (int, float) or not spec["minimum"] <= value <= spec["maximum"]:
            raise ValueError
    if name == "pairing_guide":
        return GUIDE
    if name == "list_phones":
        return re.findall(r"^(" + SERIAL + r")[ \t]+(device|offline|unauthorized)\s*$", adb("devices"), re.M)
    if name == "connect_phone":
        ip, port = args["endpoint"].split(":")
        address = ipaddress.IPv4Address(ip)
        if not 1 <= int(port) <= 65535 or not any(address in ipaddress.ip_network(net)
                for net in ("10.0.0.0/8","172.16.0.0/12","192.168.0.0/16")):
            raise ValueError
        if not adb("connect", args["endpoint"]).startswith(("connected to ", "already connected to ")):
            raise ValueError
        return "Connected"
    if name == "phone_status":
        return {"app": "reachable", "watch": state(args["serial"], "status")}
    if name == "wallpaper_result":
        return state(args["serial"], "result", args["request"])
    image = photo(args["filename"])
    if name == "validate_image":
        return {"width": image.width, "height": image.height}
    result = crop(image, **{k: args[k] for k in ("zoom","x","y") if k in args})
    if name == "preview_wallpaper":
        return preview(result)
    if name != "send_wallpaper":
        raise ValueError
    request = secrets.token_hex(16)
    serial = args["serial"]
    state(serial, "status")
    adb("-s", serial, "shell", "-T", "content", "write", "--uri", URI + "/" + request,
        data=result.tobytes())
    return {"request": request, "state": state(serial, "result", request),
            "next": "Open Wallpaper on the phone, review the request and confirm there. "
                    "Unknown means check the app, including for another pending image."}


def respond(msg):
    if not isinstance(msg, dict) or msg.get("jsonrpc") != "2.0":
        return {"jsonrpc": "2.0", "id": None, "error": {"code": -32600, "message": "Invalid request"}}
    if "id" not in msg:
        return None
    reply = {"jsonrpc": "2.0", "id": msg["id"]}
    method, params = msg.get("method"), msg.get("params", {})
    if method == "initialize":
        reply["result"] = {"protocolVersion": "2025-06-18", "capabilities": {"tools": {}},
                           "serverInfo": {"name": "wristlore", "version": "0.1.0"}}
    elif method == "ping":
        reply["result"] = {}
    elif method == "tools/list":
        reply["result"] = {"tools": [
            {"name": k, "description": desc, "inputSchema": {"type": "object", "properties": props,
             "required": required(props), "additionalProperties": False}} for k,(desc,props) in TOOLS.items()]}
    elif method == "tools/call":
        try:
            value = call(params["name"], params.get("arguments", {}))
            content = value if isinstance(value, dict) and value.get("type") == "image" else {
                "type": "text", "text": value if isinstance(value, str) else json.dumps(value)}
            reply["result"] = {"content": [content]}
        except Exception:
            reply["result"] = {"isError": True, "content": [{"type": "text", "text":
                "Request failed. Check arguments, photo format and size, adb pairing and Wristlore app."}]}
    else:
        reply["error"] = {"code": -32601, "message": "Unknown method"}
    return reply


if __name__ == "__main__":
    for line in sys.stdin.buffer:
        try:
            response = respond(json.loads(line))
        except (ValueError, RecursionError, UnicodeError):
            response = {"jsonrpc": "2.0", "id": None, "error": {"code": -32700, "message": "Parse error"}}
        if response is not None:
            print(json.dumps(response), flush=True)
