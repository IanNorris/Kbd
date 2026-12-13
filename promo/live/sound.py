"""Mix the timing trace separately to keep the first cut reproducible."""
import sys
from mix import mix
from live.timing import events

if __name__=='__main__':
    mix(sys.argv[1],events,'live.wav')
