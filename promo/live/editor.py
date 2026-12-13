"""Project the captured editor and its matching keyboard onto one canvas."""
from functools import lru_cache
from PIL import Image, ImageDraw
from art import (MINT, CORAL, WHITE, MONO, HEAVY, SMOOTH, display,
                 font, span, write, ring, rise)
from live.timing import PICKS, TAKES, trace, repairs

LEFT = 92
BOARD_X, BOARD_Y, BOARD_W = 1124, 432, 708
SCALE = BOARD_W/1080
BOARD_H = round(835*SCALE)
CENTRE = BOARD_X + BOARD_W//2
SCRUB_DURATION = .46

@lru_cache(maxsize=10)
def keyboard(name, index):
    with Image.open(TAKES/name/f'{index}.png') as source:
        assert source.size==(1080,835)
        return source.convert('RGB').resize((BOARD_W,BOARD_H),SMOOTH)

def point(x,y):
    return BOARD_X+x*SCALE, BOARD_Y+y*SCALE

def tap(im,x,y,age,pick=False):
    if not 0<=age<.32: return
    x,y=point(x,y)
    ring(im,x,y,age*1.65+.01,82 if pick else 58)
    radius=round((22 if pick else 15)*(1-rise(age,.05,.23)))
    if radius:
        ImageDraw.Draw(im).ellipse((x-radius,y-radius,x+radius,y+radius),fill=MINT)

def swipe(im,remaining):
    # Match the five Android move samples. The reversal puts the caret back one place.
    t=SCRUB_DURATION-remaining
    x=span(t,(0,670),(.09,620),(.18,567),(.31,501),(SCRUB_DURATION,558))
    start=point(670,751)
    end=point(x,751)
    ImageDraw.Draw(im).line((start,end),MINT,width=9)
    tap(im,x,751,.03)
    return round(span(t,(0,0),(.31,-5),(SCRUB_DURATION,-4)))

def select(im,slot):
    x,y=point((180,540,837)[slot],63)
    half=(93,126,69)[slot]
    ImageDraw.Draw(im).rounded_rectangle((x-half,y-34,x+half,y+34),18,outline=MINT,width=5)

def play(im,shot,now,fg,accent):
    i,age=shot.active(now)
    frames=trace(shot.name)
    f=frames[i]
    pic=keyboard(shot.name,i)
    display(im,pic,CENTRE,BOARD_Y+BOARD_H/2,BOARD_W,(0,0,*pic.size))
    if i>shot.initial and f['key']!='>':
        tap(im,f['x'],f['y'],age,f['key'] in PICKS)
    offset=0
    typo=False
    if i+1<len(frames):
        nxt=frames[i+1]
        remaining=shot.beats()[i+1]-now
        typo=repairs(f,nxt)
        if nxt['key']=='>' and remaining<=SCRUB_DURATION:
            offset=swipe(im,remaining)
        if nxt['key'] in PICKS or typo:
            slot=1 if typo else PICKS.index(nxt['key'])
            select(im,slot)
            if remaining+age>.36:
                cue='SPACE TO CORRECT' if typo else ('TAP LEFT','TAP THE CENTRE','TAP RIGHT')[slot]
                write(im,cue,CENTRE,214,28,fg,MONO,'c')
                write(im,f['row'][slot],CENTRE,310,82,accent,HEAVY,'c',660)
    return f['text'],f['caret']+offset,typo,age

def typeset(im,state,fg,accent,*,lines=(),size=148,top=338,face=HEAVY,highlight=1):
    """Fixed line starts keep previous words still while a prediction expands."""
    text,caret,typo,age=state
    starts=(0,*lines)
    draw=ImageDraw.Draw(im)
    style=font(face,size)
    for i,start in enumerate(starts):
        if start>len(text): break
        last=i+1==len(starts)
        stop=len(text)+1 if last else starts[i+1]
        line=text[start:stop]
        base=top+round(i*size*1.07)
        color=accent if i>=highlight else fg
        if typo and start<=caret<stop:
            color=CORAL if fg==WHITE else '#A41C28'
        assert style.getlength(line.rstrip())<985,(line,size)
        draw.text((LEFT,base),line,fill=color,font=style,anchor='ls')
        if start<=caret<stop and (age<.5 or age%.84<.51):
            x=LEFT+style.getlength(line[:caret-start])
            assert x<1094,(line,x)
            draw.rectangle((x,base-.78*size,x+max(6,size*.06),base+size*.12),accent)
