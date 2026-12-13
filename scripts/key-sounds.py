#!/usr/bin/env python3
"""Render Kbd's equal-tempered tap notes as uncompressed mono PCM."""

import argparse
import math
from pathlib import Path
import struct
import wave


SAMPLE_RATE = 24_000
DURATION = 0.118
ATTACK = 0.0014
DECAY = 0.032
RELEASE = 0.014
OVERTONE_DECAY = 0.011
PEAK = 0.37
LOWEST_NOTE = 36
HIGHEST_NOTE = 81


def write_note(path, note):
    frequency = 440 * 2 ** ((note - 69) / 12)
    frames = bytearray()
    for frame in range(round(SAMPLE_RATE * DURATION)):
        time = frame / SAMPLE_RATE
        phase = math.tau * frequency * time
        attack = min(1, time / ATTACK)
        release = min(1, (DURATION - time) / RELEASE)
        envelope = PEAK * attack * math.exp(-time / DECAY) * release
        # The short upper partials give the pluck a distinct onset on phone speakers.
        overtones = math.exp(-time / OVERTONE_DECAY) * (
            0.32 * math.sin(2 * phase) + 0.18 * math.sin(4 * phase)
        )
        sample = envelope * (math.sin(phase) + overtones)
        frames.extend(struct.pack("<h", round(32767 * sample)))
    with wave.open(str(path), "wb") as output:
        output.setparams((1, 2, SAMPLE_RATE, 0, "NONE", "not compressed"))
        output.writeframes(frames)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    directory = parser.parse_args().directory
    directory.mkdir(parents=True, exist_ok=True)
    for note in range(LOWEST_NOTE, HIGHEST_NOTE + 1):
        write_note(directory / f"{note}.wav", note)


if __name__ == "__main__":
    main()
