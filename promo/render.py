"""Render independent shots or proof sheets. Each frame depends only on its time."""
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path
import math
import os
import subprocess
import sys
from PIL import Image, ImageDraw
from art import FPS, SIZE, ROOT, INK, MINT, BLUE, WHITE, smooth
import film

LIVE=os.environ.get('KBD_LIVE')=='1'
OUTPUT=ROOT/('live-cuts' if LIVE else 'cuts')
OUTPUT.mkdir(exist_ok=True)
SOURCES=[
    (0,'setup'),(6.61,'learn'),(12.76,'touchmap'),(15.98,'eyes'),
    (19.51,'mash'),(24.88,'offscript'),(29.17,'onscript'),(35.58,'preferences'),
    (38.79,'mail'),(44.12,'dots'),(50.51,'scrub'),(60.62,'privacy'),
    (66.46,'personal'),(69.09,'predict'),(75.46,'reel'),(81.04,'end'),
]
WIPES={'setup':MINT,'learn':INK,'mash':WHITE,'onscript':MINT,'mail':WHITE,'dots':INK,
       'scrub':BLUE,'predict':MINT,'reel':INK}

if LIVE:
    from live.scenes import SOURCES, WIPES, compose
FRAMES=[round(s*FPS) for s,_ in SOURCES]+[round(film.END*FPS)]

def frame(index,number):
    name=SOURCES[index][1]
    im=compose(index,number/FPS) if LIVE else getattr(film,name)(number/FPS)
    remain=(FRAMES[index+1]-FRAMES[index]-number)/FPS
    if name in WIPES and remain<.24:
        # Offset the keyboard rows as they cover the frame.
        d=ImageDraw.Draw(im)
        for row in range(6):
            width=round(SIZE[0]*smooth(.24-remain,row*.011,.135))
            if width: d.rectangle((0,row*180,width,row*180+180),fill=WIPES[name])
    return im

def render_shot(index):
    name=SOURCES[index][1]
    path=OUTPUT/(name+'.mp4')
    frames=FRAMES[index+1]-FRAMES[index]
    command=['ffmpeg','-v','error','-y','-f','rawvideo','-pixel_format','rgb24',
        '-video_size','1920x1080','-framerate',str(FPS),'-i','-','-an','-vf',
        'scale=out_color_matrix=bt709,format=yuv420p','-color_primaries','bt709',
        '-color_trc','bt709','-colorspace','bt709','-c:v','libx264','-threads','3',
        '-preset','veryfast','-crf','15','-video_track_timescale','90000',path]
    with subprocess.Popen(command,stdin=subprocess.PIPE) as proc:
        for number in range(frames):
            proc.stdin.write(frame(index,number).tobytes())
        proc.stdin.close()
        if proc.wait(): raise RuntimeError(path)
    print(name,frames,flush=True)

def sheet(numbers):
    w,h=480,270
    page=Image.new("RGB",(w*3,h*math.ceil(len(numbers)/3)))
    for i,t in enumerate(numbers):
        n=round(float(t)*FPS)
        index=max(j for j,b in enumerate(FRAMES[:-1]) if b<=n)
        im=frame(index,n-FRAMES[index])
        page.paste(im.resize((w,h)),(i%3*w,i//3*h))
    page.save(ROOT/'check.jpg',quality=97)

if __name__=='__main__':
    if sys.argv[1]=='check':
        sheet(sys.argv[2:])
    else:
        indexes=range(len(SOURCES)) if sys.argv[1]=='all' else [int(number) for number in sys.argv[1:]]
        with ProcessPoolExecutor(max_workers=4) as pool:
            list(pool.map(render_shot,indexes))
        (OUTPUT/'cuts.txt').write_text(''.join(f"file '{name}.mp4'\n" for _,name in SOURCES))
