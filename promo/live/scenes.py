"""Live cut. The keyboard stays in one place as the copy changes."""
from PIL import ImageDraw
import film
from art import (WHITE, INK, MINT, BLUE, ICE, MONO, HEAVY, BODY, ground, brand,
                 display, clip, raw, write, drop, ring, ridges, rise, smooth, span)
from live.editor import (play, typeset, tap, select, BOARD_W, BOARD_Y, BOARD_H,
                         CENTRE, LEFT)
from live.timing import ALIAS, SHOTS, END_START
from live.closing import closing

SOURCES=[
    (0,'setup'),(6.61,'learn'),(12.76,'map'),(15.98,'eyes'),
    (19.51,'mash'),(24.88,'literal'),(29.17,'code'),(35.58,'preferences'),
    (38.79,'mail'),(44.12,'numbers'),(50.51,'back'),(53.68,'repair'),
    (59.53,'offline'),(63.05,'privacy'),(67.55,'incognito'),
    (70.71,'predict'),(75.46,'reel'),(END_START,'end')]
WIPES={'setup':MINT,'learn':INK,'eyes':INK,'mash':WHITE,'code':MINT,
       'mail':WHITE,'numbers':INK,'privacy':MINT,'reel':INK}

# Background, chapter, line starts, type size, baseline and face.
STYLES={
    'fittypo':(INK,'01   /   ANDROID KEYBOARD',(14,),128,334,HEAVY),
    'learn':(MINT,'02   /   CALIBRATION',(10,),148,347,HEAVY),
    'means':(MINT,'02   /   CALIBRATION',(9,),152,347,HEAVY),
    'maptypo':(INK,'02   /   CALIBRATION',(10,),126,309,HEAVY),
    'eyes':(BLUE,'02   /   CALIBRATION',(12,25,35),118,500,HEAVY),
    'mash':(INK,'03   /   AUTOCORRECT',(6,),193,473,MONO),
    'off':(WHITE,'04   /   IDENTIFIERS',(),165,491,HEAVY),
    'donut':(WHITE,'04   /   IDENTIFIERS',(),159,698,MONO),
    'on':(BLUE,'04   /   IDENTIFIERS',(),150,491,HEAVY),
    'code':(BLUE,'04   /   IDENTIFIERS',(),110,682,MONO),
    'preferences':(MINT,'04   /   IDENTIFIERS',(10,28),91,561,MONO),
    'mail':(BLUE,'05   /   EMAIL',(13,),133,405,HEAVY),
    'spacing':(WHITE,'06   /   SMART SPACING',(11,),139,419,HEAVY),
    'pi':(WHITE,'06   /   SMART SPACING',(),131,577,MONO),
    'website':(WHITE,'06   /   SMART SPACING',(),96,736,MONO),
    'back':(INK,'07   /   CURSOR CONTROL',(11,),150,403,HEAVY),
    'scrub':(INK,'07   /   CURSOR CONTROL',(),201,733,HEAVY),
    'repair':(INK,'07   /   CURSOR CONTROL',(),81,594,MONO),
    'cloud':(BLUE,'08   /   PRIVACY',(6,),181,450,HEAVY),
    'cloudtypo':(BLUE,'08   /   PRIVACY',(),157,726,HEAVY),
    'training':(BLUE,'08   /   PRIVACY',(15,),125,349,HEAVY),
    'dragnet':(BLUE,'08   /   PRIVACY',(),148,749,HEAVY),
    'before':(INK,'09   /   ON-DEVICE PREDICTION',(14,30),101,413,HEAVY)
}

def setup(im,t):
    if t<1.96:
        pic=raw('restart',-1)
        crop=(0,64,1080,649)
    elif t<4.36:
        pic=clip('anchor',span(t,(1.96,1.51),(2.45,3.69),(3.12,6.05),(3.64,8.21),(4.26,10.46)))
        crop=(0,64,1080,598)
    else:
        pic=clip('adjust',1.31+(t-4.36)*.85)
        crop=(0,64,1080,618)
    display(im,pic,486,768,784,crop)
    ring(im,486,918,t-1.62,104)

def calibration(im,t):
    display(im,clip('practice',1.19+t*.25),540,783,890,(0,75,1080,393))
    write(im,'TYPE BY FEEL',LEFT,967,29,INK,MONO)

def fitted(im,t):
    original=raw("bounds",-1).crop((0,1325,1080,2034))
    fitted=raw("map",-1).crop((0,1094,1080,1890))
    frame=original.resize(fitted.size)
    edge=round(smooth(t,.41,1.31)*1080)
    frame.paste(fitted.crop((0,0,edge,796)),(0,0))
    display(im,frame,550,724,910,(0,210,1080,680))
    if 0<edge<1080:
        x=95+edge*910/1080
        ImageDraw.Draw(im).line((x,528,x,921),MINT,6)
    write(im,'ORIGINAL' if edge<540 else 'FITTED',LEFT,986,29,MINT,MONO)
    write(im,'DEMO TAPS',1005,986,27,ICE,MONO,'r')

def eyes(im,t):
    d=ImageDraw.Draw(im)
    open_fraction=1-smooth(t,2.23,.21)
    for x in (226,489):
        if open_fraction>.06:
            for dx,dy,w,h,color in [(0,0,105,91,WHITE),(30,0,51,50,INK),(49,-26,11,11,MINT)]:
                y=265+dy*open_fraction
                d.ellipse((x+dx-w,y-h*open_fraction,x+dx+w,y+h*open_fraction),fill=color)
        else:
            d.arc((x-104,184,x+104,293),5,175,fill=MINT,width=17)

def incognito(t):
    im=ground(MINT)
    brand(im,'08   /   PRIVACY',True)
    drop(im,'Incognito optional,',t+.25,960,316,167,INK,HEAVY,'c',1690,.014)
    drop(im,'private always.',t-.19,960,516,175,BLUE,HEAVY,'c',1660,.018)
    display(im,clip('pause',min(2.6,t)),960,817,1480,(0,1268,1080,1402),37)
    ring(im,1625,817,t-1.4,119,BLUE)
    return im

def address(im,now):
    at,sec,text,x,y,_=max(row for row in ALIAS if row[0]<=now)
    display(im,clip('alias',sec),CENTRE,BOARD_Y+BOARD_H/2,BOARD_W,(0,1199,1080,2034))
    if x: tap(im,x,y,now-at,text=='ops@demo.test')
    if text=='ops@':
        select(im,1)
    write(im,'Custom email domains.',LEFT,297,79,WHITE,HEAVY)
    typeset(im,(text,len(text),False,now-at),WHITE,MINT,top=579,size=116,face=MONO,highlight=0)
    write(im,'Because we know you’ve got one.',LEFT,843,56,WHITE,BODY,
          reveal=rise(now,41.62,.72))

def context(im,name,t,now,fg,accent):
    if name=='fittypo': setup(im,t)
    elif name in ('learn','means'): calibration(im,t)
    elif name=='maptypo': fitted(im,t)
    elif name=='eyes': eyes(im,t)
    elif name=='mash':
        write(im,'Mash away.',LEFT,220,67,fg,BODY)
        write(im,'SPACE ACCEPTS THE FIX',LEFT,885,32,ICE,MONO)
    elif name in ('donut','code'):
        write(im,'Off script' if name=='donut' else 'or OnScript?',LEFT,431,139,fg,HEAVY)
        write(im,'KEEP THE NAME' if name=='donut' else 'COMPLETE AS YOU GO',LEFT,864,32,fg,MONO)
    elif name in ('pi','website'):
        write(im,'No arguing with spaces.',LEFT,299,83,fg,HEAVY,limit=965)
        if name=='website': write(im,'3.14159',LEFT,520,125,accent,MONO)
    elif name=='scrub': write(im,'Need to go back?',LEFT,383,107,fg,HEAVY)
    elif name=='repair':
        write(im,'Hold space and drag.',LEFT,313,94,fg,HEAVY,limit=974)
        hint='Fix a typo.' if now<56.81 else 'Slip in a word.'
        write(im,hint,LEFT,851,68,accent,BODY)
    elif name=='cloudtypo': write(im,'Fully offline.',LEFT,380,139,fg,HEAVY)
    elif name=='dragnet': write(im,'No AI training uploads.',LEFT,369,87,fg,HEAVY,limit=968)
    elif name=='before':
        write(im,'Lightning-fast predictions.',LEFT,211,62,fg,BODY)
        write(im,'Your own language model.',LEFT,859,61,accent,BODY)
        write(im,'Learned from repeated typing',LEFT,944,32,ICE,MONO)

def preferences(im,state,lines,size,top,face):
    # Keep the identifier unbroken. The closing line comes from the same take.
    text,caret,typo,age=state
    identifier,punchline=lines
    for start,stop,size,top,face,color in (
        (0,identifier,146,379,HEAVY,INK),
        (identifier,punchline,size,top,face,BLUE),
        (punchline,None,114,810,HEAVY,INK)
    ):
        if start>len(text): break
        pos=caret-start if stop is None or caret<stop else -1
        typeset(im,(text[start:stop],pos,typo,age),color,BLUE,top=top,size=size,face=face)

def compose(index,t):
    start,title=SOURCES[index]
    if title=='reel': return film.reel(t)
    if title=='end': return closing(t)
    if title=='incognito': return incognito(t)
    now=start+t
    shot=next(s for s in reversed(SHOTS) if s.start<=now)
    name=shot.name
    base,chapter,lines,size,top,face=STYLES[name]
    dark=base in (WHITE,MINT)
    fg,accent=(INK,BLUE) if dark else (WHITE,MINT)
    im=ground(base)
    if base==INK:
        # Keep the moving print behind the keyboard and outside the copy column.
        ridges(im,t,1688,674,'#254366',638,.42,-.27)
    brand(im,chapter,dark)
    if title=='mail' and now>=ALIAS[0][0]:
        address(im,now)
        return im
    state=play(im,shot,now)
    if name=='preferences':
        preferences(im,state,lines,size,top,face)
        return im
    context(im,name,t,now,fg,accent)
    highlight=2 if name=='before' else 1 if lines else 0
    typeset(im,state,fg,accent,lines=lines,size=size,top=top,face=face,highlight=highlight)
    return im
