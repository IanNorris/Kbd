"""Make a demonstration map from synthetic, repeatable thumb offsets on the AVD."""
import random
import re
import subprocess
import xml.etree.ElementTree as ET
from capture import adb, KEYS, TOP, ROW, shoot, still

PRACTICE_TOP, PRACTICE_ROW = 1094, 160
RANDOM = random.Random(54)

def touch(letter):
    x,y=KEYS[letter]
    row=(y-TOP)//ROW
    offset=RANDOM.randint(-15,15)
    if letter==' ': x=RANDOM.choice([254,764])
    elif letter=='^': x=144
    else: x+=-33 if x<540 else 31
    if letter=='f': x=385
    y=PRACTICE_TOP+row*PRACTICE_ROW+80+RANDOM.randint(-30,13)
    if letter==' ': y-=36
    return f"input tap {x+offset} {y}"

def advance():
    adb('shell','uiautomator dump /sdcard/promo.xml >/dev/null')
    page=ET.fromstring(subprocess.check_output(['adb','exec-out','cat','/sdcard/promo.xml']))
    nodes={e.get("text"):e.get("bounds") for e in page.iter('node') if e.get('text')}
    if 'Validation replay' in nodes: return False
    prompt=next(t for t in nodes if t.endswith(('.','?')) and ' ' in t and len(t)<48 and 'Hold' not in t)
    print(prompt,flush=True)
    keys=re.sub('[A-Z]',lambda m:'^'+m[0].lower(),prompt)
    commands=[touch(k) for k in keys if k!='?']
    if keys.endswith('?'):
        commands.extend(['input swipe 918 1815 918 1815 750','input tap 898 1654'])
    x0,y0,x1,y1=map(int,re.findall(r'\d+',nodes.get('Next') or nodes['Results']))
    commands+=['sleep .3',f'input tap {(x0+x1)//2} {(y0+y1)//2}', 'sleep .4']
    adb('shell','; '.join(commands))
    return True

if __name__=='__main__':
    shoot("practice",['shell='+touch(k) for k in '^can ^nina meet ^tom at noon.'])
    adb('shell','input tap 790 463; sleep .6')
    for _ in range(27):
        if not advance(): break
    still('map')
