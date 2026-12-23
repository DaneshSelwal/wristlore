"""Three illustrated Claude Sun 6 variants and an independent seconds probe.

Run with the repository environment, Pillow and liblz4. No device I/O.
"""
import argparse
from functools import lru_cache
from hashlib import sha256
from math import sin, cos, pi, tau
from pathlib import Path
import random
import struct

from PIL import Image, ImageDraw
import make_animated_face as sun
import sun_studio as studio
from sun_template import compress, original, wf

S = 466
BOX = (0, 150, 240, 396)
SCENES = ["Nimbus","Codex","Gemini","Agy","Alpine","Lagoon","Cosmos","Pulse"]


def circle(d, x, y, r, c):
    d.ellipse((x-r,y-r,x+r,y+r), c)


def star(d, x, y, r, c):
    d.polygon([(x,y-r),(x+1,y-1),(x+r,y),(x+1,y+1),(x,y+r),(x-1,y+1),(x-r,y),(x-1,y-1)], c)


def sky(colors):
    im = Image.new("RGB", (S,S))
    d = ImageDraw.Draw(im)
    for y in range(S):
        v = y*(len(colors)-1)/S
        i = int(v)
        a,b = (bytes.fromhex(s) for s in colors[i:i+2])
        d.line((0,y,S,y), tuple(round(x+(z-x)*(v-i)) for x,z in zip(a,b)))
    return im


def pine(d, x, y, h, color):
    for i in range(3):
        w = h*(.14+.04*i)
        top = y-h+i*h*.22
        d.polygon([(x,top),(x-w,top+h*.52),(x+w,top+h*.52)],color)


def ridge(d, points, col):
    d.polygon(points+[(466,466),(0,466)], col)


def alpine(d, night):
    rng = random.Random(84)
    for x,y,w in [(45,120,116),(203,144,86),(124,87,138),(2,155,92)]:
        d.polygon([(x-w,y+143),(x,y),(x+w,y+143)], "#53578c" if night else "#e79976")
        d.polygon([(x-w,y+143),(x,y),(x-w*.18,y+85),(x+w*.14,y+143)],"#353e71" if night else "#b46269")
        d.polygon([(x-w*.34,y+49),(x,y),(x+w*.37,y+53),(x+w*.11,y+34),
                   (x+w*.16,y+57),(x-w*.06,y+30),(x-w*.19,y+51),(x-w*.13,y+32)],
                  "#a4beec" if night else "#fff6d9")
    ridge(d,[(0,182),(50,202),(106,194),(182,232),(261,255),(466,274)],
          "#27345c" if night else "#b16d69")
    for x in range(0,230,5):
        pine(d,x,237+rng.randrange(9),rng.randrange(13,50),"#172947" if night else "#614457")
    for x in range(0,235,36):
        d.rectangle((x,261,x+7,316),"#392d48")
        d.arc((x+4,262,x+40,321),180,360,"#392d48",5)
    d.rectangle((0,258,240,263),"#362944")
    ridge(d,[(0,278),(80,315),(148,300),(230,330),(325,368),(466,344)],
          "#192442" if night else "#f9c692")
    for x in (4,15,28,45,222,235):
        pine(d,x,375,rng.randrange(61,108),"#0f1831" if night else "#463447")


def railway(d,t,night):
    # Two cars on the inclined line, with their cabins hanging vertically.
    d.line((0,157,239,198),"#342b46",2)
    for j in (0,1):
        x = (t*5+150*j+109)%300-30
        y = 157+x*41//239
        if x>234: continue
        d.line((x,y,x,y+10),"#322a45",3)
        d.line((x-5,y-1,x+6,y+1),"#322a45",3)
        d.rounded_rectangle((x-18,y+9,x+18,y+33),5,"#ed4939","#402847",2)
        d.rectangle((x-15,y+12,x+15,y+24),"#462e45")
        for u in (-13,-3,7):
            d.rectangle((x+u,y+13,x+u+6,y+21),"#ffe997" if night else "#bce7ea")
        d.line((x-15,y+27,x+15,y+27),"#ffce76",2)
    x = (180+t*8)%480-55
    for j in range(4):
        a = x-j*45
        d.rounded_rectangle((a-42,236,a,255),4,"#292742")
        d.rectangle((a-40,238,a-3,251),"#bf3642")
        for u in range(5):
            d.rectangle((a-38+u*7,240,a-34+u*7,245),"#ffe082")
        d.line((a-42,249,a,249),"#ffa660",2)
        for u in (-34,-9):
            circle(d,a+u,255,3,"#1b1c34")
    d.rectangle((x,242,x+19,255),"#24243c")
    d.rectangle((x+8,232,x+14,243),"#24243c")
    circle(d,x+19,247,3,"#ffe66d")
    for j in range(8):
        q = (j+t%3/3)
        circle(d,x+11-q*7,229-q*3+2*sin(q+t),2+q*.7,"#ffe1c6" if not night else "#8b91bb")
    # The train disappears behind a wooded shoulder before the crop edge.
    for j in range(6):
        pine(d,205+j*6,298,76+j*5,"#192442" if night else "#6c354b")
    for j in range(27):
        circle(d,(j*73+int(6*sin(t*pi/10+j)))%240,151+(j*37+4*t)%240,1+j%2,"#fff5e1")


def lagoon(d,night):
    for x in range(-20,460,57):
        d.polygon([(x,0),(x+23,0),(x-68,224),(x-76,229)],(132,253,248,20))
    for y in range(26,147,12):
        for x in range(0,466,61):
            d.arc((x-y%23,y,x+51-y%23,y+13),183,327,(153,253,242,54),2)
    for i in range(13):
        x,y = 90+i*10,124+int(13*sin(i*.45))
        d.ellipse((x-5,y-2,x+5,y+2),"#7dddc8")
        d.polygon([(x-4,y),(x-9,y-3),(x-9,y+3)],"#7dddc8")
    for j,col in enumerate(("#124663","#0a3652","#09263c")):
        ridge(d,[(x,310+j*38+23*sin(x*.02+j)) for x in range(0,481,10)],col)
    rng = random.Random(72)
    for x in [15,29,43,202,221,234,80,110]:
        y = 374 if x<240 else 435
        color = rng.choice(["#24ada4","#3fb394","#156788"])
        for i in range(4):
            h = rng.randrange(40,114)
            d.line([(x+int(8*sin(k*.06+i*3)),y-k) for k in range(0,h,3)], color,5)
    for x,y in [(46,357),(211,373),(89,405)]:
        for k in (-1,1):
            d.line([(x,y),(x,y-30),(x+10*k,y-37),(x+10*k,y-47)],"#ff7771",5)
            d.line([(x,y-15),(x+17*k,y-22),(x+17*k,y-31)],"#ff7771",5)
            circle(d,x+10*k,y-47,3,"#ffd18a")


def marine(d,t,night):
    # Whale and calf, with independently moving tails and fins.
    for j,scale in enumerate((1,.52)):
        a = tau*t/60
        x = 98+15*sin(a)-j*21
        y = 211+9*sin(2*a)+j*47
        def p(u,v):
            return (x+scale*u,y+scale*v)
        def shape(coords,c):
            d.polygon([p(*pt) for pt in coords], c)
        blue = "#5674c8" if night else "#265692"
        ice = "#acd9fc" if night else "#a8f4e6"
        h = -18+15*sin(a*3+j)
        shape([(-24,-19),(-58,-10),(-78,h),(-102,h-15),(-93,h+1),
               (-77,h+7),(-70,h+20),(-62,h+13),(-68,h+6),(-29,19)],blue)
        d.ellipse((*p(-54,-27),*p(65,29)),blue)
        d.chord((*p(-48,-19),*p(64,29)),0,166,ice)
        d.arc((*p(-32,-15),*p(64,17)),2,73,"#08294a",2)
        shape([(0,0),(-28,26+8*sin(2*a)),(-11,24+8*sin(2*a)),(15,9)],"#477bb6")
        circle(d,*p(31,-3),4*scale,"#081c40")
        circle(d,*p(32,-4),1,"white")
        for u in range(-27,35,9):
            circle(d,*p(u,-15+4*sin(u)),1.6*scale,"#7ebfed")
        if j == 0:
            for k in range(9):
                q = (t+k*3)%12/12
                circle(d,*p(7+(-1)**k*19*q,-27-26*sin(q*2.3)),1.5,"#9efaf8")
    for j in range(16):
        x = 17+(j*47)%204+5*sin(t*tau/15+j)
        y = 388-(j*37+4*t)%240
        r = 2+j%4
        d.ellipse((x-r,y-r,x+r,y+r),outline="#94e7e5")
        circle(d,x-1,y-1,1,"#dcffff")


def cosmos(d,night):
    for j in range(5):
        d.arc((-126,43+j*6,590,512+j*6),200,328,(232,153,255,55),2)
    # A striped planet and rings painted behind the local solar track.
    x,y = 103,116
    circle(d,x,y,54,"#5d3b93")
    circle(d,x,y,48,"#ffa372" if not night else "#bea4fc")
    bands = ("#9574e5","#ded3ff","#a391ff") if night else ("#ff805a","#ffd7a6","#f77a59")
    for j in range(-46,46):
        h = int((47**2-j**2)**.5)
        for i,c in enumerate(bands):
            top = -23+13*i-0.21*j+3*sin(j/20)
            if top > -h and top+6 < h:
                d.line((x+j,y+top,x+j,y+top+6),c)
    d.arc((57,70,148,161),244,46,"#ffe4b6",3)
    for j in range(3):
        d.arc((17,97+j*4,188,143+j*4),349,182,"#f6c6ff",2)
    for j in range(3):
        ridge(d,[(x,290+j*53+17*sin(x*.035+j)+8*cos(x*.07)) for x in range(0,480,8)],
              ["#523684","#352562","#221842"][j])
    for x,y,w in [(57,370,20),(166,390,26),(335,442,20),(223,453,36),(95,417,25)]:
        d.ellipse((x-w,y-6,x+w,y+7),"#171735","#7250ac",2)


def launch(d,t,night):
    a = tau*t/60
    for j in range(3):
        x = (t*8+j*160)%480-60
        y = 164+(x+60)//4+j*13
        d.line((x-32,y-8,x,y),"#ce87ff",2)
        star(d,x,y,4,"#fff7ba")
    # A launch, coast, and controlled landing over one minute.
    y = 234-41*(1-cos(a))/2
    x = 104+28*sin(a)
    for j in range(9):
        u = (j*3+t)%10
        circle(d,x+(j-4)*6,285-u,4+u*.6,"#8759b8")
    d.rectangle((62,283,173,288),"#ac96d5")
    for i in (-1,1):
        d.polygon([(x+i*13,y+4),(x+i*25,y+20),(x+i*26,y+33),(x+i*10,y+24)],"#ff526a")
    for w,h,c in [(10,22,"#ff6956"),(6,14,"#ffca50"),(3,7,"#fff4ac")]:
        d.polygon([(x-w,y+26),(x+w,y+26),(x+3*sin(t*pi/3),y+26+h+5*(t%2))],c)
    d.rounded_rectangle((x-14,y-19,x+14,y+26),9,"#fff2dd")
    d.polygon([(x-14,y-13),(x,y-35),(x+14,y-13)],"#fa4760")
    circle(d,x,y,10,"#403158")
    circle(d,x,y,7,"#47c3ed")
    circle(d,x-2,y-3,2,"#ffffff")
    d.rectangle((x-11,y+19,x+11,y+25),"#fa4760")
    for j in range(16):
        star(d,16+j*13,157+j*79%124,1+int(2+2*sin(tau*t/10+j)),"#ffeaaa")


PALETTES = {
    "Alpine": (["fcac78","ffe4ae","ffdbac","ffc388","f4a575"],
               ["0a173c","344579","28335c","11132c","172844"]),
    "Lagoon": (["0e5474","087f92","055976","09354d","062437"],
               ["021634","082549","082d48","051d3a","091c32"]),
    "Cosmos": (["20183d","593083","442165","2c1649","201736"],
               ["080d25","161743","241841","241435","0f0e27"]),
}


def backdrop(theme,night):
    im = sky((PALETTES | studio.SKIES)[theme][night])
    d = ImageDraw.Draw(im,"RGBA")
    rng = random.Random(343)
    if night or theme=="Cosmos":
        for j in range(115):
            x,y = rng.randrange(466),rng.randrange(315)
            if j%10: circle(d,x,y,1,"#afa6e2")
            else: star(d,x,y,4,"#ffe7ae")
    if theme in studio.SKIES:
        studio.landscape(im,theme,night)
        return im
    if theme=="Alpine":
        for x,y in [(63,125),(170,77),(308,89),(381,113)]:
            studio.puff(im,x,y,.9,60 if night else 130)
    {"Alpine":alpine,"Lagoon":lagoon,"Cosmos":cosmos}[theme](d,night)
    if theme=="Lagoon":
        # Keep the bottom of the reef below the two activity rows.
        d.rounded_rectangle((116,403,346,441),18,"#09263c")
    # Feather the sky into the hillside behind the dial and the lower data rows.
    if theme=="Alpine":
        shade = Image.new("RGB",im.size,"#271932" if night else "#732c40")
        mask = Image.new("L",im.size)
        mask.putdata([round(218*max(min(1,max(0,(y-65)/100))*min(1,max(0,(x-145)/98)),
                                    min(1,max(0,(y-362)/48)))) for y in range(S) for x in range(S)])
        im = Image.composite(shade,im,mask)
        d = ImageDraw.Draw(im,"RGBA")
    d.rounded_rectangle((40,388,233,394),3,"#674151" if theme=="Alpine" and not night else "#866e98")
    return im


@lru_cache(None)
def motion_mask():
    mask = Image.new("L",(S,S))
    mask.putdata([round(255*min(1,max(0,((186 if y<236 else 234)-x)/25))*min(1,max(0,(y-150)/9))
                  *min(1,max(0,(396-y)/16))) for y in range(S) for x in range(S)])
    return mask


def scene(bg,theme,t,night):
    im = bg.copy()
    d = ImageDraw.Draw(im,"RGBA")
    if theme in studio.SKIES:
        studio.extra_motion(d,theme,t,night)
    else:
        {"Alpine":railway,"Lagoon":marine,"Cosmos":launch}[theme](d,t,night)
    # Blend moving scenery back into the fixed sky and mountains before
    # the edge of the tile. This is flattened into cf4, no alpha on device.
    im = Image.composite(im, bg, motion_mask())
    d = ImageDraw.Draw(im,"RGBA")
    if theme in ("Codex","Gemini","Agy"):
        studio.bot(d,theme,t,night)
    elif night:
        sun.bed(d)
        sun.lying_bot(d,(224,115,77),round(1.5+1.5*sin(tau*t/12)))
        sun.zs(d,t,15,106,304)
    else:
        sun.chair(d)
        sun.desk(d)
        sun.laptop(d)
        sun.bot(d,sun.ORANGE[:3],"blink" if t%10==7 else "open",
                (t%2,1-t%2),round(sin(tau*t/6)),round(2*sin(tau*t/12)))
        # Code above the laptop, in the same corner as Sun 6.
        for j,symbol in enumerate(("</>","{ }","( )")):
            k = (t+4*j)%12
            d.text((175-k,280-4*k),symbol,font=sun.M.font("avenir",15),
                   fill="#fff6ca")
    return im.crop((50,200,240,392) if theme=="Nimbus" else BOX)


def resource(im,cf=4):
    data = compress(wf.encode(im,cf))
    if len(data)+8 > 65535:
        raise ValueError(f"Image too large for 0x61 ({im.size}, {len(data)})")
    return wf.Resource(cf,*im.size,data)


def node(tag,*children):
    return wf.Node(tag,b"".join(sun.tlv(c.tag,c.value) for c in children),list(children))


def pack(face):
    for top in face.tree:
        sun.relink(top)
    face.tree_sec = bytes(3+sum(3+len(n.value) for n in face.tree))
    return face.build()


def compact(face):
    refs = [n for top in face.tree for n in top.walk() if n.ref]
    used = sorted({i for n in refs for i in n.ref[2]})
    ids = {old:new for new,old in enumerate(used)}
    for n in refs:
        n.ref = (*n.ref[:2],[ids[i] for i in n.ref[2]])
    face.resources = [face.resources[i] for i in used]


def make_scene(theme):
    f = original()
    for night in (False,True):
        bg = backdrop(theme,night)
        f.resources[324+night] = resource(bg)
        start = 264 if night else 153
        for t in range(60):
            f.resources[start+t] = resource(scene(bg,theme,t,night))
        # Same seconds selector and solar condition. The opaque crop now
        # extends above the desk to include the second moving subject.
        widget = f.tree[0].children[7+night].children[0]
        widget.value = struct.pack("<hh",*((50,200) if theme=="Nimbus" else BOX[:2]))+widget.value[4:]
    aod = Image.new("RGB",(S,S),"#08091b")
    still = scene(bg,theme,0,True)
    aod.paste(still.crop((0,36,182,192)),(50,236)) if theme=="Nimbus" else aod.paste(still.crop((40,86,232,246)),(40,236))
    f.resources[1] = resource(aod)
    f.resources[534] = resource(aod.crop((40,200,232,400)))
    f.resources[89] = resource(aod.resize((270,270)))
    # High contrast in both modes. Preserve the original glyph alpha masks.
    for i in [*range(2,43),*range(70,89),*range(448,534)]:
        r = f.resources[i]
        if r.cf != 5:
            continue
        image = r.image()
        ink = ({"Alpine":"#ffe296","Lagoon":"#b0ffed","Cosmos":"#ffda8e"} | studio.COLORS)[theme]
        if i not in range(20,31):
            ink = "#fff4dc" if i not in (71,73) else ("#ffc09a" if theme=="Alpine" else "#9aceff")
        colored = Image.new("RGBA",image.size,ink)
        colored.putalpha(image.getchannel("A"))
        if 20<=i<=30:
            raw=wf.encode(colored,5)
            n=len(raw)-15
            block=bytes([240])+bytes([255])*(n//255)+bytes([n%255])+raw
            f.resources[i]=wf.Resource(5,*colored.size,block)
        else:
            f.resources[i] = resource(colored,5)
    # Feathered, static fallback for the weather selector. Sky uses tiny
    # compressed placeholders because its conditional sprites supply motion.
    for i in range(27):
        cloud=Image.new("RGBA",(2,2) if theme=="Nimbus" else (400,136))
        if theme!="Nimbus" and i not in studio.WEATHER["Clear"]:
            for x,y in [(102,66),(234,88),(286,54)]:
                studio.puff(cloud,x,y,.75,180)
        f.resources[237+i]=resource(cloud,5)
    if theme=="Nimbus":
        studio.add_weather(f,resource)
    return f


def probe():
    # Independent tree: picker thumbnail, black dial and one seconds-indexed
    # strip. No grouped data, clock glyphs, AOD, or copied template nodes.
    black = Image.new("RGB",(S,S))
    res = [resource(black.resize((270,270))),resource(black)]
    for t in range(60):
        tile = Image.new("RGB",(100,100))
        d = ImageDraw.Draw(tile)
        for k in range(12):
            a = k*tau/12
            circle(d,50+41*sin(a),50-41*cos(a),2,"#6e8091")
        a = t*tau/60
        circle(d,50+41*sin(a),50-41*cos(a),5,"#ff823e")
        for j,ch in enumerate(f"{t:02}"):
            for r,row in enumerate(sun.M.PIX[ch]):
                for i,bit in enumerate(row):
                    if bit=="#":
                        x,y=23+30*j+5*i,33+5*r
                        d.rectangle((x,y,x+4,y+4),"#f4eed8")
        res.append(resource(tile))
    title = wf.Node(0x86,bytes(64))
    thumb = wf.Node(8,bytes(5)+b"\x61\x01\x00"+bytes(6),ref=(5,0x61,[0]))
    bg = sun.image_widget(0,0,struct.pack("<HH",466,466)+bytes(10),[1])
    tick = sun.image_widget(183,183,bytes(9)+bytes([15,0,60,0,0]),list(range(2,62)))
    tree = [node(0x21,title,node(0x28,thumb),bg,tick)]
    return wf.Watchface(bytes(4)+b"\x01"+bytes(31),tree,b"",res)


def renderer(f,night,code=1):
    # Everything shown, including sample readings, comes from decoded blocks.
    @lru_cache(None)
    def img(i):
        return f.resources[i].image()

    kids = f.tree[0].children
    def indices(n):
        return n.children[0].ref[2]
    def position(n):
        return struct.unpack_from("<hh",n.children[0].value)
    simple = len(kids)==4
    bg = img(indices(kids[2+int(night)])[0]).copy()
    tick = kids[3 if simple else 7+int(night)]
    layer = Image.new("RGBA",bg.size)
    if not simple:
        sky_node = kids[4+int(night)]
        bg.alpha_composite(img(indices(sky_node)[24 if night else 22]),position(sky_node))
        bg.alpha_composite(img(indices(kids[6])[code]),position(kids[6]))
        weather = [w for w in kids[32:] if w.tag==48 and w.children[1].value==bytes([1,48,1,code,0,0])]
        assert len(weather) in (0,5)
        def row(val,unit,y):
            chars = [12 if ch=="," else 70 if ch=="." else 2+int(ch) for ch in val]
            x = (sun.DIST_BOX if unit==71 else sun.STEPS_BOX)[0]+228-sum(img(q).width for q in chars)-8-img(unit).width
            for q in chars:
                layer.alpha_composite(img(q),(x,y))
                x += img(q).width
            layer.alpha_composite(img(unit),(x+8,y))
        for n in kids[29:32]:
            vid = n.children[0].value[13]
            layer.alpha_composite(img(indices(n)[{0:0,66:7,67:39}[vid]]),position(n))
        layer.alpha_composite(img(2),sun.DATE_XY)
        layer.alpha_composite(img(11),(342,236))
        layer.alpha_composite(img(15),sun.WDAY_XY)
        x = 308
        layer.alpha_composite(img(43+code),(x,278))
        for j,i in enumerate([34,37,42]):
            layer.alpha_composite(img(i),(x+48+j*22,278))
        x = 202
        for j,ch in enumerate("23:40" if night else "10:08"):
            if j==3:
                x+=10
            glyph = img(30 if ch==":" else 20+int(ch))
            layer.alpha_composite(glyph,(x,150))
            x+=glyph.width
        row("3.6",71,366)
        row("6,240",73,406)
    mask = Image.new("L",bg.size)
    ImageDraw.Draw(mask).ellipse((0,0,465,465),255)
    def render(t):
        frame = bg.copy()
        frame.alpha_composite(img(indices(tick)[t]),position(tick))
        for w in ([] if simple else weather):
            frame.alpha_composite(img(indices(w)[t]),position(w))
        frame.alpha_composite(layer)
        frame = frame.convert("RGB")
        return Image.composite(frame,Image.new("RGB",bg.size),mask)
    return render


def generate(theme,out):
    face = probe() if theme=="Pulse" else make_scene(theme)
    # A content-derived name keeps repeat exports stable and edits distinct.
    digest = sha256(pack(face)).hexdigest()[:6]
    face.set_name(theme+"-"+digest)
    preview = renderer(face,False)(0)
    face.resources[0] = resource(preview.resize((270,270),Image.Resampling.NEAREST))
    compact(face)
    path = out/(theme+".bin")
    data = pack(face)
    f = wf.parse(data)
    assert len(f.resources)<=535 and f.build()==data
    assert not any(r.cf==5 and r.w==466 and r.h==466 for r in f.resources)
    assert all(n.tag!=0x82 for root in f.tree for n in root.walk())
    assert set(range(len(f.resources)))=={i for root in f.tree for n in root.walk() if n.ref for i in n.ref[2]}
    for r in f.resources:
        wf.lz4_decompress(r.data,wf.raw_size(r.cf,r.w,r.h))
    path.write_bytes(data)
    print(theme,f.name,wf.dial_id(f.name),len(data),len(f.resources),flush=True)
    for kind,codes in (studio.WEATHER.items() if theme=="Nimbus" else [("Clear",(1,23))]):
      for night in ([False] if theme=="Pulse" else [False,True]):
        frame = renderer(wf.parse(path.read_bytes()),night,codes[1] if night and kind=="Clear" else codes[0])
        frames = [frame(t) for t in range(60)]
        name = theme+("-night" if night else "")+("-"+kind if kind!="Clear" else "")
        frames[0].save(out/(name+".png"))
        frames[0].save(out/(name+".gif"),save_all=True,append_images=frames[1:],
                       duration=1000,loop=0,optimize=False)
        with Image.open(out/(name+".gif")) as gif:
            assert gif.n_frames==60
            for i in range(60):
                gif.seek(i)
                assert gif.info["duration"]==1000


if __name__=="__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("output",type=Path)
    p.add_argument("themes",nargs="*")
    args = p.parse_args()
    args.output.mkdir(exist_ok=True,parents=True)
    for theme in args.themes or SCENES:
        if theme not in SCENES:
            p.error("Choose from "+", ".join(SCENES))
        generate(theme,args.output)
