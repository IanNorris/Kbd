# Prototype acceptance scenarios

These are proposed checks for the first build. Inputs, names and app associations in the scenarios are test fixtures. Keep them out of production defaults.

## Blank-screen fit

Measure upwards from the usable bottom edge, excluding system insets. For the reference image the centers of the Q, A, Z and Space rows sit 265, 191, 117 and 39 units above that edge. The following synthetic cases check whether the fit separates raising the keyboard from increasing key height.

| Observed row distances, top to bottom | Key height multiplier | Bottom gap |
| --- | ---: | ---: |
| 265, 191, 117, 39 | 1.0 | 0 |
| 325, 251, 177, 99 | 1.0 | 60 |
| 318, 229.2, 140.4, 46.8 | 1.2 | 0 |
| 378, 289.2, 200.4, 106.8 | 1.2 | 60 |

For each row, repeat a tap one unit below the target, on target and 120 units above it. The median should recover the intended position. A median of pairwise slopes and a median residual intercept recovered all four fits in a design calculation. Check separate cases for contradictory row order, a single usable row, Skip, large insets and a small screen. Always allow manual correction.

## Punctuation and autofill

- Tap a centre completion, flick down from the dot and immediately type another word. Check for one gap after the comma. Repeat with a manual Space and with a suggestion tap. Try `?!`, `3.14`, `1,000`, `12:30`, `don't` and Enter after a comma. Insert punctuation before an existing space and check that it remains a single space.
- Enable **Comma key left of Space** and repeat using that key. Hold it for punctuation alternatives. Check its boundary overlay, verify Space drag still works, then disable it and check that Space regains its full width.

- Test **Try keyboard** and the system keyboard separately. A short vertical flick beginning in the visible dot or its learned region should work even if the thumb reverses slightly before lift. Check that holding the dot still opens the picker. Test "don't" and "one, two" after accepting a word.
- In a normal app, check that the hide arrow and keyboard switcher sit entirely below the bottom row. Compare a zero bottom gap with a raised keyboard. Switch between gesture and three-button navigation, close and reopen the keyboard, rotate, and return to portrait. The navigation area should be reserved once and any user gap should sit above it.
- Try tap, small drift, downward and upward flicks, hold and cancelled touches on period. Expect one full stop, one full stop, one comma, one apostrophe, a picker and no output respectively. Repeat with zero and high bottom gaps. A Space drag through period remains a cursor gesture.
- On the Pixel with Proton Pass selected, use a test login in an app and browser. Verify inline selection, a locked vault, no match and rapid focus changes. Check that key positions stay fixed and no personal word predictions appear in password fields. Inspect diagnostic and learning state for unintended writes. Return to a normal editor and check the three word slots reappear.

## Calibration and replay

- Hold Shift, tap and release a letter, then release Shift. Only the first letter should be capitalised. Repeat with Shift released first and in guided practice.
- Run **Refine Shift and inner keys** on a saved layout. On “What time is it Mr. Wolf?” use the dot picker for **?**. Check the report for missed Shift and both directions of D and F confusion. Compare both maps against the same taps.
- On a clean install, check that Layouts appears first. Enable and select Kbd. Both check marks should refresh on return. Check Back from grip calibration, height adjustment and practice. Save a layout, switch with **Previous** and **Next**, then relaunch. Confirm settings opens with prediction insights and that layout history contains no replay actions.

Check the transition from preview to practice using a non-default gap. The practice keyboard must be the selected Android input method. Hide and reopen it, change keyboard, leave the app to type elsewhere, then return. Confirm only Kbd taps from the exercise advance the prompt. The previous profile should remain active in other apps. After saving, compare the bottom edge of the keys in **Try keyboard** and another app with matching screen orientation and system navigation.

**Wide Space regression test.** Run the same scripted inputs on the reference and wide Space layouts. Use the same model and a known correction for a misspelled word. Tap inside the left, middle and right parts of Space on each layout. Each tap ends exactly one word, applies the same correction and offers next-word predictions. Backspace restores the typed spelling. Repeat after resizing, relaunching and restoring a layout. Also verify a pending separator after suggestion acceptance never produces two spaces.

At 79% of the reference width, a bottom-row tap moves from the old period cell to the proposed Space cell. At 85% it should produce punctuation in the new layout. Test a real N directly above Space along with both left and right thumb strikes. Verify no phantom comma or emoji target remains on the row.

| Trial | Expected result |
| --- | --- |
| Clean install on another phone with a wider layout and one thumb | All keys start at the selected layout's geometry. No Pixel data is loaded. One Space cluster is sufficient if it fits unseen taps. |
| Alternating left and right Space taps | Compare one and two clusters on unseen phrases. Retain two only if recognition improves without excessive false spaces. Never require strict alternation. |
| Prompt “Can Nina meet Tom at noon.” | Hide typed mistakes. Highlight progress. Include genuine N, A and period touches alongside spaces. Test mid-sentence Shift. |
| One Space tap is missing entirely | Record an omission. Subsequent touches keep their correct alignment. No Space coordinate is invented. |
| N near Space, Backspace, then Space | Align the miss and retry to one intended action. Retain both positions with lower weight on the miss. A Backspace tap itself never becomes a Space sample. |
| Distant letter replaced, or “teh” reordered to “the” | Keep the edit for replay. Do not move key centers towards the original wrong letters. |
| Replay the same exercise twice with frozen model versions | Same predictions and scores. No change to calibration, vocabulary or history. |
| A new visual layout becomes available mid-sentence | Finish the session unchanged. Activate the new version on a later launch. Notify briefly for a substantial shift. |
| Step back and forward through two layouts | Restore each version and its original first-use date, retaining words learned since then. |

For each evaluation block report both counts and rates. Divide missed spaces by intended explicit spaces and false spaces by intended non-space taps. Also report the individual N, period, Shift and A confusions in both directions. Separate omissions from substitutions. Compare old and new results on the same held-out prompts. Leave thresholds open until real calibration data exists.

## Suggestions

- Check the middle slot for `im` → `I'm`, `alreasy` → `already` and `whupp3e` → `whipped`. Verify both tap acceptance and Space with immediate undo. Repeat with automatic correction disabled. For `well`, verify that `we'll` is a side suggestion and Space preserves `well`.
- With the mixed pack and personal history disabled, repeat with `keybord`, `keyboarrd`, `helllo` and `lpcsl`. For `acount`, check both `account` and `count`, preserve the typed spelling on Space and undo a right-slot tap.
- Tap 3 for the digit, hold until the tick and release for £, then hold and slide to ¾. Try £ directly on the symbols page. Confirm a hold on the adjacent backtick still offers tilde. Verify that guided calibration hides digit hints and ignores symbol shortcuts.
- Check that `alread` and `whipp` offer dictionary completions. Confirm that `IM`, `passw0rd` and multi-digit identifiers stay unchanged on Space.

- In **Try keyboard**, type `acconut` and check the literal spelling on the left and `account` in the centre. Tap Space and then Backspace. Expect the original spelling to return and stay unchanged on the next Space. Repeat with a fresh field and tap the centre suggestion instead of Space.
- Verify `form`, `from`, `ACCONUT`, `acct_id` and email addresses remain unchanged. Turn off **Auto-correct on Space** and verify suggestions still work. Switch it back on and compare the same words in a different editor.

| Situation | Expected result |
| --- | --- |
| Following “I'm”, the first two words of “on my way” are familiar but the third varies | Offer only the confident prefix in the center. Side slots stay single words. Measure confidence for the whole phrase. |
| “on my way” is offered and a tap lands squarely on A, far from O | Process A immediately. Proposed rule is to suppress phrases for the rest of this word. A near miss within the learned O region should not by itself cancel the phrase. |
| An approved address after “I live at” | Keep one fixed row. Display a shortened middle preview such as “1234a Horsepool Me…” when space runs out. Insert the complete stored line on tap. The ellipsis is display-only. |
| A recurring sign-off after “Cheers,” | Display “↵ Sam” in one slot. Insert an actual newline and name with no leading space. One Backspace restores “Cheers,” with no extra newline. |
| Same short prefix in two apps with different simulated histories | App history may change early rankings. Strong typed context can reverse them. A new app starts with shared predictions. App-specific fragments from a previous session never become recent context automatically. |
| Incognito or sensitive field | No updates to app history, shared vocabulary, touch statistics or saved replays. No personal address offers. |

Track characters saved by accepted suggestions, immediate undo rate, mistaken automatic edits and center-slot changes per word. Evaluate side and center suggestions on a narrow screen with larger text.

## Language pack and import checks

The [local article sample](technical-sources.json) lists 16 distinct technical pages with roughly 3,750 words of paragraph text. Treat it as a feasibility sample. Resolve redirects and skip disambiguation pages. Compare the general model with and without topic boosts on unfamiliar technical and everyday text. Include “CPU cache”, “terminal emulator”, “airport terminal”, “system call” and the distinct forms “tty” and “TTY”. Keep project-specific shorthand in the personal layer.

Use synthetic exports with a sender, another person, an assistant, tool output, duplicate messages and a quoted reply. Only selected, user-authored passages should contribute. Reimporting the same export should not inflate counts. Removing the import should remove its contribution while retaining independent typing history.

## Try keyboard counts

1. Turn on **Auto-correct on Space**, open **Try keyboard** and select Kbd. Check the connected indicator. Both rates start with a dash. If personal vocabulary already protects the test spelling, use Incognito.
2. Type `teh` and Space. Check for the corrected spelling and one automatic change in one commit. Immediately tap Backspace. Check that the original returns and the override rate reaches 100%. Recommit with Space. The dismissed change should stay dismissed, with one correction in two commits.
3. Choose **Review** and **Try again**. Type `dont`, tap the middle correction and press Backspace. Choose **Review**. Expect one tapped correction, one centre tap, one suggestion undo and zero automatic corrections. Start a new test and tap the original on the left instead. Expect one kept spelling. Tapping Space immediately after a suggestion should leave the commit count unchanged.
4. Type any text. Use a comma flick, Shift, Enter, cursor movement, held delete and Redo. These actions should not register overrides. Switch to a different app and back. Verify that its edits did not affect the test. Try another keyboard in the test and check that the status indicates disconnection.
5. Choose **Review** and export counts. Check the file starts with `kbd-typing-stats-1`. It should contain only aggregates, version and switches. Cancel a second export and check that the review remains. Open a new test and check the field and scores are clear.

## Try keyboard replay

1. Open **Try keyboard**. Verify that the field receives focus and shows recording status immediately. Choose **Review** and **Export diagnostic file**. Check for a warning about deleted text and suggestions before the document picker. Cancel and verify the same review is still available.
2. Choose **Try again**. Type a word, wait a second, then flick down on the dot. Tap a prediction, undo it and finish the word differently. Also test overlapping thumbs, Shift and a held delete followed by Redo.
3. Switch to another app, type a distinctive dummy word and return to the diagnostic. Check that the trace excludes the other app's input. Use made-up text throughout. Finish the recording and inspect the timeline. Check that **Next pause** finds the delay before the comma, including when a suggestion refresh occurred mid-pause.
4. Check the suggestion labels at touch down and release, the chosen slot, committed edit and undo. Export to a local folder and compare the desktop timeline with the on-device review. Discard and return to the test. The recording should be gone.
5. Check that retry prompts from an attempt disappear on exit. Reopen Try keyboard. Confirm the editor, counts and timeline start fresh.
6. Try `kmfotmwtion` at the centres of the keys. A strong candidate is `information`. Space must leave the spelling alone. Tapping the suggestion then Backspace should restore the exact original.

## On-device voice typing

1. Use **Try keyboard** on a phone with a local speech service and language installed. Check that the centre suggestion stays centred when the microphone appears and that the right suggestion still accepts taps.
2. Deny microphone permission and check that ordinary typing continues. Grant access, return to the editor and tap the microphone again. Check for the listening state. Dictate in airplane mode and verify that only the final result appears, once. Try a pause and a manual stop.
3. While listening, type a letter, switch apps, move the cursor or hide the keyboard. Repeat with the cancel button during finishing. Check that late transcripts cannot reach either field and microphone use ends.
4. Check that passwords, addresses and guided practice hide the microphone. Open **Voice typing** and check that it shows speech recognition status and microphone access. On Android 13 or later with an available service, check offline language status. If a language is available for download, verify the download requires a tap. Confirm the Android assistant settings never open.

## Controls and emoji

1. Flick right and left from the dot to insert `?` and `!`. Cross the Enter and Space keys and check that neither fires. Compare a short tap with a diagonal drag.
2. Check for a tick on each Backspace and each word deleted during a hold. Toggle **Haptic feedback on every key** and try ordinary letter taps. Repeat with Android haptics off.
3. Hold **?123** for settings. Return, tap **?123**, then the gear. Return again and tap the mode key twice to browse emoji. Tap the same spot a third time to return to letters. Check both symbol pages and repeat with minimum and maximum row heights.
4. In a regular app, tap **Search emoji** in the bottom row. Search for `uk`, `tears joy` and `thumbs up`. Check that search text and search deletion stay out of the editor. Select the same emoji several times. Reopen, check Favourites, then check that Incognito hides the row. Use **ABC** to return to typing from both browse and search, then hold **ABC** to check the settings shortcut.

## Joined completions

1. Complete `www.MyDoma`, tap the dot, choose **.co.uk** and undo. Try `.n` for **.net**. In prose confirm a full stop still adds a space after an ordinary word.
2. Type `one@custom.example` twice in a normal email field, finishing each entry. Type `two@` and accept **@custom.example**. Check the new mailbox survives. Check for a full address when entering `one` in an email field. In a chat try the same prefix and check that the full mailbox stays hidden. Repeat in Incognito and after **Forget saved addresses**.
3. Complete **Get**, Shift, **Widget**, Shift, **Width**. Check case, undo the last completion, reapply it, then tap Space. Expect `GetWidgetWidth` and one gap.

## Symbol holds, music and backup in 0.2.6

- In **Try keyboard**, hold A, D, U, Q, W, N and M in order. Expect `@-_"'<>`. Slide from N into the alternatives for brackets. On the symbols page tap **2/2**, type `<>|~`, then check the emoji button and settings gear.
- Enable **Musical key sounds**. Compare **Soft piano** on and off at 100% and 30% using the same melody. Check Chromatic and Kbd trailer too. Confirm Android volume controls are unchanged. Reopen settings and check the slider and piano switch. At 0%, press keys and accept a long completion. Raise the slider and check the next note resumes in place. Repeat under priority Do Not Disturb with an otherwise audible ringer, then in silent and vibrate modes.
- Enable **Musical key sounds** and select **Classic melodies**. Open **Choose classic melodies**. Clear every tick and check that Save is disabled. Select two tunes, save and reopen. Change the selection and cancel. Reopen to verify the two saved choices.
- With system sounds audible, select only Toccata. Type through the opening, pause for a minute and resume. The next note should continue the phrase. Hide and reopen the keyboard and repeat in another app. Select a second tune and check the transition at the end of the first.
- Type a few fast letters, then tap a longer completion. The word should arrive immediately while the extra notes play. Resume typing and check that pending notes give way. Hide the keyboard to stop playback. Repeat in silent mode and a password field to check muting.
- Run the [backup and restore checks](backup.md#verification) with synthetic data. Test an incorrect password and cancel a restore from the final review before replacing anything.

## Personal dictionary and literal typing in 0.2.9

- Save a made-up mixed-case word. Check the prefix in **Try keyboard**, edit the saved spelling, search for it, then forget it. Verify that the next session sees each change. Check Incognito separately.
- After accepting a suggestion, hold the centre slot and type `im.31`, Space, `im`, Space. Expect one separator before the code, no gap after the dot and a contraction for the second word. Check early exit by tapping **Literal** and by moving the cursor.
- In two fresh normal editors, type `teh`, Space and immediately Backspace. In a third editor check that `teh` stays in the centre and `the` moves left. Space keeps the original. Clear feedback before typing another letter and check that normal correction returns in a new editor.
- In Google Keep try a synthetic note body and title, then an unrelated field with suggestions suppressed. Confirm suggestions appear for Keep prose and that no new vocabulary, feedback or address history is saved. Check a password field separately.

## Adaptive correction in 0.2.11

- On a disposable profile enable **Auto-correct on Space** and **Adapt to typing speed**. Type at least 12 ordinary words of three or more letters in a learning-enabled app. Include some completions with three physical letters. Hide the keyboard and open **Typing speed** to verify the learned gap.
- In **Try keyboard** type `tset` normally, slowly and slowly again. Use Space after the first two, then tap the centre suggestion for the last one. Expect `test tset test` and one entry under **Kept for slower typing**. Pause for several seconds before Space on a normal attempt and expect normal correction. Verify the test did not update the baseline.
- Disable adaptation and repeat. Re-enable it and confirm the estimate survived. Reset typing speed and check for 0 of 12 while saved spellings and calibration remain. Verify a training backup restores the estimate independently of the settings switch.
