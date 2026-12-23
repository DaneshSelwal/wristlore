"""Original characters, scenery and live weather extensions for the supplied Sun 6."""
from math import sin, cos, tau
import struct
from PIL import Image, ImageDraw, ImageFilter
import make_animated_face as sun
from sun_template import wf

COLORS = {"Codex":"#77ffd3", "Gemini":"#f5baff", "Agy":"#ffe485", "Nimbus":"#ffb592"}
SKIES = {
    "Codex": (["073a3d","105c52","0b3d39","092529"],["03131e","06232d","08252d","04111a"]),
    "Gemini": (["49216e","713583","39215e","221934"],["161335","2a1f52","30194f","130d28"]),
    "Agy": (["134a85","277c9d","143964","192b55"],["081634","132552","1a2551","161635"]),
    "Nimbus": (["966883","945665","794452","492e47"],["101434","242448","301e42","1a162b"]),
}
WEATHER = {"Clear":(1,23,19,20,0), "Clouds":(3,), "Wind":(21,), "Rain":(4,),
           "Snow":(11,5), "Ice":(14,), "Fog":(6,25,22), "Storm":(9,), "Partly":(26,24,2)}


def puff(im,x,y,scale,alpha=150):
    haze = Image.new("RGBA",(112,56))
    d = ImageDraw.Draw(haze)
    for a,b,r in [(29,32,13),(48,26,19),(67,31,14),(83,35,10)]:
        d.ellipse((a-r,b-r,a+r,b+r),fill=(255,244,228,alpha))
    haze = haze.filter(ImageFilter.GaussianBlur(3)).resize((round(112*scale),round(56*scale)))
    im.paste(haze,(x-haze.width//2,y-haze.height//2),haze)


def landscape(im,theme,night):
    d=ImageDraw.Draw(im,"RGBA")
    if theme=="Codex":
        for i in range(11):
            x=i*17+5
            y=110+int(50*sin(i*5))
            d.line([(x,253),(x,y+17),(x+14,y+3),(x+14,y-15)],"#25766d",3)
            d.rectangle((x+10,y-20,x+18,y-12),"#6af5ac")
            for j in range(3):
                d.rectangle((x+3,170+j*24,x+12,184+j*24),"#10363c")
        for i in range(9):
            x=8+19*i
            d.rectangle((x,334-i%3*15,x+14,399),"#1b6960")
    elif theme=="Gemini":
        for x,y,r,col in [(96,117,43,"#fa90b0"),(134,92,28,"#80e4ff")]:
            for h in range(15,0,-3):
                d.ellipse((x-r-h,y-r-h,x+r+h,y+r+h),col+"1a")
            d.ellipse((x-r,y-r,x+r,y+r),col)
            d.arc((x-r+6,y-r+6,x+r-6,y+r-6),198,251,"#fff1cf",4)
        for i in range(12):
            x=i*16
            d.polygon([(x,388),(x+7,324-34*sin(i)),(x+22,388)],"#904c9e")
    elif theme=="Agy":
        for x,y,r in [(95,128,54),(51,192,34),(157,173,26),(323,96,30)]:
            d.polygon([(x-r,y),(x+r,y),(x+r*.4,y+r*.6),(x-r*.4,y+r)],"#644785")
            d.polygon([(x-r,y),(x,y),(x-r*.4,y+r)],"#353362")
            d.ellipse((x-r,y-r*.19,x+r,y+r*.19),"#5ddab0")
            d.line((x+3,y+4,x+3,y+r*.85),"#8decff",5)
            for j in range(3):
                a=x-r*.55+j*11
                d.polygon([(a-7,y-4),(a,y-23-j*4),(a+7,y-4)],"#127374")
    else:
        for j,c in enumerate(["#614060","#49304d","#362543"]):
            d.polygon([(x,280+j*48+28*sin(x/52+j)) for x in range(0,476,8)]+[(466,466),(0,466)],c)

    if theme in ("Agy","Gemini"):
        puff(im,92,214,1.4,88)
        puff(im,361,84,1.25,74)
    d.rounded_rectangle((33,388,235,394),3,"#8c83ac")


def extra_motion(d,theme,t,night):
    a=t*tau/60
    if theme=="Codex":
        for k in range(9):
            x=13+17*k
            y=155+(k*11+t*2)%120
            for i in range(4):
                d.rectangle((x,y-i*7,x+3,y-i*7+3),["#aeffba","#69eaaa","#31a881","#268776"][i])
        d.text((45,207),"> "+("build","test","ship")[t//20]+("_" if t%2 else ""),
               font=sun.M.font("avenir",19),fill="#c3ffca")
    elif theme=="Gemini":
        for m in (0,1):
            x=97+(1-2*m)*63*cos(a)
            y=206+(1-2*m)*27*sin(2*a)
            for k in range(7):
                b=a-.06*k
                u=97+(1-2*m)*63*cos(b)
                v=206+(1-2*m)*27*sin(2*b)
                d.ellipse((u-2,v-2,u+2,v+2),"#da89ed")
            d.ellipse((x-9,y-9,x+9,y+9),("#ffd1e7","#90fafa")[m])
            d.ellipse((x-4,y-5,x-1,y-2),"white")
    elif theme=="Agy":
        for k in range(4):
            x=51+((k*33+t*2)%120)
            y=184+k*21+8*sin(3*a+k)
            d.polygon([(x-14,y-5),(x+12,y),(x-4,y+5),(x-6,y+11)],"#ffdb80")
            d.polygon([(x-6,y+11),(x-3,y+1),(x+12,y)],"#ff826c")
    else:
        for k in range(3):
            x=103+k*20+int(6*sin(2*a+k))
            y=222+int(6*cos(3*a+k))
            d.arc((x-8,y-4,x,y+4),190,355,"#ffd9ae",2)
            d.arc((x,y-4,x+8,y+4),190,355,"#ffd9ae",2)


def bot(d,theme,t,night):
    # Original grid sprites. Separate head, visor, limbs and accessories.
    accent=COLORS[theme]
    y=299+round((4 if theme=="Agy" else 2)*sin(tau*t/6))
    x=64+round(2*cos(tau*t/12))
    if night:
        sun.bed(d)
        x,y=78,305-round(2*cos(tau*t/10))
    else:
        sun.chair(d)
        sun.desk(d)
        sun.laptop(d)
        d.line([(96,332),(96,348),(132,348),(132,381),(144,381)],accent,11)
        d.line((114,323,154,317+7*(t%2)),"#617597",7)
    def rect(a,b,w,h,c):
        d.rectangle((x+4*a,y+4*b,x+4*(a+w)-1,y+4*(b+h)-1),c)
    if theme=="Gemini":
        for k,col in [(0,"#ff93de"),(11,"#60dffa")]:
            for j in range(5):
                rect(k+j//2,-5+j,1+j//2,2,col)
    elif theme=="Codex":
        rect(4,-4,1,5,"#7bb2a8")
        rect(3,-5,3,2,accent if t%4 else "#ff9556")
    else:
        for j in range(3):
            rect(-3+j,2+j*2,5,1,"#fff4dc")
        rect(-4,10,10,2,"#ff7767")
    body={"Codex":"#5fdeb3","Gemini":"#ded2ff","Agy":"#ffc45e"}[theme]
    rect(0,1,15,10,body)
    rect(1,0,13,12,body)
    rect(2,0,10,1,"#fff4d9")
    rect(4,2,11,7,"#14223d")
    rect(5,3,10,5,"#062036")
    rect(0,4,3,4,"#736fb3")
    rect(1,5,1,2,accent)
    if night or t%13==3:
        rect(6,6,3,1,accent)
        rect(11,6,3,1,accent)
    elif theme=="Codex":
        rect(6,4,1,1,accent); rect(7,5,1,1,accent); rect(6,6,1,1,accent)
        rect(10,6,3,1,accent)
    else:
        rect(7,4,2,3,"#ff95d3" if theme=="Gemini" else accent)
        rect(12,4,2,3,"#86edff")
    if night:
        d.rounded_rectangle((130,y+14,224,352),7,"#514b97")
        d.rounded_rectangle((130,y+14,138,352),3,accent)
        for i in range(3):
            d.rectangle((156+i*18,335,160+i*18,339),accent)
        sun.zs(d,t,15,108,290)
    else:
        d.line((109,y+39,156,324-6*(t%2)),body,8)
        for i,sign in enumerate(["{}","<>","()"]):
            k=(t+4*i)%12
            d.text((174-k,277-k*4),sign,font=sun.M.font("avenir",15),fill=accent)



# Each condition selects one cloud and four phase-shifted copies of a
# particle track. All positions are above the data rows and clear of HH:MM.
CLOUD_BOX = (174,34)
ACROSS = ((64,109),(116,159),(38,238),(321,97))
DOWN = ((77,95),(145,145),(56,208),(344,73))
HORIZONTAL = {"Clouds","Wind","Fog","Partly","Clear"}
CLOUD_PERIOD = {"Clear":30,"Partly":30,"Clouds":20,"Fog":30,"Wind":10,
                "Rain":15,"Storm":10,"Snow":20,"Ice":15}


def travelling_cloud(i):
    # Cross-fade at the ends of the path. The following cloud is already
    # entering from the left as the previous cloud disappears on the right.
    im=Image.new("RGBA",CLOUD_BOX)
    for j in (i,i-20):
        x=45+5*j
        opacity=round(240*max(0,min(1,(j+6)/6,(20-j)/6)))
        if not opacity:
            continue
        cloud=Image.new("RGBA",CLOUD_BOX)
        d=ImageDraw.Draw(cloud)
        for dx,y,r in [(-23,21,7),(-13,17,11),(0,15,13),(14,18,9),(23,22,6)]:
            d.ellipse((x+dx-r,y-r,x+dx+r,y+r),(255,243,224,opacity))
        d.rounded_rectangle((x-25,20,x+25,28),4,(255,243,224,opacity))
        d.rounded_rectangle((x-21,23,x+22,28),3,(204,204,232,opacity))
        im.alpha_composite(cloud.filter(ImageFilter.GaussianBlur(1.65)))
    # Feather just the outermost columns where the new cloud enters.
    alpha=im.getchannel("A")
    for x in range(16):
        for y in range(im.height):
            for u in (x,im.width-1-x):
                alpha.putpixel((u,y),alpha.getpixel((u,y))*x//16)
    im.putalpha(alpha)
    return im


def particle(kind,i):
    across=kind in HORIZONTAL
    im=Image.new("RGBA",(64,24) if across else (24,64))
    d=ImageDraw.Draw(im)
    x=10+7*i
    y=12+round(3*sin(i*tau/7))
    if kind=="Wind":
        d.arc((x-15,y-10,x-3,y+2),215,450,"#f0faff",2)
        d.line((x-30,y+2,x-9,y+2),"#d0edff",2)
        d.line((x-20,y+7,x-5,y+7),"#d0edff",2)
        d.polygon([(x-5,y+2),(x-2,y-5),(x+9,y-7),(x+6,y+1),(x,y+4)],"#ccff65")
        d.line((x-6,y+4,x+6,y-5),"#3c8b69",2)
    elif kind=="Fog":
        for j in range(3):
            u=(x+19*j)%64
            d.rounded_rectangle((u-15,2+j*8,u+15,5+j*8),2,"#dcefff")
        im=im.filter(ImageFilter.GaussianBlur(1))
    elif kind=="Clouds":
        puff(im,x,12,.4,250)
        puff(im,64-x,17,.24,165)
    elif kind=="Partly":
        d.ellipse((x-7,1,x+7,15),"#ffcf67")
        puff(im,x-4,14,.35,255)
    elif kind=="Clear":
        for u,v,r in [(x,y,3+i%4),((x+30)%64,6,2)]:
            d.polygon([(u,v-r),(u+1,v-1),(u+r,v),(u+1,v+1),(u,v+r),
                       (u-1,v+1),(u-r,v),(u-1,v-1)],"#ffe594")
    else:
        # Stagger a second particle so something enters before the first exits.
        for j in range(2):
            v=7+8*((i+3*j)%7)
            u=7+j*10+round(2*sin(i+j))
            if kind=="Snow":
                for axis in range(3):
                    a=axis*tau/6+i*.15
                    dx,dy=6*cos(a),6*sin(a)
                    d.line((u-dx,v-dy,u+dx,v+dy),"#ffffff",2)
                d.ellipse((u-2,v-2,u+2,v+2),"#daf4ff")
            elif kind=="Ice":
                d.polygon([(u,v-7),(u+5,v),(u,v+7),(u-5,v)],"#49dafa","#e8ffff")
                d.line((u,v-6,u+2,v),"#ffffff",2)
                if i%3==j:
                    d.line((u-6,v-3,u+6,v-3),"#ffffff",2)
            else:
                d.line((u+3,v-7,u-2,v+6),"#5fcaff",3)
                d.line((u,v+2,u-2,v+6),"#ceffff",2)
        if kind=="Storm" and i in (1,2):
            d.polygon([(14,2),(3,33),(11,31),(4,61),(22,23),(14,24),(22,2)],
                      "#fffbe6" if i==1 else "#ffd447","#ffbe38")
    return im


def add_weather(f,resource):
    # Replace 27 identical blank fallback pictures with one shared picture.
    # The live 0x30 icon and 27-entry weather binding remain intact.
    fallback=f.tree[0].children[6].children[0]
    fallback.ref=(18,1,[237]*27)
    fallback.value=fallback.value[:18]+bytes([1,27,0])+bytes(27*4)
    cloud=len(f.resources)
    f.resources.extend(resource(travelling_cloud(i),5) for i in range(20))

    def add(code,xy,frames):
        meta=struct.pack("<hh",*xy)+bytes(9)+bytes([15,0,60,0,0])
        st=wf.Node(1,meta+bytes([1,60,0])+bytes(240),ref=(18,1,frames))
        group=wf.Node(48,b"",children=[st,sun.cond((48,1,code))])
        sun.relink(group)
        f.tree[0].children.append(group)

    for kind,codes in WEATHER.items():
        first=len(f.resources)
        f.resources.extend(resource(particle(kind,i),5) for i in range(7))
        for code in codes:
            period=CLOUD_PERIOD[kind]
            add(code,(143,94),[cloud+(t*20//period)%20 for t in range(60)])
            for j,xy in enumerate(ACROSS if kind in HORIZONTAL else DOWN):
                # Each track completes a whole number of passes per minute.
                laps=(5,6,7,8)[j]+(3 if kind in ("Rain","Wind","Storm") else 0)
                add(code,xy,[first+(t*7*laps//60+2*j)%7 for t in range(60)])
