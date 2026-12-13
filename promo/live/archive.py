"""Include only the synthetic demo inputs that appear in the edit."""
from pathlib import Path
from zipfile import ZipFile
from art import ROOT
from live.timing import TAKES, SHOTS, trace

def archive(output):
    with ZipFile(output,'w') as z:
        z.write(ROOT/'pause.mp4','pause.mp4')
        for shot in SHOTS:
            folder=TAKES/shot.name
            paths=[folder/'trace',*(folder/f"{f['id']}.png" for f in trace(shot.name))]
            for path in paths:
                z.write(path,path.relative_to(ROOT))

if __name__=='__main__':
    archive(Path('dist/promo/Kbd-live-takes.zip'))
