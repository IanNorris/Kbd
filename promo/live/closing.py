"""Closing card. Keep the link and disclosure locked during the final edit."""
from PIL import ImageDraw
from art import (BODY, HEAVY, MONO, WHITE, MINT, ICE, clamp, drop, font, ground,
                 mark, ridges, rise, smooth, write)
from film import LINK, cursor
from live.timing import OLD_WORD, NEW_WORD, TYPE_AT, END_KEYS, ERASE_AT, audience

PREFIX='An Android keyboard for '
NOTICE=('Real predictions. We taught Kbd some phrases by repeating them.',
        'Typing speed adjusted for readability.')
CENTRE=960

def tagline(im,t):
    word=audience(t)
    face=font(BODY,66)
    # Re-centre once during replacement so the prefix stays still while deleting.
    left=CENTRE-face.getlength(PREFIX+OLD_WORD)/2
    travel=(face.getlength(OLD_WORD)-face.getlength(NEW_WORD))/2
    x=left+travel*smooth(t,TYPE_AT-.14,.95)
    base=522+round(23*(1-rise(t,.19,.4)))
    if t<.19: return
    draw=ImageDraw.Draw(im)
    draw.text((x,base),PREFIX,font=face,fill=ICE,anchor='ls')
    x+=face.getlength(PREFIX)
    draw.text((x,base),word,font=face,fill=WHITE,anchor='ls')
    if ERASE_AT-.32<t<END_KEYS[-1][0]+.32:
        cursor(im,x+face.getlength(word)+6,base-24,65,MINT)

def closing(t):
    im=ground()
    ridges(im,t,-125,779,"#203B5A",710,.4,-.48)
    ridges(im,t,1980,112,"#294769",815,.4,.48)
    mark(im,475,135,276,ICE,MINT,t+.18)
    drop(im,'Kbd',t+.03,829,235,327,WHITE,HEAVY,delay=.075)
    tagline(im,t)
    chars=round(len(LINK)*clamp((t-.54)/.74))
    face=font(MONO,94)
    x=CENTRE-face.getlength(LINK)/2
    if chars: write(im,LINK[:chars],x,673,94,MINT,MONO)
    if chars<len(LINK):
        cursor(im,x+face.getlength(LINK[:chars])+12,669,104)
    for i,line in enumerate(NOTICE):
        write(im,line,CENTRE,879+i*62,44,ICE,BODY,'c')
    return im
