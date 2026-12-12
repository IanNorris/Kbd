# Kbd

Kbd is an offline Android keyboard prototype for measuring how touch calibration affects everyday typing. The prediction and touch engines run on a plain JVM. This repository contains the Android input method, a setup and testing app, and a Linux replay tool.

## Try the first build

Install `dist/Kbd.apk` on Android 11 or later. Open **Kbd** from the launcher. You can test the keyboard inside the app before changing your system keyboard.

1. Select **Start calibration**. Hold the phone naturally and tap each prompted key on the blank screen. Use whichever thumb feels natural for Space.
2. Check row height and the empty gap below the keys. Adjust either slider, then tap **Practise**.
3. Type each phrase by feel, including capitals, spaces and the final punctuation. Press Shift explicitly even at the beginning. The prompt shows progress while hiding your actual input. Use **Next** after each phrase or **Retry** to repeat it.
4. After twelve training phrases and three validation phrases, compare recognition errors. Choose **Use this layout** to save the fit. You can step through earlier versions from the home screen.
5. Use **Try keyboard** for a local scratchpad. Its word learning lasts until you leave the scratchpad. Use the two Android setup buttons on the home screen to enable and select Kbd across apps.

### Typing

- Hold Space and drag left or right to move the cursor. A horizontal swipe also moves it.
- Tap the dot for a period, flick down for a comma, or flick up for an apostrophe.
- Hold Backspace to delete whole words with accelerating haptic feedback. Tap **Redo** in the suggestion row to restore them.
- Tap a suggestion to complete a word. Backspace immediately afterwards restores what you typed. The keyboard inserts a pending space before the next word.
- Hold **?123** for emoji. Double-tap Shift for caps lock.
- Turn on **Show touch boundaries** to see where taps change from one key to another.

### Learning and privacy

Kbd declares no internet permission. The system keyboard stores personal word counts and per-app transitions in app-private preferences. The original layout stays fixed. On saved layouts a quick Backspace and nearby replacement can adjust touch statistics for subsequent input sessions. Incognito pauses personal learning. Password fields identified by Android bypass language context reads. Host apps can mislabel fields. Use test data for initial trials.

The app keeps timed taps from the three validation phrases. **Replay validation → Export for Linux** writes the original fitted map and these trials to an unencrypted file you choose. This excludes normal typing and language history. Treat the file as personal data. This export is for analysis and cannot restore a profile. Uninstalling the app clears its data. Encrypted recovery is still planned.

## Build and test

Use a JDK 17 environment, Android SDK platform 35 and build tools 35.0.0. Set `ANDROID_HOME` if the SDK lives outside `/data/android-sdk`. The build also uses Bash, curl, zip, unzip and GNU coreutils. On Nix, `nix-shell` supplies the command-line tools. Android SDK native executables must be runnable on the host.

```sh
./test.sh
./build.sh
./replay.sh /path/to/kbd-validation-1.kbd
```

Only the APK build needs the Android SDK. The first build downloads three checksum-pinned AndroidX packages from Google Maven into `build/deps`. Further builds reuse the cache. Build and test scratch space stays under `build/`. The APK is aligned and signed locally. Keep both files in `.local/` private and backed up together. Their signing identity is required to install updates without uninstalling. Another checkout creates its own identity by default.

## Scope

This is a portrait-first test build. It uses one English wide-Space preset, a small English and technical vocabulary, a limited spelling table and a variable-order Markov predictor. The three validation phrases compare recognition on the same taps. They cannot establish whether visibly moving key labels changes typing behaviour. Test different layouts in separate live rounds.

The [design](DESIGN.md) describes the broader product. Full layout editing, swipe-to-select deletion, custom language packs, personal corpus imports, long snippets, automatic missing-space reconstruction, encrypted backup and a Linux input method remain future work. Inline Android autofill is implemented and needs device testing with Proton Pass.

See the [code map](CODEMAP.md) and [device test scenarios](design/prototype-checks.md). Original code is under the [MIT licence](LICENSE). AndroidX retains its own [licence and notices](THIRD_PARTY_NOTICES.txt).
