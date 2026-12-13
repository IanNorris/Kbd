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

- [editor](editor) is a separate empty text field with no permissions, prediction logic or saved text. Build it with `bash promo/editor/build.sh` and install the resulting `build/promo/field/editor.apk` alongside Kbd on a disposable Android 14 emulator. The first captures use Kbd 0.2.1. The musical switch uses 0.2.2.
- [capture.py](capture.py) drives the Android screen recorder at 1080 × 2160, 420 dpi, with three-button navigation and touch indicators. It targets only emulator-5582. Select Kbd and set ANDROID_SERIAL to emulator-5582. Use `python3 promo/capture.py '' editor=plain`, wait for the keyboard and run `python3 promo/capture.py mash 'lpcsl' pause=.6 ' ' pause=.3 'acconut' pause=.65 ' '`. Check the final PNG and the complete movie before cutting. ADB timings vary between boots.
- [practise.py](practise.py) exercises the 27 guided phrases with synthetic offsets. Start at the first prompt with the adjusted board in the captured position. Original and fitted regions are normalised to the same row height for the wipe. The before and after error counts are deliberately outside the crop.
- [frames.py](frames.py) keeps variable-rate Android timestamps and generates review strips. [film.py](film.py) maps local shot time to those source timestamps. [art.py](art.py) provides typography, procedural ridges and compositing. [render.py](render.py) schedules shots and encodes separate H.264 clips.
- [mix.py](mix.py) places the keyboard samples from [the APK generator](../scripts/key-sounds.py) over the music to match the retimed edit. The audio is mixed in post. [finish.sh](finish.sh) assembles the MP4 and [proof.py](proof.py) checks the distribution file by extracting frames for the poster and review sheet.
