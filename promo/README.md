# Off script, or OnScript?

[The shot list](SCRIPT.md) sets the order and copy. The master uses Open Source Input, the supplied instrumental. The track, raw media and renders stay local. The GitHub end card points to the project repository. Its owner controls when to grant access.

## Rebuild the local edit

The master uses Python 3 with Pillow and NumPy, FFmpeg with libx264, ffprobe, fontconfig, JetBrains Mono Bold and the Fira Sans family including Compressed Heavy. The render locates Fira’s OpenType faces in one directory. The [kinetic-reel guide](https://github.com/tuzhechen2005/opus-video-skills/tree/HEAD/skills/kinetic-reel) informed the timing, shape transitions and frame review. The compositor and music cues here are specific to Kbd.

From the checkout root, put the local take archive in place if the build directory is empty. The archive contains editor and emulator media only. Keep the supplied MP3 separate.

```sh
mkdir -p build/promo
unzip -o dist/promo/Kbd-takes.zip -d build/promo
python3 promo/frames.py anchor adjust practice mash custom first end alias number domain scrub incognito predict ship rocket restore music
python3 promo/render.py all
bash promo/finish.sh "/path/to/Open Source Input.mp3"
python3 promo/proof.py
```

To check individual frames use `python3 promo/render.py check 5.9 14.5 35.1`. To re-render specific shots use their zero-based indexes, for example `python3 promo/render.py 0 14`, then run the last two steps again.

## Camera and notes

- [editor](editor) is a separate empty text field with no permissions or prediction logic. Build it with `bash promo/editor/build.sh` and install the resulting `build/promo/field/editor.apk` alongside Kbd on a disposable Android 14 emulator. The first captures use Kbd 0.2.1. The musical switch uses 0.2.2.
- [capture.py](capture.py) drives the Android screen recorder at 1080 × 2160, 420 dpi, with three-button navigation and touch indicators. It targets only emulator-5582. Select Kbd and set ANDROID_SERIAL to emulator-5582. Use `python3 promo/capture.py '' editor=plain`, wait for the keyboard and run `python3 promo/capture.py mash 'lpcsl' pause=.6 ' ' pause=.3 'acconut' pause=.65 ' '`. Check the final PNG and the complete movie before cutting. ADB timings vary between boots.
- [practise.py](practise.py) exercises the 27 guided phrases with synthetic offsets. Start at the first prompt with the adjusted board in the captured position. Original and fitted regions are normalised to the same row height for the wipe. The before and after error counts are deliberately outside the crop.
- [frames.py](frames.py) keeps variable-rate Android timestamps and generates review strips. [film.py](film.py) maps local shot time to those source timestamps. [art.py](art.py) provides typography, procedural ridges and compositing. [render.py](render.py) schedules shots and encodes separate H.264 clips.
- [mix.py](mix.py) places the keyboard samples from [the APK generator](../scripts/key-sounds.py) over the music to match the retimed edit. The audio is mixed in post. [finish.sh](finish.sh) assembles the MP4 and [proof.py](proof.py) checks the distribution file by extracting frames for the poster and review sheet.

## Live typing cut

[Second script](live/SCRIPT.md) uses the same track. It keeps a fixed keyboard in the corner and enlarges the demo field. The language pack in these takes is the local development pack. A fresh install using only the built-in vocabulary can give different suggestions. The demo profile rehearsed the final sentence seven times. The Incognito switch and its label come from 0.2.3.

To rebuild from the two local take archives, run these commands from the checkout root with the same tools as above.

```sh
mkdir -p build/promo
unzip -o dist/promo/Kbd-takes.zip -d build/promo
unzip -o dist/promo/Kbd-live-takes.zip -d build/promo
python3 promo/frames.py anchor adjust practice alias pause ship rocket restore music
PYTHONPATH=promo python3 -m live.check
bash promo/live.sh "/path/to/Open Source Input.mp3"
```

Use `KBD_LIVE=1 python3 promo/render.py check 55.9 68.1 69.4 71 72.9 74.6` to preview frames. For a partial rebuild, append shot indexes after the track path. The script checks the assembled file by decoding the full video and audio, then saves Kbd-live.mp4, a poster, a contact sheet and the script in dist/promo. Regenerate the second archive with `PYTHONPATH=promo python3 -m live.archive` after changing the takes.

### Recording the corner keyboard

[Take.java](editor/Take.java) is instrumentation for the separate editor APK. Use a disposable emulator with the capture geometry above and a keyboard top at pixel 1199. The recorder checks for editor focus and the Kbd input window. It saves synthetic editor text, the caret, suggestion labels, tap coordinates and a matching PNG of the input panel in the demo app’s external files directory. Keep all captures local. Screen recording of the settings toggle uses the normal Android capture path.

```sh
adb -s emulator-5582 shell 'am instrument -w -e lines "mash~lpcsl acconut " demo.kbd.editor/.Take'
adb -s emulator-5582 pull /sdcard/Android/data/demo.kbd.editor/files/mash build/promo/live/
```

Each take starts with an empty editor. Separate takes with a semicolon. Separate items within a take with a tilde. A leading plus asks the recorder to type until a matching suggestion appears. An asterisk taps the centre, square brackets choose the sides and a greater-than sign scrubs left with a short reversal. For `your_preferences`, the sequence `#_#|` opens symbols, taps the underscore, cycles to emoji and returns to letters with ABC. The method take uses `+Get~+With~+It~#()`. In prose `%`, `{` and `}` hold 2, 9 and 0 for a double quote and parentheses. Review the actual trace before choosing timing anchors. Suggestions depend on the profile.

- [timing.py](live/timing.py) validates the captured selections and times the key sounds, holds, corrections and two centre taps.
- [editor.py](live/editor.py) projects the matching keyboard crop and typesets the field. The scrub cursor interpolates between the recorded positions.
- [scenes.py](live/scenes.py) composes the chapters. The only suggestion labels are in the Android captures. [closing.py](live/closing.py) animates the final audience change while keeping the disclosure and URL in place.
- [check.py](live/check.py) exercises the local takes, corrections, swipe, switch, phrase and chapter frames.
