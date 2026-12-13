"""Film Kbd on a disposable portrait AVD using the release APK."""
import os
from pathlib import Path
import subprocess
import sys
import time

ROOT = Path("build/promo")
WIDTH = 1080
ROW = 142
TOP = 1325
SERIAL = os.environ["ANDROID_SERIAL"]
if SERIAL != "emulator-5582":
    raise SystemExit("Select the KbdPromo emulator")
KEYS = {"^": (80,1820), "<": (990,1820), ".": (918,1960), " ": (480,1960),
        "#": (55,1960), "@": (54,1537), "[": (180,1260), "]": (839,1260),
        "*": (540,1260), "|": (1000,1960)}
for i, (row, start) in enumerate([("1234567890",.5), ("qwertyuiop",.5), ("asdfghjkl",1), ("zxcvbnm",2)]):
    for j, key in enumerate(row):
        KEYS[key] = (round((start+j)*WIDTH/10),round(TOP+(i+.5)*ROW))

def adb(*args):
    subprocess.run(["adb","-s",SERIAL,*args],check=True)

def type_keys(keys):
    sequence=[]
    for key in keys:
        x,y=KEYS[key]
        sequence.append(f"input swipe {x} {y} {x} {y} 95")
    adb("shell","; ".join(sequence))

def still(name):
    time.sleep(.65)
    with (ROOT / (name+".png")).open("wb") as f:
        subprocess.run(["adb","-s",SERIAL,"exec-out","screencap","-p"],stdout=f,check=True)

def shoot(name, actions):
    if name:
        dest=f"/sdcard/{name}.mp4"
        recording=subprocess.Popen(["adb","-s",SERIAL,"shell","screenrecord","--bit-rate","16000000",dest])
        time.sleep(1.4)
    start=time.monotonic()
    for command in actions:
        print(name,round(time.monotonic()-start,2),command,flush=True)
        if command.startswith("editor="):
            adb("shell","am","start","-S","-n","demo.kbd.editor/.Editor","--es","mode",command.split("=")[1])
            time.sleep(2)
        elif command.startswith("snap="):
            still(command.split("=")[1])
        elif command.startswith("shell="):
            adb("shell",command.split("=",1)[1])
        elif command.startswith("pause="):
            time.sleep(float(command.split("=")[1]))
        else:
            type_keys(command)
    if name:
        time.sleep(1.5)
        adb("shell","pkill -INT -x screenrecord")
        recording.wait(timeout=15)
        adb("pull",dest,str(ROOT))
        still(name)

if __name__ == "__main__":
    shoot(sys.argv[1],sys.argv[2:])
