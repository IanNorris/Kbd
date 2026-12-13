"""Test the generated tones without Android or the original trailer recording."""
from pathlib import Path
import runpy
import unittest
from soft_piano import piano

synth = runpy.run_path(str(Path(__file__).with_name("key-sounds.py")))


class NoteTest(unittest.TestCase):
    def test_a_and_octave(self):
        self.assertEqual(synth["frequency"](69), 440)
        self.assertEqual(synth["frequency"](57), 220)

    def test_tone_shapes(self):
        for instrument in ("chromatic", "lead"):
            for note in range(synth["LOWEST_NOTE"], synth["HIGHEST_NOTE"] + 1):
                tone = list(synth[instrument](synth["frequency"](note)))
                with self.subTest(instrument=instrument, pitch=note):
                    self.assertEqual(tone[0], 0)
                    self.assertLess(abs(tone[-1]), .001)
                    self.assertGreater(max(tone), .1)
                    self.assertLess(max(map(abs, tone)), .5)

    def test_soft_piano(self):
        for note in range(synth["LOWEST_NOTE"], synth["HIGHEST_NOTE"] + 1):
            samples = list(piano(synth["frequency"](note), synth["SAMPLE_RATE"]))
            with self.subTest(pitch=note):
                self.assertEqual(samples[0], 0)
                self.assertLess(abs(samples[-1]), .001)
                self.assertTrue(.1 < max(map(abs, samples)) < .5)
                self.assertGreater(len(samples), synth["SAMPLE_RATE"] * synth["LEAD_DURATION"])
        self.assertEqual(samples, list(piano(synth["frequency"](note), synth["SAMPLE_RATE"])))

    def test_overlapping_tails(self):
        samples = {60: [.2, .1, .05], 62: [.4, .3, .2]}
        result = synth["preview"]([60, 62], samples, 2 / synth["SAMPLE_RATE"])
        self.assertEqual(result, [.2, .1, .45, .3, .2])

    def test_relative_durations(self):
        samples = {60: [.2], 62: [.4]}
        result = synth["preview"]([60, 62, 60], samples, 2 / synth["SAMPLE_RATE"], [1, 4, 2])
        self.assertEqual(result, [.2, .4, 0, 0, 0, .2])


if __name__ == "__main__":
    unittest.main()
