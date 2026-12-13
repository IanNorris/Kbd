"""Mix the same chromatic samples as the APK with the supplied instrumental."""
from functools import lru_cache
from pathlib import Path
import subprocess
import sys
import wave
import numpy as np

ROOT = Path("build/promo")
NOTES = ROOT / "notes"
RATE=48000
TAP_GAIN=.57
MUSIC_GAIN=1.08
STEREO=2
SCALE={" ":43, ".":44, "#":46, "^":47, "<":57, "@":60}
for first,letters in [(72,'1234567890'),(60,'qwertyuiop'),(48,'asdfghjkl'),(36,'zxcvbnm')]:
    SCALE.update({letter:first+i for i,letter in enumerate(letters)})

@lru_cache
def sample(note):
    with wave.open(str(NOTES / f"{note}.wav"),'rb') as f:
        rate=f.getframerate()
        frames=f.getnframes()
        values=np.frombuffer(f.readframes(frames),'<i2').astype('f')/32768
    return np.interp(np.arange(round(frames*RATE/rate))*rate/RATE,np.arange(frames),values)

def line(at,keys,interval=.13,gain=1):
    for i,key in enumerate(keys):
        yield at+i*interval,SCALE[key],gain

def taps():
    # Key releases follow the edited action, including the suggested-word picks and spaces.
    for t,k in [(2.45,'a'),(3.12,'^'),(3.64,'p'),(4.26,' ')]:
        yield from line(t,k,gain=.66)
    yield from line(6.95,"^can ^nina meet ^tom at noon.",.148,.72)
    yield from line(19.69,"lpcsl",.16)
    yield from line(21.08,' ')
    yield from line(21.78,"acconut",.203)
    yield from line(23.82,' ')
    yield from line(25.09,'^donut^d^b',.186)
    yield from line(27.79,' ')
    yield from line(29.36,'^get',.204)
    yield from line(30.67,'^widg',.217)
    yield from line(32.96,'^widt',.203)
    yield from line(39.16,'ops#',.29)
    yield from line(40.72,'@')
    yield from line(44.32,'3.14159',.19)
    yield from line(46.43,'www.^my^doma',.129)
    yield from line(48.91,'.')
    yield from line(54.54,'e')
    yield from line(57.73,'clean ',.296)
    yield from line(69.35,'^deploy ',.212)
    yield from line(71.98,'l')
    yield from line(75.62,'.')
    yield from line(76.16,'.')
    yield from line(76.45,'rocket',.065,.72)
    yield from line(77.49,'<')
    yield from line(79.99,'qwerty',.103,1.45)
    # The short closing answer echoes the logo's seven note-shaped keys.
    yield from line(81.14,'qtu',.132,.92)

def mix(track, cues=taps, filename="master.wav"):
    subprocess.run(['python3','scripts/key-sounds.py',NOTES],check=True)
    decoded=subprocess.check_output(['ffmpeg','-v','error','-i',track,'-map','0:a:0',
        '-ar',str(RATE),'-ac','2','-f','f32le','-'])
    music=np.frombuffer(decoded,'<f4').reshape((-1,STEREO))*MUSIC_GAIN
    fx=np.zeros_like(music)
    for at,note,weight in cues():
        begin=round(at*RATE)
        value=sample(note)*TAP_GAIN*weight
        fx[begin:begin+len(value)] += value[:,None]
    master=music+fx
    if np.max(abs(master))>.95: raise ValueError("Check headroom")
    with wave.open(str(ROOT/filename),'wb') as file:
        file.setparams((STEREO,2,RATE,0,'NONE','not compressed'))
        file.writeframes(np.rint(master*32767).astype('<i2').tobytes())
    print(f"{len(master)/RATE:.3f}s, {len(list(cues()))} events, sample peak {np.max(abs(master)):.3f}")

if __name__=='__main__':
    mix(sys.argv[1])
