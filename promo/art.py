"""Shared type, tactile keycaps and emulated display compositing for Kbd."""
from bisect import bisect_right
from functools import lru_cache
import math
from pathlib import Path
import subprocess
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import numpy as np

WIDTH, HEIGHT = SIZE = (1920,1080)
FPS = 30
ROOT = Path("build/promo")
INK = "#0A1120"
ICE = "#94C1FF"
BLUE = "#244AE9"
WHITE = "#F8F7EF"
MINT = "#8EF5C9"
CORAL = "#FF7966"
SLATE = "#334764"
MONO, DISPLAY, HEAVY, BODY = "mono","display","heavy","body"
SMOOTH = Image.Resampling.LANCZOS

def clamp(x):
    return min(1,max(0,x))

def rise(t, start=0, duration=.42):
    return 1-(1-clamp((t-start)/duration))**4

def smooth(t, start, duration):
    p=clamp((t-start)/duration)
    return p*p*(3-2*p)

def span(t,*pairs):
    for (left,a),(right,b) in zip(pairs,pairs[1:]):
        if t<=right:
            return a+(b-a)*clamp((t-left)/(right-left))
    return pairs[-1][1]

def rgb(c):
    return bytes.fromhex(c[1:])

def blend(a,b,u):
    return tuple(round(i+(j-i)*clamp(u)) for i,j in zip(rgb(a),rgb(b)))

@lru_cache
def path(face):
    if face==MONO:
        return subprocess.check_output(["fc-match","-f","%{file}","JetBrains Mono:style=Bold"],text=True)
    family=Path(subprocess.check_output(["fc-match","-f","%{file}","Fira Sans"],text=True)).parent
    sources={DISPLAY:"FiraSansCompressed-Heavy", HEAVY:"FiraSans-Heavy", BODY:"FiraSans-Medium"}
    return str(family/(sources[face]+".otf"))

@lru_cache(maxsize=256)
def font(face,size):
    return ImageFont.truetype(path(face),size)

@lru_cache(maxsize=480)
def label(s,face,size,outline=0):
    f=font(face,size)
    x,y,r,b=f.getbbox(s,stroke_width=outline)
    mask=Image.new("L",(max(1,r-x),max(1,b-y)))
    ImageDraw.Draw(mask).text((-x,-y),s,fill=0 if outline else 255,font=f,
                               stroke_width=outline,stroke_fill=255)
    return mask.crop(mask.getbbox()) if mask.getbbox() else mask

def write(im,s,x,y,size,color,face=DISPLAY,align="l",limit=None,outline=0,reveal=1):
    mask=label(s,face,size,outline)
    if limit and mask.width>limit:
        mask=mask.resize((limit,round(mask.height*limit/mask.width)),SMOOTH)
    w,h=mask.size
    x=round(x-w*{"c":.5,"r":1,"l":0}[align])
    y=round(y-h/2)
    if reveal<1:
        if reveal<=0: return
        mask=mask.crop((0,0,round(w*reveal),h))
    im.paste(color,(x,y,x+mask.width,y+h),mask)

def drop(im,s,t,x,y,size,color,face=DISPLAY,align="l",limit=None,delay=.032):
    f=font(face,size)
    width=f.getlength(s)
    if limit and width>limit:
        f=font(face,int(size*limit/width))
        width=f.getlength(s)
    x=x-width*{'l':0,'c':.5,'r':1}[align]
    cap=f.getbbox('H',anchor='ls')
    d=ImageDraw.Draw(im)
    for i,c in enumerate(s):
        u=rise(t,delay*i,.4)
        if u==0 or c==" ": continue
        xx=x+f.getlength(s[:i+1])-f.getlength(c)
        yy=y-cap[1]*.5-(1-u)*f.size*.52
        d.text((round(xx),round(yy)),c,anchor="ls",font=f,fill=color)

@lru_cache(maxsize=6)
def paper(base, glow):
    # A single static grain plate avoids flicker around small keyboard legends.
    y,x=np.mgrid[0:HEIGHT,0:WIDTH].astype('f')
    strength=np.exp(-((x-1390)**2+(y-470)**2)/821000)
    speckle=np.random.default_rng(8).normal(0,1.65,x.shape).astype('f')
    channels=[np.clip(c+(v-c)*strength+speckle,0,255).astype('uint8') for c,v in zip(rgb(base),rgb(glow))]
    return Image.fromarray(np.stack(channels,axis=-1))

def ground(base=INK):
    glows={INK:"#1B3456", BLUE:"#4562F9", WHITE:"#E5ECD9", MINT:"#BEFFE5", CORAL:"#FFA97F"}
    return paper(base,glows[base]).copy()

def ridges(im,t,x,y,color,radius=640,strength=.35,tilt=0):
    # Nested uneven elliptical ridges echo a thumbprint. Offset their centres as the beat moves.
    d=ImageDraw.Draw(im)
    a=np.linspace(0,math.tau,235,dtype='f')
    cos,sin=np.cos(a),np.sin(a)
    co,si=math.cos(tilt),math.sin(tilt)
    for i in range(1,30):
        q=i/29
        r=radius*q
        v=1+.07*np.sin(3*a+q*2+t*.8)+.035*np.cos(5*a-t*.5)
        u=r*.78*cos*v+q*38*math.sin(t)
        w=r*sin*v
        points=np.stack([x+u*co-w*si,y+u*si+w*co],axis=1)
        d.line([tuple(p) for p in points.tolist()],color,width=max(1,round(strength*(1-q*.5)*9)),joint='curve')

def mark(im,x,y,w,keys=ICE,bar=MINT,t=2):
    d=ImageDraw.Draw(im)
    unit=w/32
    for i,(a,b,c,h) in enumerate([(0,0,6,5),(9,0,6,5),(18,0,6,5),(27,0,5,5),
                                   (4,9,6,5),(13,9,6,5),(22,9,6,5),(4,18,24,6)]):
        k=rise(t,.045*i,.48)
        if k<=0: continue
        x0=x+a*unit
        y0=y+b*unit-unit*7*(1-k)
        d.rounded_rectangle((x0,y0,x0+unit*c,y0+unit*h*k),radius=unit*.78,fill=bar if i==7 else keys)

def brand(im,chapter=None,dark=False):
    color=INK if dark else WHITE
    mark(im,78,64,60,INK if dark else ICE,INK if dark else MINT)
    write(im,'Kbd',157,85,54,color,HEAVY)
    if chapter: write(im,chapter,1842,87,27,color,MONO,'r')

@lru_cache(maxsize=24)
def keycap(s,w,h,fill,fg):
    pad=30
    im=Image.new('RGBA',(w+pad*2,h+pad*2+21))
    d=ImageDraw.Draw(im)
    shade=blend(fill,INK,.4)
    for dx,dy,clr in [(10,21,shade),(5,12,shade),(0,0,fill)]:
        d.rounded_rectangle((pad+dx,pad+dy,w+pad+dx,h+pad+dy),radius=h*.19,fill=clr)
    write(im,s,pad+w/2,pad+h/2,round(h*.56),fg,HEAVY,'c',round(.8*w))
    return im

def cap(im,s,x,y,w,h,color,fg=INK,angle=0):
    tile=keycap(s,w,h,color,fg)
    if angle: tile=tile.rotate(angle,resample=Image.Resampling.BICUBIC,expand=True)
    im.paste(tile,(round(x-tile.width/2),round(y-tile.height/2)),tile)

@lru_cache(maxsize=128)
def mask(w,h,r):
    m=Image.new('L',(w,h))
    ImageDraw.Draw(m).rounded_rectangle((0,0,w-1,h-1),radius=r,fill=255)
    return m

@lru_cache(maxsize=18)
def raw(name,number):
    f=ROOT/name/f'{number:04d}.png' if number>=0 else ROOT/(name+'.png')
    with Image.open(f) as pic: return pic.convert('RGB')

@lru_cache
def timestamps(name):
    return list(map(float,(ROOT/name/'times').read_text().split()))

def clip(name,s):
    return raw(name,max(0,bisect_right(timestamps(name),s)-1))

BOARD=(0,1014,1080,2034)

def display(im,pic,cx,cy,width,crop=BOARD,radius=34):
    x0,y0,x1,y1=crop
    w=int(width)
    h=round((y1-y0)*w/(x1-x0))
    x,y=round(cx-w/2),round(cy-h/2)
    d=ImageDraw.Draw(im)
    for edge,oy,tint in [(10,13,"#060E1D"),(10,0,"#415772"),(8,0,"#08101F")]:
        d.rounded_rectangle((x-edge,y-edge+oy,x+w+edge,y+h+edge+oy),radius=radius+edge,fill=tint)
    if pic.size!=(w,h) or crop!=(0,0,w,h):
        pic=pic.resize((w,h),Image.Resampling.BICUBIC,box=crop)
    im.paste(pic,(x,y),mask(w,h,radius))

def ring(im,x,y,t,radius=95,color=MINT):
    if not 0<t<.55: return
    f=t/.55
    r=radius*(1-(1-f)**2)*.72+radius*.25
    ImageDraw.Draw(im).ellipse((x-r,y-r,x+r,y+r),outline=color,width=round(9*(1-f))+1)
