# Kbd

Kbd is an offline Android keyboard prototype for measuring how touch calibration affects everyday typing. The prediction and touch engines run on a plain JVM. This repository contains the Android input method, a setup and testing app, and a Linux replay tool.

## Get an APK

The [Android APK workflow](https://github.com/IanNorris/Kbd/actions/workflows/android.yml) tests and signs a downloadable **Kbd.apk** on each push to main. Select a successful run and open Artifacts. [Releases](https://github.com/IanNorris/Kbd/releases) are published separately. See [build and release instructions](design/github-builds.md).

GitHub builds use the built-in vocabulary. The optional larger language pack is local to the development build. The two builds use different signing certificates. Keep using the same signing identity for updates to preserve calibration and history.

## Try Kbd

Install `dist/Kbd.apk` on Android 11 or later. For an update, install over the existing app to keep your saved layouts. Open **Kbd** from the launcher. **Preview without enabling** is a standalone demonstration with temporary word learning.

1. Select **Start calibration**. Hold the phone naturally and tap each prompted key on the blank screen. Use whichever thumb feels natural for Space.
2. Check row height and the empty gap below the keys. Adjust either slider, then tap **Practise**. To keep an existing height and gap, use **Practise at current height** from the home screen. This starts a fresh calibration without overwriting the previous one.
3. Type each phrase by feel, including capitals, spaces and the final punctuation. Press Shift explicitly even at the beginning. The prompt shows progress while hiding your actual input. Use **Next** after each phrase or **Retry** to repeat it.
4. After 20 training phrases and seven validation phrases, compare recognition errors. Choose **Use this layout** to save the fit. You can step through earlier versions from the home screen.
5. Use **Try keyboard** for a scratchpad with the selected Android keyboard. Select Kbd to test its actual placement and gestures.

Practice and validation both use the system keyboard. Enable Kbd in Android and select it in the keyboard picker when prompted. Only the active Kbd exercise can receive calibration taps. Other apps continue to use the saved profile while you try a new height. The gap control adds space above Android's navigation area.

### Free typing test

Open **Free typing test**, check that Kbd is connected and type whatever you like. **Reset** clears the field and starts fresh. **Finish** discards the text and shows the session totals. **Export counts** saves a small `kbd-typing-stats.kbd` file with aggregate counts, rates, version and settings. The test pauses touch and word learning. Saved vocabulary can still influence suggestions unless Incognito is on.

- The correction rate counts automatic Space changes divided by word commits. A commit is a word ended with Space or a suggestion tap, including an exact spelling or a phrase. A final word left in progress or ended only with punctuation is outside this measure.
- The override rate counts automatic changes immediately undone with Backspace divided by all automatic changes. A dash means there is no denominator yet.
- **Kept for slower typing** counts Space commits where pace prevented an otherwise automatic correction. These count towards total words and appear in the export as `paceProtected`.
- Tapped spelling fixes, explicit choices to keep the original, centre taps, suggestion undos and ordinary Backspaces are listed separately. Later edits cannot reliably identify an incorrect change. With no target sentence, the test measures behaviour and cannot determine typing accuracy.

### Prediction insights

**Estimated net keystrokes saved** is counted during eligible everyday typing. A confirmed suggestion counts the characters it inserts minus the characters it replaces and one tap. Automatic spaces count when used. Undoing a suggestion or correction removes its earlier estimate and charges the two actions. Deleting and retyping the most recent hand-typed word charges the discarded taps and the deletion gestures. A held Backspace is one gesture. A negative total means Kbd observed more extra taps than saved taps.

The device-wide savings total does not store typed text or app IDs. It pauses in Incognito and skips password and address fields, literal input, tests, dictation, and fields that prohibit learning. **Clear typing counts** erases the savings and comparison counts without changing the keyboard’s learning.

Open **Prediction insights** and enable **Record prediction counts**. Type normally in your apps, then come back and choose **All apps** or an individual app. Kbd shows the share of sampled words that each model could offer in the centre and anywhere on the strip. The centre card counts words that personalisation gained and lost compared with stock. A few words can swing a small sample.

Both models try the same words from zero to three correct letters, stopping before the last letter. Kbd compares built-in predictions with the personal history saved when the keyboard opened. It samples uninterrupted English letter taps followed by Space, using up to three preceding manually typed words. It skips accepted completions, automatic corrections and words edited mid-entry.

Prediction comparison and recording savings by app start off and pause in Incognito. The comparison runs locally in the background and skips samples when busy. Kbd saves app identifiers and counts for up to 32 recent apps per measure, outside backups. Turning recording off keeps existing results.

### Diagnostic test

Use **Diagnostic test** to demonstrate a problem with Kbd. Read the warning, select **Start recording**, then type in the dedicated field. Check that the recording indicator is visible. Tap **Finish** and **View and replay timeline** to play at the original pace or tap an event to seek. **Next pause** jumps to a gap of at least half a second. Shorter gaps are recorded too.

**Anyone with the exported file can see your typing, including deleted text and personal suggestions. Only share it with people you trust.** Avoid secrets. **Export diagnostic file** writes an unencrypted `kbd-diagnostic.kbd` through the Android document picker. The recording stays in memory until you leave the test. Keep the app open during export. Closing or recreating the activity can lose the recording. The test stops recording at 12,000 events or 1,800 KiB.

The timeline tracks Kbd touch starts and releases, interpreted keys, flicks, cursor actions, changed suggestion rows, choices and successful edits. It includes the active spatial map, settings, and any chosen test prompt. It records relative timing, including gaps between touches. It cannot tell why someone paused or capture a thumb hovering over the screen. It does not record continuous movement, other keyboards, hardware typing or the contents of other apps. Normal typing and the counts-only test have no diagnostic recorder.

When you correct a word in this test, the review can offer it as a possible retry. Use **Keep** to save an individual word on this device. Up to eight saved words can serve as prompts for later diagnostic recordings. Use **Forget** on review or **Clear saved words** on the start page. Kbd does not mine your everyday typing for test prompts.

To review an export on Linux, run `./replay-diagnostic.sh private/replays/kbd-diagnostic.kbd`. Add `--timed` before the file name for original timing. The command prints sensitive text in your terminal.

### Refine an existing layout

Use **Refine Shift and inner keys** to practise at your saved height and gap. Eight phrases add samples to a copy of the current map. Four separate validation phrases compare the previous and refined maps on the same taps. The last is “What time is it Mr. Wolf?” Hold the dot and choose **?** to finish it. Counts in parentheses show how often a key was requested. Check both directions of the D and F confusion before saving. **Keep current layout** discards the proposed changes.

### Typing

- Open **Long-press delay** to follow Android or choose 80–1,000 ms. Try **Quick · 170 ms** and use **−1 ms** or **+1 ms** to fine-tune. Try a few slow taps on **Test key** to see the measured duration and outcome before saving. This sets the first hold for key alternatives, Space, Backspace, settings and the centre shortcut. Backspace keeps its usual acceleration.
- Hold Space and drag left or right to move the cursor. A horizontal swipe also moves it.
- Hold a number until the tick, then release for its corner symbol. **Hold 3 for £**. Slide to a different choice before lifting for fractions or other alternatives. You can also tap **?123** and then **£** at the left of the row with Backspace. Hold the backtick beside it for `~`.
- In **Try keyboard** or another app, start on the dot. Tap for a period. Flick **right for ?**, **left for !**, down for a comma or up for an apostrophe. Release to insert. Hold for the punctuation picker. Guided calibration accepts the dot picker for the question mark and disables flicks.
- Turn on **Comma key left of Space** in Kbd settings for a small dedicated comma between **?123** and Space. The dot flick still works.
- In prose, comma, full stop, question mark, exclamation mark, colon, semicolon and ellipsis add a space. Tap Space yourself and you still get one gap. Backspace removes just the gap, useful for a bare domain such as `example.com`. Digits keep `3.14`, `1,000` and `12:30` together. URL and email fields offer completions without automatic spaces or corrections. Passwords stay literal.
- Backspace gives a haptic tick on tap and once per word during an accelerating hold. Enable **Haptic feedback on every key** for ordinary taps too. Both follow Android’s haptic settings. Tap **Redo** in the suggestion row to restore them.
- Tap a suggestion to complete a word. Backspace immediately afterwards restores what you typed. The keyboard inserts a pending space before the next word.
- The suggestion row searches the whole installed dictionary for words beginning with your letters. Try `probab` or `whipp`. Personal and contextual predictions also influence the order.
- The optional word Markov model uses the preceding one or two words to rank both next words and partial completions. Try typing `on the other ` or `operating `. The predictions also use your own vocabulary and app history when learning is enabled.
- Common messaging abbreviations such as `lol`, `brb`, `idk` and `iirc` keep their spelling on Space. Matching abbreviations can appear after two letters. Repeated usage can raise their rank.
- A strong spelling correction appears in the middle with your original on the left. Examples include `im` → `I'm`, `acconut` → `account`, `alreasy` → `already` and `whupp3e` → `whipped`. Ambiguous contractions keep the original in the middle, so typing `well` offers `we'll` on the left.
- When there is no clear touch prediction, Kbd checks for one missing or extra letter, including doubles. Try `keybord`, `keyboarrd` or `helllo`. With the language pack it can also recover two nearby key misses such as `lpcsl` → `local`. When two spellings look plausible, the second can appear on the right.
- Kbd restores missing apostrophes in suggested repairs. Try `Ijst` and tap **Isn't** in the centre. Space leaves this uncertain spelling alone.
- If ordinary suggestions run out, Kbd can suggest longer words despite several near misses. For ten or more typed letters it also weighs how far the taps landed from the intended keys relative to the word length. Try `docunetn` → `document` or `infprnarion` → `information`. These extra suggestions require a tap.
- Touch position, dictionary frequency, character predictions and likely next words now compete when repairing a typo. A tap near the edge of a key can bring a likely short word into the centre, with the longer completion on the right. New guesses require a tap. The original stays on the left.
- In prose, try `meetnat` with N close to Space, a period close to Space in `meet. at`, or just `meetat`. The centre can offer **meet at**. Try `call atom` with A close to Shift for **Tom**, then compare with `split the atom`.
- These Space and Shift repairs always require a tap. Tap the centre to repair, the left to keep the original, or press Space to continue with what you typed. Immediate Backspace restores the entire original, including a gap after a period.
- Space applies confident corrections. Immediate Backspace restores the exact original. Disable **Auto-correct on Space** in settings to keep tap-to-accept suggestions. Learned spellings stay unchanged on Space.
- All 26 letters have a corner hint. Hold A for `@`, D for `-`, U for `_`, Q for `"`, W for `'`, N for `<` or M for `>`. Release after the tick to insert the hint or slide to an alternative.
- Tap **?123** for symbols. Use **2/2** beside Space for more symbols including `<`, `>`, `|` and `~`. Tap **1/2** to go back. The bottom left key takes you from either page to emoji, then **ABC** for letters. Hold the mode key or tap the gear on the symbols page for settings. Double-tap Shift for caps lock.
- Turn on **Show touch boundaries** to see where taps change from one key to another.

### Adaptive correction

**Adapt to typing speed** starts on. Type normally in an app that allows learning. After 12 eligible words, Kbd uses your usual time between letters to decide whether Space should apply an automatic correction. Unusually slow typing keeps your spelling. The centre suggestion remains available to tap. Faster typing leaves the existing correction rules in place.

Open **Typing speed** to see progress or the usual gap in milliseconds. You can reset this estimate separately from vocabulary and touch calibration. Switching adaptation off pauses updates and stops using the estimate. **Auto-correct on Space** still controls whether Space can change words at all.

- Kbd counts ordinary words and prefixes with at least three manually tapped letters, committed with Space or a suggestion. The wait before Space or a suggestion never counts. Generated letters, two-letter words, identifiers with mixed case and interrupted words provide no timing sample.
- The profile saves a running estimate and a count capped at 12. Incognito, literal typing, passwords, address fields and fields that disallow learning do not train the estimate.
- To check the effect once trained, open **Try keyboard**. Type `tset` and Space at normal speed and then slowly. Expect `test` and `tset`, assuming you haven't saved that spelling or rejected that correction. Both attempts leave the baseline unchanged. See the [timing rules](design/word-prediction.md#typing-pace-in-0211).

### Multiline suggestions

Turn on **Learn line continuations** in settings. In a normal multiline field, type `Cheers,`, press Enter, type `Ava` and press Enter again. Repeat that pair three times in the same app. The next time you type `Cheers,`, the centre can show **↵ Ava**. Tap once to replace the automatic gap with a newline and the name. Immediate Backspace undoes both. If you press Enter yourself, you can still complete a matching prefix.

Kbd learns two adjacent short lines at a time. Each can contain up to four words. The case must match and the same continuation must account for at least 90% of eligible examples. An accepted line does not reinforce itself. Use an app that permits personal learning. Practice, test areas, address fields, passwords and Incognito keep this feature off.

This feature starts off. When enabled, Kbd stores short follow-up lines locally from the first observation. Training backups can contain them. Turning it off pauses use and learning. **Clear learned lines** removes the device's stored continuations. Existing backup files remain unchanged.

### Import training text

Choose **Import training text** and select a local UTF-8 `.txt` file containing your own messages, one per line. Leave a blank line between unrelated conversations. For example,

```text
On my way
See you in ten

Build is green
Ready for review
```

Kbd can learn that “way” leads into “See”. The blank line prevents it learning that “ten” leads into “Build”. Remove timestamps, sender names, quoted messages and secrets yourself. The importer skips lines that resemble credentials, links, addresses or long numbers, but it can miss sensitive text.

Check the counts, then choose **Apply training**. Kbd retains word and sequence counts in one shared, replaceable import. Suggestions and training backups can reveal these words. **Remove imported training** keeps the vocabulary learned through typing. To combine multiple sources, put them in one file with a blank line between sources.

Files can contain up to 16 MiB, 250,000 usable words and 16,384 UTF-16 units per line. The model retains up to 3,072 words and 3,072 openings or transitions. Older entries can be evicted, so put recent material last.

### Personal typos

Open **Personal typos** and enable **Learn personal typos**. When you fix the last word manually and press Space, Kbd can save the two spellings and a count. After three consistent examples it can offer the replacement in the centre. One conflicting replacement suspends that rule. A personal rule alone never triggers automatic replacement on Space.

Kbd looks for a neighbouring key, swapped letters or a single added or missing letter in ordinary English spellings. For example, type `ambeint`, delete `eint`, type `ient` and press Space. Changes of mind can look like corrections. Use **Forget** to remove a pair, or **Clear all pairs** to start again. Switching learning off keeps the pairs and disables their suggestions.

**Export typo pairs** saves a tab-separated plain-text file with the two spellings and frequency for each pair. Review all rows first. Only share it with people you trust. The export excludes app names, timestamps and surrounding messages.

### Personal dictionary and literal typing

In **Personal dictionary**, choose **Add a word** to save a spelling like `iOS`, `D’Arcy` or `GetWithIt`. Enter one word of up to 32 characters using letters and internal apostrophes. Saved completions keep their casing. Space leaves an exact spelling alone. Search across saved and learned words. Tap a saved word to edit or forget it, or a learned word to forget it. Forgetting removes its personal history across apps, including phrases and correction feedback for that word. The stock dictionary can still suggest common words.

Hold the centre suggestion, even when blank, to enter **Literal** mode. Kbd leaves the current or next word alone, including punctuation. Space or Enter ends the mode. Tap **Literal** to exit early. For example, try typing `im.31`, then Space and `im` followed by Space. The code stays intact, and ordinary corrections resume for the second word. Kbd skips training on the literal word. A diagnostic recording still shows everything you type.

Reject the same spelling change twice and Kbd keeps your spelling in the centre, with the proposed repair available on the side. An immediate undo of a spelling change or a tap to keep your spelling counts. Ordinary deletions and undoing a completion do not count. **Clear correction feedback** resets these preferences independently of your vocabulary.

**Try keyboard** can show your saved words without learning from that field. Incognito turns off personal suggestions and learning. For Google Keep prose fields that request no suggestions, Kbd offers completions with learning disabled. This exception applies only to ordinary text fields with prose flags.

### Emoji

Tap **Search emoji** at the bottom and use the small keyboard to search offline by English name or keyword. Try `uk`, `tears joy` or `thumbs up`. Only the chosen emoji reaches the app. **Browse** returns to the grid. Tap **ABC** in the bottom left from either view to return to letters. It occupies the same spot as **?123** and the smiley, so three taps in that corner cycle back to letters. The Favourites row shows up to 12 of your most used emoji, ranked again when you reopen the panel. Kbd hides this history and skips counting in Incognito, tests, previews and fields that disable personal learning.

### Addresses and joined names

- In a URL field or after `www.`, type `MyDoma` and choose **Domain**. The prefix stays in place. Tap the dot for endings such as **.com**, **.co.uk** and **.org**. Type `n` to narrow the list to endings such as **.net**. For a new bare domain in prose, Backspace removes the automatic sentence space after the dot.
- Use Shift to start the next part of an identifier. Try choosing **Get**, pressing Shift, completing `Widg` to **Widget**, then pressing Shift and completing `Widt` to **Width**. This leaves `GetWidgetWidth` together. Press Space to finish. Immediate Backspace undoes the last choice.
- **Remember domains and email addresses** is on by default. Kbd keeps up to 192 entries as plain text in app-private preferences, starting with the first use. It offers matches after two uses. Typing `@` can suggest a familiar domain while preserving the mailbox you just typed. Full mailbox suggestions are reserved for email fields and explicit `mailto:` links. Kbd leaves URL paths and queries out of this history.
- Try learning in a normal app. Incognito, fields that prohibit learning, Kbd practice and tests including **Try keyboard** leave address history out. Disable the setting to pause use of the history. **Forget saved addresses** clears it after confirmation.

### Musical key sounds

Turn on **Musical key sounds** and choose one of three styles.

- **Classic melodies** starts with Bach’s Toccata and Fugue in D minor. Tap **Choose classic melodies** and tick one tune to loop it, or several to cycle through them in list order. Tap **Save** to apply your choices. Other choices include *In the Hall of the Mountain King*, *Für Elise*, *Turkish March*, *The Entertainer*, *Twinkle, Twinkle, Little Star*, *Ode to Joy* and *Frère Jacques*.
- **Kbd trailer** loops the 44-note lead from Open Source Input.
- **Chromatic** assigns pitches by position. The Z, A, Q and number rows start on C2, C3, C4 and C5. Try `Q E T Y I` for the first five notes of C major.

Both melody styles follow your typing rhythm. Key audio can wait 12–76 ms while the text appears immediately. Choosing a suggestion plays a note for each additional character, with at least one and at most 12 notes per choice. The next physical tap takes over.

You can pause for hours, switch apps or hide the keyboard and pick up on the next note. Hiding the keyboard stops any pending sounds. Android ending the keyboard process resets the position. Your tune choices stay saved.

**Tone volume** adjusts only Kbd from 0% to 100% of Android’s system sound level. The default 100% retains full gain. The slider gives finer control at the quiet end. Zero, Do Not Disturb, silent mode, vibrate mode, muted system sounds, password fields and guided calibration all keep the keyboard quiet.

**Soft piano** applies a felt-piano sound to all three styles. It starts selected, including on upgrades. Turn it off for the original sounds. Musical key sounds themselves still default to off. A local build writes listening previews for Bach with each sound (`dist/Kbd-piano.wav` and `dist/Kbd-Toccata.wav`), the full list (`dist/Kbd-classics.wav`) and the trailer (`dist/Kbd-melody.wav`). The APK contains synthesised samples.

### Backup and restore

In **Backup and restore**, choose settings, training or both. Training includes layout history, touch refinements, saved and learned words, typing speed, correction feedback, personal typo pairs, imported word and sequence counts, phrases, app-specific predictions, address history and emoji favourites. **Export backup** uses Android’s file picker. Password protection starts enabled. Save the password somewhere safe. Kbd cannot recover it. Anyone with an unencrypted file can read it.

Choose **Open backup** and enter the password if prompted. Review the sections and saved layout count, then select **Replace** to overwrite just those sections. Export a copy first if you want to keep your current data. Replacing training removes the validation replays for the old layouts. Export any replays you want separately. Backups exclude prediction and keystroke counts, replays, diagnostic recordings and typing tests. See the [format and restore checks](design/backup.md).

### On-device voice typing

In an ordinary text field, tap the microphone at the right of the suggestion row. On first use, grant microphone permission and tap the mic again to start. Speak, then pause or tap the stop square. Kbd inserts the final result once. Tap the cross while finishing to discard it. Typing, moving the cursor or switching fields cancels the session.

Kbd uses [Android's on-device speech recogniser](https://developer.android.com/reference/android/speech/SpeechRecognizer#createOnDeviceSpeechRecognizer(android.content.Context)) on Android 12 and later. It uses the device language. If Android reports no on-device service, tapping the mic explains what is missing. In Kbd settings, **Voice typing** shows the provider and permission status. **Voice input settings** opens Android’s controls. The service may also need an offline language download. Kbd has no online fallback and stores no audio. It excludes passwords, URL and email fields, selections, guided practice, measured tests and the standalone preview. Use **Try keyboard** to try dictation. Inline autofill can temporarily take the place of the suggestion row.

### Learning and privacy

Kbd declares no internet permission. The system keyboard stores personal word counts and per-app transitions in app-private preferences. The original layout stays fixed. On saved layouts a quick Backspace and nearby replacement can adjust touch statistics for subsequent input sessions. **Incognito · pause local training** stops personal learning. Network access stays off in either mode. Password fields identified by Android bypass language context reads. Host apps can mislabel fields. Use test data for initial trials.

Under the selected layout in settings, **Export replay** saves a file and **Share replay** opens Android’s share sheet. Both use the same unencrypted .kbd format. The file contains the fitted touch statistics and the timed validation taps. Focused rounds also include the previous touch map for comparison. Normal typing text and language history are excluded. Treat the file as personal data. This export is for analysis and cannot restore a profile. Uninstalling the app clears its data. Use [Backup and restore](#backup-and-restore) to save an encrypted copy of your settings and training.

You can also export or share a trial from the results screen before deciding whether to keep the layout. If your phone can write to the desktop checkout, save the file under `private/replays/` for local analysis. Git ignores this directory.

## Build and test

Use a JDK 17 environment, Android SDK platform 35 and build tools 35.0.0. Set `ANDROID_HOME` if the SDK lives outside `/data/android-sdk`. The build also uses Bash, Python 3, curl, zip, unzip and GNU coreutils. On Nix, `nix-shell` supplies the command-line tools. Android SDK native executables must be runnable on the host.

```sh
./test.sh
./build.sh
./replay.sh /path/to/kbd-validation-1.kbd
```

The APK build needs the Android SDK. When platform 35 is available, the test script also checks the Google Keep field flags using its constants. The first build downloads three checksum-pinned AndroidX packages from Google Maven into `build/deps`. Further builds reuse the cache. Build and test scratch space stays under `build/`. The APK is aligned and signed locally. Keep both files in `.local/` private and backed up together. Their signing identity is required to install updates without uninstalling. Another checkout creates its own identity by default.

## Offline character prediction

The [character model experiment](design/characters.md) trains small English, technical and pooled models from local ZIM archives. Run `./replay-characters.sh MODEL.kch FILE.kbd` on Linux to compare spatial recognition with letter sequencing on the same taps. For Android, run `./train-characters.sh /path/to/zim private/characters` once in the training shell. Every APK includes the offline emoji catalogue. The build packages only `mixed.kch`, `mixed.kwd` and the optional `mixed.kwm` from that directory. Older two-file packs still work. See the [word prediction evaluation](design/word-prediction.md) for measured results and limitations. Set `KBD_LANGUAGE_DIR` to select another complete model directory. Without the default pack, a build uses the built-in vocabulary and spelling rules. The live editor adds dictionary checks and undo to the character decoder. Guided calibration keeps measuring raw taps.

## Scope

This is a portrait-first test build. It uses one English wide-Space preset, a variable-order word predictor, a spelling table and optional local letter probabilities and word frequencies. The validation phrases compare recognition on the same taps. They cannot establish whether visibly moving key labels changes typing behaviour. Test different layouts in separate live rounds.

The [design](DESIGN.md) describes the broader product. Full layout editing, swipe-to-select deletion, custom language packs, long snippets, automatic missing-space reconstruction, scheduled encrypted backups and a Linux input method remain future work. Inline Android autofill is implemented and needs device testing with Proton Pass.

See the [code map](CODEMAP.md) and [device test scenarios](design/prototype-checks.md). Original code is under the [MIT licence](LICENSE). AndroidX and the Unicode data retain their own [licences and notices](THIRD_PARTY_NOTICES.txt).
