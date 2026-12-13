"""Extract the review sheet and poster from the actual distribution encode."""
from pathlib import Path
import subprocess
import os
from PIL import Image, ImageDraw
from art import INK, ICE, MONO, font

MOVIE=Path("dist/promo/Kbd.mp4")
PROOF_TIMES=(1.72,5.9,11.53,15.11,18.79,24.49,28.06,35.18,37.91,43.31,
             45.96,50.17,59.88,65.89,68.41,74.89,76.96,78.3,80.31,84.21)
POSTER=1.62
if os.environ.get('KBD_LIVE')=='1':
    MOVIE=MOVIE.with_name(MOVIE.stem+'-live.mp4')
    POSTER=5.78
    PROOF_TIMES=(3.68,5.78,9.61,15.70,19.10,23.01,24.34,28.72,35.12,37.91,
                 43.77,50.22,59.18,62.84,69.68,72.97,74.91,76.96,80.33,84.21)
ROWS,COLUMNS=5,4
CELL_W,CELL_H=576,324
GUTTER=18
FOOTER=41

def extract(t):
    data=subprocess.check_output(['ffmpeg','-v','error','-ss',str(t),'-i',MOVIE,
        '-map','0:v','-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-'])
    return Image.frombytes('RGB',(1920,1080),data)

def proof():
    result=Image.new("RGB",((CELL_W+GUTTER)*COLUMNS+GUTTER,(CELL_H+FOOTER)*ROWS+GUTTER),INK)
    draw=ImageDraw.Draw(result)
    for i,at in enumerate(PROOF_TIMES):
        x=(CELL_W+GUTTER)*(i%COLUMNS)+GUTTER
        y=(CELL_H+FOOTER)*(i//COLUMNS)+GUTTER
        result.paste(extract(at).resize((CELL_W,CELL_H),Image.Resampling.LANCZOS),(x,y))
        draw.text((x+4,y+CELL_H+6),f'{int(at//60):02}:{at%60:05.2f}',font=font(MONO,18),fill=ICE)
    result.save(MOVIE.with_name(MOVIE.stem+'-frames.jpg'),quality=95,subsampling=0)
    extract(POSTER).save(MOVIE.with_name(MOVIE.stem+'-poster.jpg'),quality=97,subsampling=0)

if __name__=='__main__':
    proof()
