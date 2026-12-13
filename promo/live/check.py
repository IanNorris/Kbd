"""Regression checks against the approved demo takes. No phone is required."""
import unittest
from PIL import Image
from art import FPS, SIZE, clip
from live.editor import SCRUB_DURATION, keyboard, swipe
from live.scenes import SOURCES, STYLES, compose
from live.timing import SHOTS, events, repairs, trace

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

    def test_scrub(self):
        im=Image.new('RGB',SIZE)
        offsets=[swipe(im,t) for t in (SCRUB_DURATION,.15,0)]
        self.assertEqual(offsets,[0,-5,-4])

    def test_pause(self):
        switch=(930,1294,1032,1372)
        self.assertNotEqual(clip('pause',.5).crop(switch).tobytes(),
                            clip('pause',2).crop(switch).tobytes())
        self.assertFalse(any(67.55<=at<70.71 for at,_,_ in events()))

    def test_chapters(self):
        for i,(_,name) in enumerate(SOURCES):
            with self.subTest(chapter=name):
                self.assertEqual(compose(i,.7).size,SIZE)

if __name__=='__main__':
    unittest.main()
