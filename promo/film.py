"""Shot choreography. Local shot clocks follow musical accents in Open Source Input."""
import math
from PIL import Image, ImageDraw
from art import (WIDTH, HEIGHT, ROOT, INK, ICE, MINT, WHITE, BLUE, CORAL, MONO,
    BODY, DISPLAY, HEAVY, ground, mark, write, drop, label, font, span, blend,
    rise, clamp, smooth, raw, clip, display, brand, cap, ridges, ring)

END=86.84
LINK="github.com/IanNorris/Kbd"
LEFT=98
SCREEN_X,SCREEN_Y,SCREEN_W=1381,574,878

def cursor(im,x,y,h,col=MINT):
    ImageDraw.Draw(im).rectangle((x,y-h/2,x+h*.095,y+h/2),fill=col)

def board(im,name,source,t,x=SCREEN_X,w=SCREEN_W,y=SCREEN_Y,enter=True):
    offset=round(150*(1-rise(t,0,.52))) if enter else 0
    display(im,clip(name,source),x+offset,y,w)

def caption(im,lines,t,x=LEFT,y=818,col=WHITE):
    for i,s in enumerate(lines):
        write(im,s,x,y+62*i,52,col,BODY,limit=770,reveal=rise(t,i*.17,.44))

def headline(im,t,lines,colors,y=388,size=188,dy=174,x=LEFT,limit=770):
    for i,line in enumerate(lines):
        drop(im,line,t-i*.22,x,y+dy*i,size,colors[i],limit=limit,delay=.025)

def setup(t):
    im=ground()
    ridges(im,t,1430,546,"#345578",901,.78,.48)
    mark(im,100,86,132,ICE,MINT,t+.85)
    drop(im,'Kbd',t+.6,256,139,129,WHITE,HEAVY,delay=.08)
    write(im,"ANDROID KEYBOARD",100,277,34,MINT,MONO,reveal=rise(t,.43))
    headline(im,t-.66,["GET THE","EXACT LAYOUT","FOR YOU."],[WHITE,WHITE,MINT],468,164,151,97,967)
    if t<1.96:
        pic=raw("restart",-1)
    elif t<4.36:
        pic=clip("anchor",span(t,(1.96,1.51),(2.45,3.69),(3.12,6.05),(3.64,8.21),(4.26,10.46)))
    else:
        pic=clip("adjust",1.31+(t-4.36)*.85)
    x=1433+round((1-rise(t,0,.73))*147)
    display(im,pic,x,535,506,(0,64,1080,2034))
    ring(im,x,307,t-1.68,112)
    for at,px,py in [(2.43,108,1680),(3.1,80,1820),(3.63,1000,1960),(4.23,1026,1537)]:
        ring(im,x+(px-540)*.469,535+(py-1049)*.469,t-at,74)
    if t>2.05: write(im,'Tap by feel.' if t<4.36 else 'Adjust the height and gap.',104,923,50,ICE,BODY,
                       reveal=rise(t,2.05 if t<4.36 else 4.36))
    return im

def learn(t):
    im=ground(MINT)
    brand(im,'01   /   CALIBRATION',True)
    sec=span(t,(0,1.19),(1.15,1.5),(3.51,2.17),(5.07,2.62))
    frame=clip("practice",sec)
    # Bring the prompt and keyboard together by trimming the empty centre of the exercise.
    cropped=Image.new("RGB",(1080,1101))
    cropped.paste(frame.crop((0,83,1080,392)))
    cropped.paste(frame.crop((0,1094,1080,1886)),(0,309))
    display(im,cropped,1375,569,854,(0,0,1080,1101))
    headline(im,t,["IT LEARNS","HOW YOU","TYPE."],[INK,INK,BLUE],326,167,146)
    if t>=2.95:
        write(im,'And what you mean.',98,822,74,INK,HEAVY,limit=781,reveal=rise(t,2.95,1.13))
    return im

def touchmap(t):
    im=ground()
    brand(im,'02   /   CALIBRATION')
    drop(im,'YOUR TAPS SHAPE THE MAP.',t,960,231,129,WHITE,align='c',delay=.017)
    default=raw("bounds",-1).crop((0,1325,1080,2034))
    fitted=raw("map",-1).crop((0,1094,1080,1890))
    # The two layouts have different row heights. Compare the identical rows in normalised units.
    frame=default.resize(fitted.size)
    edge=round(smooth(t,.71,1.26)*1080)
    frame.paste(fitted.crop((0,0,edge,796)),(0,0))
    y0,y1=210,680
    display(im,frame,960,640,1350,(0,y0,1080,y1))
    if 0<edge<1080:
        x=285+edge*1.25
        ImageDraw.Draw(im).line((x,337,x,940),MINT,6)
    write(im,'ORIGINAL' if edge<540 else 'FITTED',292,1010,28,MINT,MONO)
    write(im,'DEMO TAPS   /   EMULATOR',1630,1010,26,ICE,MONO,'r')
    return im

def eyes(t):
    im=ground(BLUE)
    k=1-smooth(t,1.75,.21)
    for x in (761,1159):
        d=ImageDraw.Draw(im)
        if k>.06:
            r=131*k
            d.ellipse((x-140,299-r,x+140,299+r),fill=WHITE)
            center=x+36*math.sin(4*t)
            d.ellipse((center-67,299-68*k,center+67,299+68*k),fill=INK)
            d.ellipse((center+16,299-38*k,center+42,299-12*k),fill=MINT)
        else:
            d.arc((x-142,179,x+142,331),start=5,end=175,fill=MINT,width=21)
    drop(im,'SO ACCURATE YOU CAN',t-.06,960,560,131,WHITE,align='c',delay=.021)
    drop(im,'TYPE WITH YOUR',t-.7,960,691,131,WHITE,align='c',delay=.022)
    drop(im,'EYES CLOSED.',t-1.64,960,863,180,MINT,HEAVY,align='c',delay=.04)
    shut=smooth(t,3.13,.38)
    if shut:
        h=round(540*shut)
        ImageDraw.Draw(im).rectangle((0,0,1920,h),INK)
        ImageDraw.Draw(im).rectangle((0,1080-h,1920,1080),INK)
    return im

def mash(t):
    im=ground()
    brand(im,'03   /   AUTOCORRECT')
    sec=span(t,(0,1.18),(.98,2.21),(1.64,2.91),(2.19,3.26),(3.68,4.37),(4.36,5.31),(5.37,6.34))
    board(im,'mash',sec,t)
    for y,when,wrong,right in [(330,1.51,'lpcsl','local'),(529,4.24,'acconut','account')]:
        at=.12 if y==330 else 2.24
        if t<at: continue
        k=rise(t,when,.23)
        word=wrong if k<.4 else right
        write(im,word,93,y,165,CORAL if k<.4 else MINT,MONO,reveal=clamp((t-at)/.91))
        if 0<k<1:
            x=94+font(MONO,165).getlength(word)*k
            cursor(im,x,y,156)
        ring(im,1332,931,t-when+.06,85)
    cap(im,'Space',317,810,420,144,MINT,angle=-3*math.sin(2*t))
    write(im,'to fix it.',569,802,57,WHITE,BODY)
    return im

def offscript(t):
    im=ground(WHITE)
    brand(im,"04   /   IDENTIFIERS",True)
    sec=span(t,(0,1.17),(1.97,2.94),(2.89,3.54),(4.29,5.25))
    board(im,'custom',sec,t,x=546)
    headline(im,t,['OFF','SCRIPT,'],[INK,BLUE],340,210,186,1103,735)
    caption(im,['DonutDB stays','DonutDB.'],t-1.66,1108,764,INK)
    return im

def onscript(t):
    im=ground()
    ridges(im,t,1500,556,"#345578",890,.51,.3)
    brand(im,"04   /   IDENTIFIERS")
    if t<3.26:
        sec=span(t,(0,1.10),(.92,2.10),(1.38,3.36),(2.63,4.35),(3.26,4.73))
        board(im,'first',sec,t)
    else:
        sec=span(t,(3.26,1.18),(3.68,1.77),(4.85,2.94),(5.53,4.18),(6.41,5.12))
        board(im,'end',sec,t)
    if t<2.22:
        headline(im,t,['OR'],[WHITE],333,170)
        drop(im,'OnScript?',t-.36,94,535,164,MINT,HEAVY,limit=778)
    else:
        for i,(word,delay) in enumerate(zip(['GET','WIDGET','WIDTH'],[2.22,3.39,5.52])):
            if t<delay: write(im,word,LEFT,300+i*168,199,"#587599",DISPLAY,outline=2)
            else: drop(im,word,t-delay,LEFT,300+i*168,199,MINT if i==2 else WHITE,delay=.038)
    caption(im,['Shift starts the next word.','Space finishes the name.'],t-.91,y=829)
    for when in (1.21,3.32,5.39): ring(im,SCREEN_X,359,t-when,106)
    return im

def preferences(t):
    im=ground(MINT)
    write(im,"No matter",960,253,100,INK,BODY,'c',reveal=rise(t))
    word='your_preferences'
    n=round(len(word)*clamp((t-.18)/1.04))
    size=161
    w=font(MONO,size).getlength(word)
    if n: write(im,word[:n],960-w/2,504,size,INK,MONO)
    cursor(im,970-w/2+w*n/len(word),504,160,BLUE)
    drop(im,'WE WON’T JUDGE.',t-1.5,960,802,149,BLUE,align='c',delay=.039)
    return im

def mail(t):
    im=ground(BLUE)
    brand(im,"05   /   EMAIL")
    sec=span(t,(0,1.08),(1.44,2.09),(2.18,2.56),(3.8,3.54),(4.19,3.93),(5.33,4.64))
    board(im,"alias",sec,t)
    ring(im,SCREEN_X,360,t-3.91,144)
    headline(im,t,["CUSTOM","EMAIL","DOMAINS."],[WHITE,WHITE,MINT],306,174,148)
    caption(im,["Because we know","you’ve got one."],t-1.71)
    return im

def dots(t):
    im=ground(WHITE)
    brand(im,'06   /   SMART SPACING',True)
    drop(im,"NO ARGUING WITH SPACES.",t,960,230,135,INK,align="c",delay=.016)
    if t<2.19:
        sec=span(t,(0,1.21),(1.5,2.59),(2.19,3.0))
        frame=clip('number',sec)
        title="Numbers"
    else:
        sec=span(t,(2.19,1.24),(3.9,3.16),(4.35,4.22),(4.97,4.95),(5.65,5.91),(6.38,7.03))
        frame=clip('domain',sec)
        title="Domain names"
    display(im,frame,960,579,1548,(0,1016,1080,1325))
    ring(im,960,709,t-5.54,130,ICE)
    write(im,title,960,937,66,BLUE,HEAVY,'c',reveal=rise(t,0 if t<2.19 else 2.19))
    return im
def scrub(t):
    im=ground()
    brand(im,'07   /   CURSOR CONTROL')
    sec=span(t,(0,.12),(1.73,1.28),(3.15,2.19),(4.23,2.88),(5.10,3.72),
             (6.45,4.65),(7.1,5.08),(8.94,6.04),(10.11,6.97))
    board(im,"scrub",sec,t)
    if t<4.86:
        headline(im,t,["NEED TO","GO BACK?"],[WHITE,ICE],311,168,142)
        drop(im,"SCRUB.",t-1.06,LEFT,669,214,MINT,limit=756)
        caption(im,["Drag on Space."],t-1.64,y=873)
    else:
        headline(im,t-4.86,["FIX A TYPO.","SLIP IN","A WORD."],[MINT,WHITE,WHITE],316,154,160,limit=780)
        caption(im,['Right where you left off.'],t-6.13)
    for a,b in [(1.73,3.16),(5.12,6.56)]:
        u=clamp((t-a)/(b-a))
        if 0<u<1:
            x=1480-u*115
            d=ImageDraw.Draw(im)
            d.line((1480,918,x,918),MINT,9)
            d.ellipse((x-23,895,x+23,941),fill=MINT)
            d.ellipse((x-30,888,x+30,948),outline=MINT,width=2)
    return im

def privacy(t):
    if t<1.55:
        im=ground(BLUE)
        ridges(im,t,960,540,"#587AFF",1000,.65,-.55)
        drop(im,"FULLY",t,960,351,315,WHITE,HEAVY,"c",delay=.04)
        drop(im,"OFFLINE.",t-.32,960,669,322,MINT,HEAVY,"c",delay=.04)
        return im
    im=ground()
    brand(im,"08   /   PRIVACY")
    headline(im,t-1.55,["NO CLOUD."],[WHITE],275,150,limit=900)
    headline(im,t-2.37,["NO AI TRAINING UPLOADS."],[MINT],433,153,limit=1740)
    headline(im,t-3.48,["NO DRAGNET."],[WHITE],589,150,limit=1290)
    if t>2.14:
        d=ImageDraw.Draw(im)
        d.rounded_rectangle((95,710,1825,1006),radius=30,fill="#0A1120",outline="#486084",width=3)
        write(im,'$ aapt dump permissions Kbd.apk',147,779,47,ICE,MONO,reveal=rise(t,2.14,.85))
        for i,s in enumerate((ROOT/'permissions.txt').read_text().splitlines()):
            write(im,s,147,866+i*64,38,WHITE,MONO,limit=1520,reveal=rise(t,2.8+i*.14,.55))
        write(im,"No internet permission",1820,634,49,MINT,BODY,'r',reveal=rise(t,4.15,.6))
    return im

def personal(t):
    im=ground(MINT)
    ridges(im,t,-135,429,'#66D4A7',793,.64,.47)
    ridges(im,t,2057,692,'#66D4A7',803,.64,.47)
    drop(im,'PRIVATE.',t,960,259,276,INK,HEAVY,'c')
    write(im,"Just the way it should be.",960,490,90,INK,BODY,'c',reveal=rise(t,.38,.65))
    sec=span(t,(0,0),(.9,1.29),(1.56,1.73),(2.63,2.17))
    display(im,clip('incognito',sec),960,787,1312,(0,1176,1080,1322))
    ring(im,1455,786,t-1.24,90)
    return im

def predict(t):
    im=ground()
    ridges(im,t,1653,530,'#294467',701,.48,-.32)
    brand(im,"09   /   ON-DEVICE PREDICTION")
    sec=span(t,(0,1.15),(1.92,2.51),(2.67,3.43),(3.04,3.91),(4.14,4.73),
             (4.49,5.19),(5.26,5.97),(6.36,6.92))
    board(im,"predict",sec,t)
    if t<2.51:
        headline(im,t,["LIGHTNING","FAST."],[WHITE,MINT],394,189,176)
        caption(im,["Next-word predictions."],t-.5,y=765)
    else:
        headline(im,t-2.51,["YOUR OWN","LANGUAGE","MODEL."],[WHITE,WHITE,MINT],295,175,149)
        caption(im,["Built around you."],t-3.35,y=814)
        write(im,"Learned from repeated typing",LEFT,935,31,ICE,MONO,reveal=rise(t,3.56,.67))
    for when in (4.37,5.44):
        ring(im,SCREEN_X,360,t-when,98)
    return im

FEATURES=['DOT FLICKS','EMOJI SEARCH','HOLD TO DELETE','ONE-TAP REDO','HAPTICS','VOICE TYPING','MUSICAL KEYS']

def music_keys(im,t):
    d=ImageDraw.Draw(im)
    d.rounded_rectangle((979,425,1838,870),radius=34,fill=INK)
    display(im,clip("music",1.29+max(0,t)*1.63),1409,309,842,(0,922,1080,1046),22)
    write(im,"CHROMATIC   /   C4",1409,514,35,ICE,MONO,'c')
    for i,c in enumerate('qwerty'):
        u=clamp((t-i*.103)/.19)
        a=math.sin(u*math.pi)
        cap(im,c,1077+i*132,678+23*a,105,134,MINT if a>.01 else WHITE)

def reel(t,chapter='10   /   EXTRAS'):
    im=ground(WHITE)
    brand(im,chapter,True)
    at=[0,.89,1.78,2.43,3.08,3.73,4.47]
    pos=sum(smooth(t,v-.14,.26) for v in at[1:])
    active=round(pos)
    d=ImageDraw.Draw(im)
    d.rounded_rectangle((64,490,899,634),radius=20,fill=BLUE)
    for i,title in enumerate(FEATURES):
        y=562+(i-pos)*155
        if y<189 or y>1037: continue
        col=WHITE if i==active else blend(INK,"#E1E3DF",min(1,abs(i-pos)*.36))
        write(im,title,101,y,111,col,limit=750)
    if active==0:
        source=clip("ship",span(t,(0,3.35),(.42,4.43),(.74,5.70)))
    elif active==1:
        source=clip("rocket",span(t,(.89,2.49),(1.34,3.42),(1.57,4.47)))
    elif active in (2,3):
        source=clip("restore",span(t,(1.77,1.48),(2.25,2.48),(2.62,4.27),(2.98,5.1)))
    elif active==4:
        source=raw("options",-1)
        display(im,source,1411,563,855,(0,733,1080,951))
        return im
    elif active==5:
        source=raw('ready',-1)
        display(im,source,1411,563,858,(0,1199,1080,1325))
        ring(im,1790,562,t-3.86,104,ICE)
        write(im,"Requires on-device speech support",1410,817,39,INK,BODY,'c',limit=826)
        return im
    else:
        music_keys(im,t-at[-1]-.06)
        return im
    display(im,source,1411,564,842)
    return im

def end(t):
    im=ground()
    ridges(im,t,-12,932,"#234365",930,.42,-.48)
    ridges(im,t,1951,214,"#315279",1020,.39,.48)
    mark(im,475,256,276,ICE,MINT,t+.18)
    drop(im,"Kbd",t+.03,829,355,327,WHITE,HEAVY,delay=.075)
    write(im,"An Android keyboard for programmers.",960,624,62,ICE,BODY,'c',reveal=rise(t,.36,.75))
    chars=round(len(LINK)*clamp((t-.56)/.77))
    x=960-font(MONO,94).getlength(LINK)/2
    if chars: write(im,LINK[:chars],x,819,94,MINT,MONO)
    if chars<len(LINK) or int(t*2.26)%2==0:
        cursor(im,x+font(MONO,94).getlength(LINK[:chars])+12,815,104)
    return im
