"""Keep Android's variable frame timestamps for retiming touch recordings."""
import subprocess
from pathlib import Path
import sys
from PIL import Image, ImageDraw

ROOT = Path("build/promo")
THUMB = (270, 95)
SAMPLES = 4
COLUMNS = 5

def extract(name):
    movie = ROOT / (name + ".mp4")
    output = ROOT / name
    output.mkdir(exist_ok=True)
    times = subprocess.check_output(["ffprobe", "-v","error","-select_streams","v:0",
        "-show_entries","frame=pts_time","-of","csv=p=0", movie],text=True)
    (output/'times').write_text(times)
    subprocess.run(["ffmpeg", "-loglevel", "error","-y","-i", movie,"-fps_mode","passthrough","-enc_time_base","1:90000",
        "-threads","4","-start_number","0",output/"%04d.png"],check=True)
    return [float(t) for t in times.splitlines()]

def contact(name, times):
    frames = list(range(0,len(times),SAMPLES))
    if frames[-1] != len(times)-1:
        frames.append(len(times)-1)
    width, height = THUMB
    page = Image.new("RGB",(COLUMNS*width, (height+16)*((len(frames)+COLUMNS-1)//COLUMNS)))
    for i,index in enumerate(frames):
        pic=Image.open(ROOT/name/f"{index:04d}.png")
        x,y=(i%COLUMNS)*width, (i//COLUMNS)*(height+16)
        page.paste(pic.crop((0,995,1080,1375)).resize(THUMB),(x,y))
        ImageDraw.Draw(page).text((x+3,y+height),f"{index}   {times[index]:.2f}")
    page.save(ROOT/(name+'-check.png'))

if __name__=="__main__":
    for name in sys.argv[1:]:
        contact(name,extract(name))
