"""Regression checks against the approved demo takes. No phone is required."""
import unittest
from PIL import Image
from art import FPS, SIZE, clip
from live.editor import SCRUB_DURATION, keyboard, swipe
from live.scenes import SOURCES, STYLES, compose
from live.timing import SHOTS, events, repairs, trace, audience, END_KEYS, END_START
from live.closing import NOTICE
from pathlib import Path

class DemoTest(unittest.TestCase):
    def test_inputs(self):
        self.assertEqual(set(STYLES), {s.name for s in SHOTS})
        for s in SHOTS:
            beats=s.beats()[s.initial:]
            self.assertEqual(beats[0],s.start)
            self.assertAlmostEqual(beats[-1],s.finish)
            for i,t in enumerate(beats,s.initial):
                with self.subTest(take=s.name,frame=i):
                    self.assertEqual(s.active(t)[0],i)
                    keyboard(s.name,i)
            self.assertTrue(all(b-a>1/FPS for a,b in zip(beats,beats[1:])))

    def test_corrections(self):
        def fixes(name):
            return [(a['text'],b['text']) for a,b in zip(trace(name),trace(name)[1:]) if repairs(a,b)]
        self.assertEqual(fixes('mash'),[('lpcsl','local '),('local acconut','local account ')])
        self.assertEqual(fixes('repair'),[])
        self.assertEqual(trace('repair')[-1]['text'],'Ship clean code now')

    def test_centre_pair(self):
        first,second,done=trace('before')[-4:-1]
        self.assertEqual((first['row'][1],second['row'][1]),('before you say','it'))
        self.assertEqual(second['key']+done['key'],'**')
        self.assertEqual(done['text'],'It knows what you want to say before you say it')

    def test_preferences(self):
        frames=trace("preferences")
        self.assertEqual(frames[-1]['text'].strip(),"No matter your_preferences. We won't judge.")
        self.assertTrue(any(f['key']=='_' and f['text'].endswith('your_') for f in frames))
        picks=[f['text'] for f in frames if f['key'] in ('[','*',']')]
        self.assertIn("No matter your_preferences",picks)
        self.assertIn("No matter your_preferences. We won't",picks)

    def test_method_and_privacy_copy(self):
        method=trace('method')
        self.assertEqual(method[-1]['text'],'GetWithIt()')
        self.assertEqual(method[-2]['text'],'GetWithIt(')
        self.assertEqual(trace('adfree')[-1]['text'],'No "personalisation" services (aka ads)')
        for name in ('method','adfree'):
            self.assertTrue(any(f['key'] in ('[','*',']') for f in trace(name)))

    def test_end_edit(self):
        self.assertEqual(audience(2),'programmers.')
        self.assertEqual(audience(3),'')
        self.assertEqual(audience(4),'everyone.')
        taps={at for at,_,_ in events()}
        for at,_ in END_KEYS:
            self.assertIn(END_START+at,taps)
        script=Path(__file__).with_name('SCRIPT.md').read_text()
        for line in NOTICE:
            self.assertIn(line,script)

    def test_scrub(self):
        im=Image.new('RGB',SIZE)
        offsets=[swipe(im,t) for t in (SCRUB_DURATION,.15,0)]
        self.assertEqual(offsets,[0,-5,-4])

    def test_pause(self):
        switch=(930,1294,1032,1372)
        self.assertNotEqual(clip('pause',.5).crop(switch).tobytes(),
                            clip('pause',2).crop(switch).tobytes())
        starts={name:t for t,name in SOURCES}
        self.assertFalse(any(starts['incognito']<=at<starts['predict'] for at,_,_ in events()))

    def test_chapters(self):
        for i,(_,name) in enumerate(SOURCES):
            with self.subTest(chapter=name):
                self.assertEqual(compose(i,.7).size,SIZE)

if __name__=='__main__':
    unittest.main()
