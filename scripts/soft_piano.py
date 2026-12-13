"""A damped piano voice for short key taps. Rendered once during the build."""

import math
import random

# A little more sustain than the original sound, short enough for six overlapping notes.
DURATION = .520
ATTACK = .004
RELEASE = .110
MID_REGISTER_HZ = 330
LEVEL = .185
# Relative level and decay time at the middle of the keyboard, in harmonic order.
STRINGS = ((1., .165), (.54, .118), (.31, .090), (.14, .072),
           (.09, .057), (.055, .041), (.035, .034), (.015, .025))
STIFFNESS = .00028
UNISON_SPREAD = .0029
SECOND_STRING_WEIGHT = .42
BRIDGE_POSITION = .118
HAMMER_DECAY = .009
HAMMER_LEVEL = .098
HAMMER_CUTOFF_HZ = 1450
# A brief knock gives the instrument a sense of size even on high notes.
BODY_MODES = ((119, .083, .020), (233, .067, .014), (472, .048, .012))


def _partials(frequency):
    register = frequency / MID_REGISTER_HZ
    # Higher strings are stiffer. Anchor the fundamental to the score's exact pitch.
    stiffness = STIFFNESS * register ** .65
    for harmonic, (level, decay) in enumerate(STRINGS, 1):
        stretch = math.sqrt((1 + stiffness * harmonic ** 2) / (1 + stiffness))
        pitch = frequency * harmonic * stretch
        # Soft felt favours the lower partials. Keep some brightness on bass notes.
        colour = min(1.6, register ** (-.45 * (harmonic - 1) / harmonic))
        level *= colour * math.sin(math.pi * BRIDGE_POSITION * harmonic) / (
            harmonic * math.sin(math.pi * BRIDGE_POSITION))
        decay *= register ** -.16
        yield pitch, level * (1 - SECOND_STRING_WEIGHT), decay
        yield pitch * (1 + UNISON_SPREAD), level * SECOND_STRING_WEIGHT, decay


def piano(frequency, rate):
    frames = round(rate * DURATION)
    signal = [0.] * frames
    for pitch, level, decay in (*_partials(frequency), *BODY_MODES):
        step = math.tau * pitch / rate
        attenuation = math.exp(-1 / (rate * decay))
        for index in range(frames):
            signal[index] += level * math.sin(step * index)
            level *= attenuation

    # Repeatable filtered hammer noise, unique to each key and independent of typing.
    noise = random.Random(round(frequency))
    pole = math.exp(-math.tau * HAMMER_CUTOFF_HZ / rate)
    hammer = 0.
    for index, strings in enumerate(signal):
        time = index / rate
        hammer = pole * hammer + (1 - pole) * noise.uniform(-1, 1)
        contact = HAMMER_LEVEL * hammer * math.exp(-time / HAMMER_DECAY)
        envelope = min(1., time / ATTACK, (DURATION - time) / RELEASE)
        yield envelope * (LEVEL * strings + contact)
