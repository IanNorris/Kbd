"""One clock for the keyboard crop, entered copy, cursor and soundtrack."""
from bisect import bisect_right
from dataclasses import dataclass
from functools import lru_cache
import json
from art import ROOT, FPS
from mix import SCALE, taps as original_taps

TAKES=ROOT/'live'
PICKS=('[','*',']')

@lru_cache
def trace(name):
    frames=[json.loads(line) for line in (TAKES/name/'trace').read_text().splitlines()]
    for i,f in enumerate(frames):
        assert f['id']==i and 0 <= f['caret'] <= len(f['text'])
        if f['key'] in PICKS:
            choice=frames[i-1]['row'][PICKS.index(f['key'])]
            assert choice and f['text'].strip().endswith(choice), (name,i,choice,f['text'])
    return frames

def repairs(a,b):
    return a['caret']==len(a['text']) and b['key']==' ' and not b['text'].startswith(a['text'])

def weight(a,b):
    if repairs(a,b): return 4.8
    if b['key'] in ('%','{','}'): return 2
    if b['key'] in PICKS: return 2.4
    if b['key']=='^': return .76
    if b['key']==' ': return .7
    return 1

@dataclass(frozen=True)
class Shot:
    name:str
    start:float
    finish:float
    # Extra holds for the two centre taps and the two cursor reversals.
    anchors:tuple=()
    initial:int=0

    @lru_cache
    def beats(self):
        seq=trace(self.name)
        times=[self.start]*len(seq)
        stops=[(self.initial,self.start),*self.anchors,(len(seq)-1,self.finish)]
        for (left,a),(right,b) in zip(stops,stops[1:]):
            assert right>left and b>a
            ws=[weight(seq[i-1],seq[i]) for i in range(left+1,right+1)]
            for i in range(left+1,right+1):
                times[i]=a+(b-a)*sum(ws[:i-left])/sum(ws)
        return times

    def active(self,now):
        times=self.beats()
        at=max(self.initial,bisect_right(times,now)-1)
        return at,now-times[at]

SHOTS=[
    Shot('fittypo',0,5.34,((18,3.23),(19,3.95))),
    Shot('learn',6.61,9.25),Shot('means',9.97,12.05),
    Shot('maptypo',12.76,15.58),Shot('eyes',15.98,18.96,initial=12),
    Shot('mash',19.51,23.81,((5,20.51),(6,21.11),(13,23.15))),
    Shot('off',24.88,26.04),Shot('donut',26.48,28.38),
    Shot('on',29.17,30.77),Shot('method',31.30,34.74,((3,32.13),(6,33.08),(9,33.83))),
    Shot('preferences',35.58,38.23,((10,36.23),(14,36.56),(23,37.19))),
    Shot('mail',38.79,40.72),Shot('spacing',44.12,46.31),
    Shot('pi',46.8,47.68),Shot('website',48.29,50.10),
    Shot('back',50.51,51.93),Shot('scrub',52.27,53.13),
    Shot('repair',53.68,58.94,((13,55.01),(14,56.05),(15,56.49),(16,57.47))),
    Shot('cloud',59.53,60.44),Shot('cloudtypo',60.87,61.90),
    Shot('training',62.18,64.03),Shot('adfree',64.40,67.08,((21,65.83),(28,66.40))),
    Shot('before',70.71,75.18,((23,72.56),(24,73.55),(25,74.54)),initial=8)
]
# The address field is from the original continuous Android take.
ALIAS=[(40.97,1.12,'',0,0,None),(41.05,1.56,'o',918,339,'o'),(41.36,1.73,'op',1026,339,'p'),
       (41.65,1.88,'ops',216,481,'s'),(41.95,2.34,'ops',54,761,'#'),
       (42.40,2.70,'ops@',54,339,'@'),(43.36,3.94,'ops@demo.test',540,63,'*')]

# The final edit is a typesetting cue, separate from the Android demo.
END_START=81.04
OLD_WORD='programmers.'
NEW_WORD='everyone.'
ERASE_AT=2.42
ERASE_STEP=.043
TYPE_AT=3.10
TYPE_STEP=.094
END_KEYS=[(ERASE_AT+i*ERASE_STEP,'<') for i in range(len(OLD_WORD))]
END_KEYS.extend((TYPE_AT+i*TYPE_STEP,key) for i,key in enumerate(NEW_WORD))

def audience(t):
    word=OLD_WORD
    for at,key in END_KEYS:
        if t<at: break
        word=word[:-1] if key=='<' else word+key
    return word

# Underscore shares the physical L key. ABC returns from the emoji panel silently.
PHYSICAL_KEY={'?':'.','_':'l','(':'i',')':'o','%':'2','{':'9','}':'0'}

def events():
    for s in SHOTS:
        for f,at in zip(trace(s.name)[s.initial+1:],s.beats()[s.initial+1:]):
            key=f['key']
            if key in PICKS:
                # Give accepted suggestions a quieter accent.
                yield at,72,.6
            elif key not in ('>','|'):
                yield at,SCALE[PHYSICAL_KEY.get(key,key)],.54
    for at,key in END_KEYS:
        yield END_START+at,SCALE[key],.25 if key=='<' else .48
    for at,note,gain in original_taps():
        if at>=75.46: yield at,note,gain
    for at,_,_,_,_,key in ALIAS[1:]:
        yield at,72 if key=='*' else SCALE[key],.85

if __name__=='__main__':
    for s in SHOTS:
        seq=trace(s.name)
        print(s.name,len(seq)-1,round(min(b-a for a,b in zip(s.beats()[s.initial:],s.beats()[s.initial+1:]))*FPS,1),seq[-1]['text'])
    print('taps',len(list(events())))
