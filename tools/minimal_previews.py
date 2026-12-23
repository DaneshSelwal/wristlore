"""Render all six preview studies or package the selected Lite faces with --lite.
Run from the project with Pillow, liblz4, and macOS system fonts.
"""
from copy import deepcopy
from functools import lru_cache
from math import sin,cos,pi,tau
from pathlib import Path
import struct
from PIL import Image,ImageDraw,ImageFont,ImageChops
import make_watchfaces as art
from sun_scenes import wf, sun, resource, node, pack, original

OUT=Path(__file__).resolve().parents[1]/"wallpapers/minimal"
S=466
AA=3
# Day ground, night ground, day ink, night ink, quiet ink, accent, font, clock top.
STUDIES={
    "Fold":("163B5B","0A1726","FFF6DF","CBDAE0","93B8C8","FF9362",7,192),
    "Nine":("F3DDB8","1B1919","272423","E6D5B5","806F5B","E45E33",1,190),
    "Signal":("A02F26","201E2B","FFF0D6","ECDDC0","EDAC93","FFCE70",10,195),
    "Blink":("C5D6BE","102628","152F31","BCD3C4","637970","FF6A3D",0,204),
    "Float":("203496","0D102A","FFF9EA","DFE2FF","A3AFE0","FF9864",7,196),
    "Hello":("F6F1E6","1B191A","302724","E6DDD0","886F65","D87756",10,119),
}
LITE = ("Nine","Fold","Hello")

def palette(name,night):
    a,b,c,d,e,f,*_=STUDIES[name]
    return tuple("#"+s for s in (b if night else a,d if night else c,e,f))

def ease(v):
    v=max(0,min(1,v))
    return v*v*(3-2*v)

def keys(t,*points):
    for (a,x),(b,y) in zip(points,points[1:]):
        if t<=b:return x+(y-x)*ease((t-a)/(b-a))
    return points[-1][1]

class Pen:
    def __init__(self,im,x=0,y=0,a=0):
        self.d=ImageDraw.Draw(im)
        self.im=im
        self.x,self.y,self.c,self.s=x,y,cos(a),sin(a)
    def at(self,x,y):
        return round((self.x+x*self.c-y*self.s)*AA),round((self.y+x*self.s+y*self.c)*AA)
    def poly(self,c,*v):
        self.d.polygon([self.at(x,y) for x,y in v],fill=c)
    def line(self,c,w,*v):
        self.d.line([self.at(x,y) for x,y in v],fill=c,width=max(1,round(w*AA)),joint="curve")
    def oval(self,c,x,y,r,h=None):
        u,v=self.at(x,y);h=r if h is None else h
        self.d.ellipse((u-r*AA,v-h*AA,u+r*AA,v+h*AA),fill=c)
    def box(self,c,x,y,w,h):
        self.poly(c,(x,y),(x+w,y),(x+w,y+h),(x,y+h))
    def curve(self,c,w,*pts):
        path=[]
        for i in range(0,len(pts)-3,3):
            for j in range(33):
                t=j/32;v=1-t
                path.append(tuple(a*v**3+3*b*t*v*v+3*k*t*t*v+z*t**3 for a,b,k,z in zip(*pts[i:i+4])))
        self.line(c,w,*path)
        for x,y in (path[0],path[-1]):self.oval(c,x,y,w/2)

def fold(im,t,night,col):
    bg,ink,dim,hot=col
    p=Pen(im)
    p.line(dim,1.5,(0,165),(466,165))
    x=keys(t,(0,202),(15,230),(25,232),(39,265),(44,265),(60,202))
    rise=keys(t,(0,0),(24,0),(28,1),(33,1),(38,0),(60,0))
    q=Pen(im,x,165-21*rise,.038*sin(tau*t/12))
    if night:hot=dim
    if rise<.65:
        q.poly(ink,(-43,-22),(43,-22),(23,0),(-22,0))
        q.poly(hot,(-43,-22),(0,-9),(43,-22),(23,0),(-22,0))
        q.poly(ink,(-23,-22),(2,-48-rise*16),(26,-22))
        q.poly(dim,(2,-48-rise*16),(2,-22),(26,-22))
        q.poly(ink,(-43,-22),(0,-9),(-22,0))
        q.line(bg,1.2,(-42,-22),(0,-9),(42,-22))
        q.line(bg,1,(2,-47),(2,-22))
    else:
        a=keys(t,(25,-17),(28,-38),(31,6),(34,-32),(37,-12))
        q.poly(dim,(-14,-8),(18,-29),(8,-6))
        q.poly(ink,(-40,-23),(-8,-13),(17,-14),(31,-34),(40,-27),(31,-29),(21,-6),(0,0))
        q.poly(hot,(-19,-10),(-33,a),(9,-9),(0,0))
        q.poly(ink,(-33,a),(-3,-14),(9,-9))
    if rise>.1:
        p.line(ink,1.5,(x-12*rise,165),(x+12*rise,165))

def nine(im,t,night,col):
    bg,ink,dim,hot=col
    y=190
    p=Pen(im,105,y+1)
    tip=keys(t,(0,0),(8,0),(12,19),(15,5),(18,15),(23,0),(33,0),(38,26),(44,0),(60,0))
    p.curve(ink,8,(6,-7),(28,0),(55,-1),(52,-15-tip*.4),
            (50,-26-tip*.6),(34,-15-tip),(40+tip*.5,-28-tip))
    p.oval(ink,0,-16,23,17)
    p.poly(ink,(-22,-17),(-13,-48),(13,-48),(22,-17))
    p.box(ink,-17,-5,34,6)
    glance=keys(t,(0,0),(28,0),(31,1),(36,1),(39,0),(60,0))
    h=-55-3*glance
    p.oval(ink,0,h,22,18)
    p.poly(ink,(-21,h),(-20,h-27),(-4,h-14),(7,h-14),(20,h-27),(21,h))
    if glance:
        for sign in (-1,1):
            x=sign*9+(1-glance)*6
            p.oval(bg,x,h,5,(1 if t==34 else 5)*glance)
            p.oval(ink,x+1,h,1.8,(1 if t==34 else 4)*glance)
        p.poly(hot,(-2,h+6),(2,h+6),(0,h+8))
    if not night:p.line(hot,4,(-13,-40),(13,-40))

def signal(im,t,night,col):
    bg,ink,dim,hot=col
    p=Pen(im)
    # The fixed masonry is outside most of the moving beam.
    x,y=181,118
    a=keys(t,(0,-.32),(6,-.32),(23,.24),(29,.24),(46,-.32),(60,-.32))
    p.poly(hot,(x,y-2),*[(329-4*((j/12)**2),y+148*a+j) for j in range(-12,13)],(x,y+2))
    if t==35:
        cy=y+a*110
        p.oval(bg,291,cy-2,7,5)
        p.oval(bg,291,cy,16,3)
        for u in (-6,0,6):p.oval(hot,291+u,cy,1)
    p.poly(ink,(167,178),(173,129),(189,129),(195,178))
    p.poly(bg,(170,147),(192,140),(193,150),(169,157))
    p.box(ink,167,126,28,4)
    p.box(ink,171,111,3,15)
    p.box(ink,188,111,3,15)
    p.poly(ink,(166,111),(181,100),(196,111))
    p.oval(hot,x,y,4)
    p.line(ink,2,(148,178),(214,178))

def blink(im,t,night,col):
    bg,ink,dim,hot=col
    p=Pen(im,233,136)
    lift=keys(t,(0,1),(12,1),(14,0),(16,1),(43,1),(44,0),(46,1),(60,1))
    if night:lift*=.74
    x=keys(t,(0,-16),(8,-16),(13,25),(23,25),(28,0),(39,0),(47,-28),(54,-16),(60,-16))
    upper=[(i,-34*lift*(1-(i/76)**2)) for i in range(-76,77)]
    lower=[(i,34*lift*(1-(i/76)**2)) for i in range(-76,77)]
    if lift<.1:
        p.curve(ink,5,(-69,0),(-39,23),(39,23),(69,0))
        return
    p.poly(ink,*upper,*reversed(lower))
    mask=Image.new("L",im.size)
    Pen(mask,233,136).poly(255,*upper,*reversed(lower))
    iris=im.copy()
    q=Pen(iris,233,136)
    q.oval(hot,x,0,26)
    planet=keys(t,(0,0),(29,0),(32,1),(36,1),(39,0),(60,0))
    if planet<1:
        q.oval(bg,x,0,12*(1-planet))
        q.oval(ink,x-6,-8,3*(1-planet))
    if planet:
        r=Pen(iris,233+x,136,-.32)
        r.line(bg,3,*[(46*planet*cos(i*pi/80),9*sin(i*pi/80)) for i in range(81)])
        if planet==1:
            for start,end in [(80,105),(136,161)]:
                r.line(bg,3,*[(46*cos(i*pi/80),9*sin(i*pi/80)) for i in range(start,end)])
            r.oval(bg,34,-6,3)
    im.paste(iris,(0,0),mask)

def floaty(im,t,night,col):
    bg,ink,dim,hot=col
    a=tau*t/60
    x=247+17*sin(a)
    y=132-11*cos(2*a)
    spin=keys(t,(0,0),(22,0),(37,tau),(60,tau))+.25+.23*sin(a)
    p=Pen(im)
    q=Pen(im,x,y,spin)
    u,v=q.at(-13,0)
    p.curve(dim,2,(0,129),(74,129),(100,160),(162,147),
            (184,142),(x-42,y-30*sin(a)),(u/AA,v/AA))
    q.box(dim,-18,-12,14,29)
    for side in [-1,1]:
        q.line(ink,10,(side*6,11),(side*9,22),(side*13+3*sin(a),29))
        q.line(dim,5,(side*13-4+3*sin(a),30),(side*13+5+3*sin(a),30))
        q.line(ink,8,(side*9,-5),(side*19,0),(side*22,-8))
        q.oval(ink,side*22,-9,4)
    q.box(ink,-12,-10,24,26)
    q.box(hot,-5,3,10,6)
    q.oval(ink,0,-19,19)
    q.oval(bg,3,-19,14,11)
    q.line(dim,2,(-5,-21),(-2,-25),(2,-26))
    q.line(hot,3,(-12,12),(12,12))

def hello(im,t,night,col):
    bg,ink,dim,hot=col
    p=Pen(im)
    p.line(dim,2,(153,316),(313,316))
    height=keys(t,(0,8),(6,8),(13,35),(21,35),(24,10),(29,10),(33,41),(44,41),(51,8),(60,8))
    look=keys(t,(0,0),(12,-4),(17,-4),(20,4),(31,4),(35,0),(60,0))
    x,y=233,316-height
    q=Pen(im,x,y)
    q.box(hot,-25,0,50,height)
    for s in [-1,1]:
        h=2 if t in (15,39) or (night and (t<30 or 34<=t<=42)) else 10
        if height>16:q.box(ink if not night else bg,s*13+look-3,12,6,min(h,height-12))
        arm=30+4*sin(pi*height/40)
        q.box(hot,s*arm-5,height-11,10,11)
        q.box(hot,s*27-4,height-6,8,6)
    if 34<=t<=42:
        lift=keys(t,(34,0),(36,1),(40,1),(43,0))
        r=Pen(im,x+50,y+8-lift*16)
        if night:
            r.line(ink,3,(-5,-6),(5,-6),(-5,6),(5,6))
        else:
            r.line(ink,4,(-7,-5),(-7,-10),(5,-10),(5,0),(0,0),(0,6))
            r.box(ink,-2,11,4,4)

DRAW=[fold,nine,signal,blink,floaty,hello]


@lru_cache(None)
def font(size,index=10):
    return ImageFont.truetype("/System/Library/Fonts/HelveticaNeue.ttc",size*AA,index=index)

def label(text,w,h,size,color,index=10,center=False):
    im=Image.new("RGBA",(w*AA,h*AA))
    d=ImageDraw.Draw(im)
    f=font(size,index)
    l,t,r,b=f.getbbox(text)
    top,bottom=(t,b) if center else f.getbbox('0')[1::2]
    d.text(((AA*w-l-r)/2,(AA*h-top-bottom)/2),text,font=f,fill=color)
    return im.resize((w,h),Image.Resampling.LANCZOS)

def mono(im,color):
    m=Image.new("RGBA",im.size,color)
    m.putalpha(im.getchannel("A"))
    return m

def footsteps(color):
    im=Image.new("RGBA",(26*AA,28*AA))
    for x,y,a in [(7,10,-.19),(18,16,.2)]:
        q=Pen(im,x,y,a)
        q.oval(color,0,-3,3.5,5.5)
        q.oval(color,0,6,2.7,2.7)
    return im.resize((26,28),Image.Resampling.LANCZOS)

@lru_cache(None)
def symbols(name,night):
    bg,ink,dim,hot=palette(name,night)
    tc=[label(c,76 if c!=':' else 30,106,128,ink,STUDIES[name][6],True) for c in '0123456789:']
    small=[label(c,7 if c=="," else 13,28,22,dim) for c in "0123456789,"]
    days=[label(c,56,28,21,dim) for c in art.DAYS]
    weather=[mono(art.weather_icon(i).resize((28,28),Image.Resampling.LANCZOS),dim) for i in range(27)]
    return tc,small,days,weather,label('-',12,28,21,dim),label('°',11,28,22,dim),footsteps(dim)

def drawing(name,night,t):
    col=palette(name,night)
    im=Image.new("RGB",(S*AA,S*AA),col[0])
    DRAW[list(STUDIES).index(name)](im,t,night,col)
    return im.resize((S,S),Image.Resampling.LANCZOS)

def overlay(name,night,parts):
    clock,small,days,weather,minus,degree,steps=parts
    im=Image.new("RGBA",(S,S))
    def row(x,y,items):
        for g in items:
            im.alpha_composite(g,(x,y));x+=g.width
    y=STUDIES[name][-1]-7
    row(66,y,[clock[10 if c==':' else int(c)] for c in ("21:08" if night else "09:41")])
    row(91,332,[days[2],small[2],small[2]])
    row(199,332,[weather[23 if night else 1],small[1],small[8],degree])
    row(289,332,[small[i] for i in [6,10,2,0,4]]+[steps])
    return im

MASK=Image.new("L",(S*AA,S*AA))
ImageDraw.Draw(MASK).ellipse((0,0,S*AA-1,S*AA-1),255)
MASK=MASK.resize((S,S),Image.Resampling.LANCZOS)
def composite(im,layer):
    out=im.convert("RGBA")
    out.alpha_composite(layer)
    out.putalpha(MASK)
    return out

KEY=[(14,28),(0,32),(10,35),(33,6),(10,29),(38,38)]

def make(name):
    """Build and round-trip a single face using the Sun 6 selectors."""
    groups=original().tree[0].children
    res=[]
    def add(im,cf=5):
        res.append(resource(im,cf))
        return len(res)-1
    def remap(group,table):
        g=deepcopy(groups[group])
        for n in g.walk():
            if n.ref:
                pos,k,idx=n.ref
                n.ref=(pos,k,[table[i] for i in idx])
        return g
    def place(g,x,y,w,h):
        z=g.children[0]
        if z.tag==72:
            z.value=struct.pack('<hhHH',x,y,w,h)+z.value[8:]
        else:
            z.value=struct.pack('<hh',x,y)+z.value[4:]
        return g
    cover=composite(drawing(name,False,KEY[list(STUDIES).index(name)][0]),overlay(name,False,symbols(name,False)))
    add(cover.resize((270,270)),4)
    kids=[wf.Node(0x86,bytes(64)),remap(1,{0:0})]
    costs=[]
    for night in (False,True):
        clock,small,days,weather,minus,degree,steps=symbols(name,night)
        condition=lambda: sun.cond(sun.NIGHT_WHEN if night else sun.DAY_WHEN)
        bgs=[drawing(name,night,t) for t in range(60)]
        # Use the same source for the static portion and the motion tile.
        # Only pixels that ever change are included in the tick budget.
        changes=Image.new('RGB',(S,S))
        for im in bgs[1:]:
            changes=ImageChops.lighter(changes,ImageChops.difference(bgs[0],im))
        left,top,right,bottom=changes.getbbox()
        right+=(right-left)%2
        bottom+=(bottom-top)%2
        w,h=right-left,bottom-top
        costs.append(w*h*2)
        kids.append(sun.image_widget(0,0,struct.pack("<HH",S,S)+bytes(10),[add(bgs[0],4)],condition()))
        frames=[]
        cache={}
        for im in bgs:
            crop=im.crop((left,top,right,bottom))
            raw=wf.encode(crop,4)
            if raw not in cache:
                cache[raw]=add(crop,4)
            frames.append(cache[raw])
        # Absolute offset table shares identical holds without deleting ticks.
        meta=struct.pack('<hh',left,top)+bytes(9)+bytes([15,0,60,0,0])
        tile=wf.Node(1,meta+bytes([1,60,0])+bytes(240),ref=(18,1,frames))
        kids.append(node(48,tile,condition()))
        time=place(remap(11,{20+i:add(g) for i,g in enumerate(clock)}),66,STUDIES[name][-1]-7,334,106)
        time.children.append(condition())
        kids.append(time)
    table={2+i:add(g) for i,g in enumerate(small)}
    table.update({13+i:add(g) for i,g in enumerate(days)})
    table.update({43+i:add(g) for i,g in enumerate(weather)})
    table.update({32+i:table[2+i] for i in range(10)})
    table.update({31:add(minus),42:add(degree),73:add(steps)})
    kids.extend([place(remap(9,table),147,332,26,28),
                 place(remap(10,table),91,332,56,28),
                 place(remap(12,table),180,332,84,28)])
    count=place(remap(22,table),263,332,111,28)
    # Sun 6 exposes steps as one selectable metric. Here it is always shown.
    count.children=[n for n in count.children if n.tag!=2]
    kids.append(count)
    f=wf.Watchface(bytes(4)+b'\x01'+bytes(31),[node(33,*kids)],b'',res)
    f.set_name(name)
    blob=pack(f)
    parsed=wf.parse(blob)
    assert parsed.build()==blob and parsed.name==name
    live={n.value[13] for n in parsed.tree[0].walk() if n.ref and n.ref[0]==18}
    assert {7,11,15,23,24,25,48,95}<=live
    assert {i for n in parsed.tree[0].walk() if n.ref for i in n.ref[2]}==set(range(len(res)))
    print(name,len(res),costs,flush=True)
    assert len(res)<200 and max(costs)<36480
    return parsed,max(costs)

def render(name,face,night):
    groups=face.tree[0].children
    @lru_cache(None)
    def img(i):return face.resources[i].image()
    def read(g):
        return [[img(i) for i in n.ref[2]] for n in g.walk() if n.ref]
    offset=2+3*int(night)
    ground,tile,time=groups[offset:offset+3]
    assert all(g.children[-1].value==sun.cond(sun.NIGHT_WHEN if night else sun.DAY_WHEN).value
               for g in (ground,tile,time))
    clock,colon,minute=read(time)
    date,weekday,temp,steps=map(read,groups[8:])
    assert clock==minute and date[0]==steps[0] and temp[3]==date[0][:10]
    layer=overlay(name,night,(clock+colon,steps[0],weekday[0],temp[-1],temp[0][0],temp[4][0],steps[-1][0]))
    base=read(ground)[0][0]
    xy=struct.unpack_from('<hh',tile.children[0].value)
    frames=[]
    for piece in read(tile)[0]:
        im=base.copy()
        im.paste(piece,xy)
        frames.append(composite(im,layer))
    return frames

def tick_rate(face,night):
    tile=face.tree[0].children[3+3*int(night)].children[0]
    assert tile.value[13]==15 and len(tile.ref[2])==60
    pictures=[face.resources[i] for i in tile.ref[2]]
    return max(wf.raw_size(r.cf,r.w,r.h) for r in pictures)

def export(lite=False):
    OUT.mkdir(exist_ok=True,parents=True)
    assets=OUT.parents[1]/"wristlore-lite/app/src/main/assets"
    thumbs=[]
    stats=[]
    for n,name in enumerate(STUDIES):
        if lite and name not in LITE:
            continue
        f,budget=make(name)
        if lite:
            binary=assets/"faces"/(name+".bin")
            binary.write_bytes(f.build())
            f=wf.parse(binary.read_bytes())
            rates=[tick_rate(f,night) for night in (False,True)]
            assert max(rates)==budget
            print(f"{name}: {len(f.resources)} pictures, day/night {rates} B/s")
        stats.append((name,len(f.resources),budget))
        for night in (False,True):
            frames=render(name,f,night)
            thumb=frames[KEY[n][night]]
            thumbs.append(thumb)
            # GIF stores long pauses as a single frame with extended delay.
            # Black outside the round display, with no additional dial colors.
            rgb=[]
            for frame in frames:
                bg=Image.new("RGB",frame.size)
                bg.paste(frame,(0,0),frame)
                rgb.append(bg)
            path=OUT/(name+("-night" if night else "-day")+".gif")
            if lite:
                thumb.save(path.with_suffix(".png"))
                if not night:
                    thumb.save(assets/"faces"/(name+".png"))
            rgb[0].save(path,save_all=True,append_images=rgb[1:],duration=1000,loop=0,optimize=False)
            with Image.open(path) as g:
                length=0
                for i in range(g.n_frames):
                    g.seek(i)
                    length+=g.info['duration']
                assert length==60000 and g.info['loop']==0
            if lite:
                preview=assets/"previews"/(name+("-night" if night else "")+".gif")
                preview.write_bytes(path.read_bytes())
    if not lite:
        sheet(thumbs,stats)

def sheet(thumbs,stats):
    from PIL import ImageDraw
    paper=Image.new('RGB',(2080,1880),'#EFEEE9')
    d=ImageDraw.Draw(paper)
    def text(x,y,s,sz,weight=0,color='#202422'):
        d.text((x,y),s,font=font(sz//AA,weight),fill=color,anchor='lt')
    text(84,64,'WRISTLORE     /     DIAL STUDIES                                      01 — 06',24,1)
    text(80,124,'A quiet minute',81,10)
    text(1384,158,'DAY   /   NIGHT       •       466 × 466',27,10)
    for n,(name,count,cost) in enumerate(stats):
        x,y=84+(n%2)*990,260+(n//2)*536
        d.line((x,y,x+918,y),'#bfbfb7',2)
        text(x,y+22,f'{n+1:02}',24,1,'#997156')
        text(x+56,y+16,name,42,10)
        text(x+470,y+26,f'{count} pictures    /    {cost:,} B per second',24,0,'#505854')
        for night in (False,True):
            im=thumbs[2*n+night].resize((412,412),Image.Resampling.LANCZOS)
            paper.paste(im,(x+24+night*455,y+83),im)
    paper.save(OUT/'contact-sheet.png')

if __name__=='__main__':
    import argparse
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--lite",action="store_true",help="Package Nine, Fold and Hello for Lite")
    export(parser.parse_args().lite)
