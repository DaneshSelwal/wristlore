"""Audit the installed gallery inputs against Sun 6. No device activity."""
from pathlib import Path
import struct
from PIL import Image, ImageSequence
from sun_scenes import SCENES, original, wf, studio, renderer

root = Path(__file__).resolve().parents[1]
assets = root/'wristlore-lite/app/src/main/assets'
out = root/'wallpapers'
ref = original()
base = ref.tree[0].children


def bindings(group):
    return [n.value[13] for n in group.walk() if n.tag==1 and n.ref and n.value[13]]


def signature(n):
    if n.ref:
        # Position and resource offsets can change. The selector, limits,
        # number of frames, visibility conditions and formatting must match.
        return (n.tag, n.value[4:n.ref[0]], len(n.ref[2]))
    if n.children:
        return (n.tag, tuple(signature(c) for c in n.children))
    return (n.tag,n.value)


def table(name,face):
    nodes = face.tree[0].children
    assert len(nodes)>=32 and len(face.resources)<=535
    assert [signature(n) for n in nodes[1:32]] == [signature(n) for n in base[1:]]
    assert signature(face.tree[1]) == signature(ref.tree[1])
    assert face.header[8:23].rstrip(b'\0') == nodes[0].value.rstrip(b'\0')
    def conditions(i):
        return [n.value for n in nodes[i].walk() if n.tag==2]
    print(f"\n## {name} · {face.name}\n")
    print(f"{len(face.resources)} pictures · ID {wf.dial_id(face.name)}\n")
    print("| Live field | Watch selector (hex) | Sun 6 match |\n|---|---|---|")
    for label,index,part in [
        ("Hour",11,0),("Minute",11,1),("Date",9,0),("Weekday",10,0),
        ("Weather icon",12,-1),("Temperature",12,0),("Sleep hours",30,0),
        ("Sleep minutes",31,0),("Distance",13,None),("Steps",22,0),
        ("Sun path",4,0),("Moon path",5,0),("Seconds, day",7,0),("Seconds, night",8,0)]:
        vals = bindings(nodes[index])
        if part is not None: vals = [vals[part]]
        print(f"| {label} | "+", ".join(f"{v:02X}" for v in vals)+" | Yes |")
    for i in (2,3):
        test, = conditions(i)
        assert test[2:]==bytes([1,0,0,0]) and test==conditions(i+2)[0]==conditions(i+5)[0]
        print(f"| {'Day' if i==2 else 'Night'} switch | {test[1]:02X} = 0 | Yes |")
    assert conditions(13)[0][1]==0x79 and conditions(22)[0][1]==0x7a
    print("\nThe distance and steps slots use the original 79 and 7A conditions. All alternative data rows also match.")
    for i in (7,8):
        st=nodes[i].children[0]
        refs=st.ref[2]
        assert len(refs)==60
        if name!='Sun 6':
            assert len({face.resources[j].data for j in refs})==60
        if name in ("Alpine","Cosmos","Lagoon"):
            # Leftmost clock boundary x=196, top of animation y=150.
            r = face.resources[refs[0]]
            def clock_pixels(j):
                b=wf.lz4_decompress(face.resources[j].data,2*r.w*r.h)
                return b''.join(b[2*(r.w*y+196):2*r.w*(y+1)] for y in range(80))
            assert len({clock_pixels(j) for j in refs})==1
    tile=face.resources[nodes[7].children[0].ref[2][0]]
    cost=wf.raw_size(tile.cf,tile.w,tile.h)
    print(f"\nActive character tile {tile.w} × {tile.h}, cf{tile.cf}, {cost:,} bytes per tick.")
    if name=="Nimbus":
        tracks={}
        for group in nodes[32:]:
            st,cond=group.children
            assert group.tag==48 and cond.tag==2
            assert st.value[13:18]==bytes([15,0,60,0,0])
            assert cond.value[:3]==bytes([1,48,1]) and cond.value[4:]==bytes(2)
            code=cond.value[3]
            assert len(st.ref[2])==60
            tracks.setdefault(code,[]).append(st)
        codes=[c for v in studio.WEATHER.values() for c in v]
        assert len(codes)==len(set(codes)) and set(codes)==set(tracks)
        print("\nEach supported weather code selects a single five-sprite group. Unknown codes have no moving weather.\n")
        print("| Condition | CMF codes | Cloud pass | Peak bytes per tick |")
        print("|---|---|---:|---:|")
        for kind,values in studio.WEATHER.items():
            peak=0
            for code in values:
                group=tracks[code]
                assert len(group)==5
                period=studio.CLOUD_PERIOD[kind]
                cloud=group[0].ref[2]
                assert next(n for n in range(1,60) if cloud[n:]==cloud[:-n])==period
                for t in range(60):
                    total=cost
                    for i,st in enumerate(group):
                        r=face.resources[st.ref[2][t]]
                        x,y=struct.unpack_from("<hh",st.value)
                        assert r.cf==5 and (r.w,r.h)==(
                            (174,34) if not i else (64,24) if kind in studio.HORIZONTAL else (24,64))
                        assert x>=0 and y>=0 and x+r.w<=466
                        # Guard the clock box [196,444) x [150,230) and
                        # everything from the date row down on the right.
                        assert y+r.h<=150 or x+r.w<=196
                        assert y+r.h<286
                        total+=wf.raw_size(r.cf,r.w,r.h)
                    peak=max(peak,total)
                    assert total<=109440
            print(f"| {kind} | {', '.join(map(str,values))} | {period} s | {peak:,} |")


def check_minimal():
    from minimal_previews import LITE, render, tick_rate, KEY, STUDIES
    def fields(group):
        # Exclude layout bounds and outer visibility. Preserve conditions
        # on individual fields, including missing temperature handling.
        return [signature(c) for c in group.children if c.tag not in (72,2)]

    for name in LITE:
        data=(assets/"faces"/f"{name}.bin").read_bytes()
        face=wf.parse(data)
        assert face.name==name and face.build()==data and len(face.resources)<200
        groups=face.tree[0].children
        for current,source in ((4,11),(7,11),(8,9),(9,10),(10,12),(11,22)):
            assert fields(groups[current])==fields(base[source])
        assert all(c.tag!=2 for g in groups[8:] for c in g.children)
        for night,mode in enumerate(("day","night")):
            assert tick_rate(face,night)<36480
            frames=render(name,face,night)
            still=out/"minimal"/f"{name}-{mode}.png"
            with Image.open(still) as png:
                assert png.tobytes()==frames[KEY[list(STUDIES).index(name)][night]].tobytes()
            if not night:
                assert still.read_bytes()==(assets/"faces"/f"{name}.png").read_bytes()
            preview=assets/"previews"/(name+("-night" if night else "")+".gif")
            assert preview.read_bytes()==still.with_suffix(".gif").read_bytes()
            with Image.open(preview) as gif:
                assert gif.size==(466,466) and gif.info["loop"]==0 and gif.n_frames>1
                delays=[f.info["duration"] for f in ImageSequence.Iterator(gif)]
                assert sum(delays)==60000 and all(d>0 and d%1000==0 for d in delays)


if __name__=="__main__":
    check_minimal()
    print("""# Sun gallery binary audit

Generated by tools/check_scenes.py. Fields are compared against the supplied
Sun 6 binary, including conditions and number formatting. The GIFs show sample
values. The watch resolves the selectors. These checks do not establish firmware
behavior, availability of readings, or restart safety. Pulse is the intentionally
isolated seconds test, outside the live gallery comparison.

## Decoded picture bytes at one tick per second

| Face | Character | Weather movement | Combined maximum |
|---|---:|---:|---:|
| Sun 6 | 190 × 192 × 3 | 0 | 109,440 B |
| Sun 8 (source estimate) | 190 × 192 × 3 | 400 × 136 × 3 | 272,640 B |
| Claude Sky (Nimbus) | 190 × 192 × 2 | (174 × 34 + 4 × 24 × 64) × 3 | 109,140 B |

This counts raw pixels for one active character and one active condition.
Nimbus uses one drifting cloud and four phase-shifted effects. The estimate
excludes static art, caching,
compositing, buffers and other firmware costs. Commit 8bfebc9 supplies the Sun 8
generator but its bundled ClaudeSun.bin is still Sun 6. Smaller tiles do not
rule out the earlier restarts. Sun 8 reportedly restarted after 19 seconds.
Wind uses code 21. The existing WMO mapper does not emit it. Live weather
depends on the codes the phone actually supplies. Lite does not send weather.
""")
    table("Sun 6",ref)
    for name in SCENES:
        data=(out/f"{name}.bin").read_bytes()
        assert (assets/'faces'/f'{name}.bin').read_bytes()==data
        face=wf.parse(data)
        assert face.build()==data
        if name!="Pulse": table(name,face)
    for file in out.glob('*.gif'):
        assert file.read_bytes()==(assets/'previews'/file.name).read_bytes()
        with Image.open(file) as gif:
            assert gif.n_frames==60 and gif.size==(466,466)
            assert all(frame.info["duration"]==1000 for frame in ImageSequence.Iterator(gif))
