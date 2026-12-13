#!/usr/bin/env python3
"""Synthesize Kbd notes and optional demo audio without bundling the recording."""

import argparse
import math
from pathlib import Path
import struct
import wave

from soft_piano import piano


SAMPLE_RATE = 24_000
DURATION = 0.118
ATTACK = 0.0014
DECAY = 0.032
RELEASE = 0.014
OVERTONE_DECAY = 0.011
PEAK = 0.37
LOWEST_NOTE = 36
HIGHEST_NOTE = 81


# A short, rounded lead. The higher partials fade first, leaving room for fast taps.
LEAD_DURATION = .245
LEAD_ATTACK = .003
LEAD_RELEASE = .034
LEAD_PEAK = .32
# Harmonic, relative amplitude and decay time in seconds.
LEAD_PARTIALS = ((1, 1., .079), (2, .36, .046), (3, .11, .028), (4, .05, .015))
CONCERT_A_HZ = 440
CONCERT_A_MIDI = 69
SEMITONES_PER_OCTAVE = 12
PCM_MAX = 32767
PREVIEW_TAPS_PER_SECOND = 5
PREVIEW_LOOPS = 2
UNITS_PER_BEAT = 2


def lead(frequency):
    for frame in range(round(SAMPLE_RATE * LEAD_DURATION)):
        time = frame / SAMPLE_RATE
        phase = math.tau * frequency * time
        envelope = min(1, time / LEAD_ATTACK, (LEAD_DURATION - time) / LEAD_RELEASE)
        tone = sum(gain * math.sin(harmonic * phase) * math.exp(-time / decay)
                   for harmonic, gain, decay in LEAD_PARTIALS)
        yield LEAD_PEAK * envelope * tone


def chromatic(frequency):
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
        yield envelope * (math.sin(phase) + overtones)


def write_audio(path, samples):
    frames = bytearray()
    for sample in samples:
        if abs(sample) > 1:
            raise ValueError("Clipping in " + str(path))
        frames.extend(struct.pack("<h", round(PCM_MAX * sample)))
    with wave.open(str(path), "wb") as output:
        output.setparams((1, 2, SAMPLE_RATE, 0, "NONE", "not compressed"))
        output.writeframes(frames)


def frequency(note):
    return CONCERT_A_HZ * 2 ** ((note - CONCERT_A_MIDI) / SEMITONES_PER_OCTAVE)


def preview(score, sounds, seconds_per_tap, units=None):
    # Overlap the note tails as SoundPool does during fast typing.
    frame_per_unit = seconds_per_tap * SAMPLE_RATE / UNITS_PER_BEAT
    time = 0
    positions = []
    for duration in units if units is not None else [UNITS_PER_BEAT] * len(score):
        positions.append(round(time * frame_per_unit))
        time += duration
    output = [0.] * (positions[-1] + len(sounds[score[-1]]))
    for pos, note in zip(positions, score):
        for offset, sample in enumerate(sounds[note]):
            output[pos + offset] += sample
    return output


def read_score(path):
    score = []
    units = []
    for token in path.read_text().split():
        note, _, duration = token.partition(":")
        score.append(int(note))
        units.append(int(duration) if duration else UNITS_PER_BEAT)
    if not score or not all(LOWEST_NOTE <= n <= HIGHEST_NOTE for n in score):
        raise ValueError("Expected a nonempty score in the keyboard register")
    if any(duration <= 0 for duration in units):
        raise ValueError("Expected positive durations")
    return score, units


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("--score", type=Path)
    parser.add_argument("--preview", type=Path)
    parser.add_argument("--preview-loops", type=int, default=PREVIEW_LOOPS)
    parser.add_argument("--piano", action="store_true", help="Render the full soft piano register")
    args = parser.parse_args()
    if args.preview_loops <= 0 or (args.preview and not args.score):
        parser.error("A preview needs a score and a positive loop count")
    try:
        score, units = read_score(args.score) if args.score else ([], [])
    except ValueError as error:
        parser.error(str(error))

    # The piano bank also covers unscripted chromatic taps.
    notes = range(LOWEST_NOTE, HIGHEST_NOTE + 1) if args.piano or not score else sorted(set(score))
    original = lead if score else chromatic
    args.directory.mkdir(parents=True, exist_ok=True)
    sounds = {}
    for note in notes:
        hz = frequency(note)
        samples = list(piano(hz, SAMPLE_RATE) if args.piano else original(hz))
        write_audio(args.directory / f"{note}.wav", samples)
        if args.preview:
            sounds[note] = samples
    if args.preview:
        loops = args.preview_loops
        write_audio(args.preview, preview(score * loops, sounds, 1 / PREVIEW_TAPS_PER_SECOND, units * loops))


if __name__ == "__main__":
    main()
