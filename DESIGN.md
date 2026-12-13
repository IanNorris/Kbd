# Adaptive Android keyboard

The keyboard should calibrate for anyone on their own device. The first prototype should measure how well it learns both where people tap and how they express themselves. Start from the selected layout's actual key geometry and generic language data. A fresh installation must work without any individual's training files, app habits, vocabulary or touch offsets.

The first test participant uses a Pixel 8 Pro, watches the middle suggestion and often skips the spacebar. They alternate thumbs on Space, always use the left thumb for the single left Shift, and rarely cross thumbs. Use those observations to design tests. The production model must learn each person's patterns independently.

## Roadmap

1. **Use context to rank corrections.** The first [word Markov model and fallback search](design/word-prediction.md) shipped in 0.1.8. Next, compare conversational training sources on unseen conversations. Track centre-slot accuracy by the third character, wrong changes to valid words and latency on a phone.
2. **Recover Space and Shift.** The [0.2.5 trial](design/word-prediction.md#missed-space-and-shift-in-025) requires a centre tap and supports one-step undo. Test with real thumbs using the diagnostic area. Check missed repairs, unwanted suggestions and undos before considering automatic changes.
3. **Protect accumulated learning.** The [manual backup and restore](design/backup.md) in 0.2.6 covers settings, layout history, learned maps and language with optional password protection. Test a transfer between physical devices before large personal imports. Scheduled backups remain future work.
4. **Make learning easier to control.** The [0.2.9 controls](README.md#personal-dictionary-and-literal-typing) cover saved and learned words, one-word literal typing and feedback from rejected corrections. The [0.2.11 pace trial](design/word-prediction.md#typing-pace-in-0211) protects unusually slow spellings on Space. Compare free typing counts with adaptation on and off. The [0.2.12 trial](README.md#multiline-suggestions) adds opt-in, app-specific next lines. Compare shared and app-specific ranking on fresh holdouts before enabling imports.
5. **Finish the v1 interaction checklist.** Prioritise swipe selection from Backspace, adjustable key widths and spacing, haptic options beyond the existing settings, and Proton Pass device checks. Compare warped labels with the fixed grid in separate typing rounds.

## Agreed typing behavior

- Keep the best suggestion in the center. Keep a precise match there when the evidence supports the typed word. Test ambiguous valid words such as `atom` versus an intended `Tom` with a Shift tap that landed on A. Decide whether strong evidence can displace a valid match.
- Tapping a suggestion commits it and immediately offers next-word predictions. Hold a space in reserve. Insert it before a following word, omit it before punctuation, and avoid doubling an explicit space.
- Keep three stable slots on one line. Only the center can offer multiple words. The preview may be shortened, while tapping it inserts the entire offer. See [prediction and replay examples](design/prototype-checks.md).
- The first Backspace after a tapped completion or automatic correction restores exactly what the user typed. For example, accepting `tomorrow` from `tom` and tapping Backspace restores `tom` and cancels the pending space.
- A short Backspace tap otherwise deletes one character. A hold deletes a whole word, gives one haptic pulse, waits, deletes the next word with another pulse, then accelerates. Redo restores the entire deletion gesture in one action. Tune the delays on the phone.
- Consider the last three or four words together. How much already committed text may change automatically is still open.
- Adapt correction confidence using touch location, word and prefix familiarity, context and pace relative to the user's baseline. Fast typing can still contain unusual words. Undoing a correction should discourage repeating it.
- Retain spatial decoding in URL and email fields and require a tap to complete an address. Preserve earlier segments and separators. Offer familiar domains after @ and suffixes after a dot. In identifiers, Shift starts another capitalised segment without inserting a space. Manual Space ends the identifier.

## Feature priorities

These reflect the agreed first checklist with the later Backspace preference taking precedence. Later means deferred. Optional items can be omitted from v1.

| Area | Mandatory for v1 | Later | Optional |
| --- | --- | --- | --- |
| Editing | Tap and hold behavior and Redo above, swipe left from Backspace to select for deletion, horizontal spacebar cursor movement, double-tap Shift for caps lock | Shift with cursor movement for selection, swipe from Shift to capitalize, glide typing | Vertical cursor movement, double-space period, general undo/redo gestures |
| Layout | Adjustable height, vertical position, spacing, padding and individual key sizes, adjustable spacebar width and position, adjustable Shift and Backspace widths, number row, punctuation beside Space, customizable long-press symbols, vibration strength and duration, configuration import/export | Fully custom layouts, separate orientation layouts, one-handed and split layouts | Colors, fonts, key shapes and borders |
| Tools | Android inline autofill with Proton Pass, searchable emoji and favourites, on-device dictation, personal dictionary, incognito mode with learning off, offline operation without internet permission | Clipboard history and pins, simultaneous languages, per-app settings, inspect and roll back learned behavior | Text expansion shortcuts, editing toolbar |

## Starting layout for the first test participant

Use the [wide Space preset](design/wide-space.json) for the initial trial. Keep the screenshot layout as a comparison. The production keyboard should offer configurable rows independent of prediction settings.

| Bottom row from left | Width in letter keys | Proposed hold action |
| --- | ---: | --- |
| Symbols, then emoji | 1 | Settings |
| Space | 7 | Retain cursor gestures |
| Period | 1 | Punctuation choices including comma and apostrophe |
| Enter | 1 | Editor-specific action on tap |

Space spans 10–80% of the row, roughly 1.76 times the estimated old cell width. Keep dedicated punctuation and Enter keys on the right. Omit the shortcut toolbar. Fit row height and the blank gap below the keyboard independently. Keep a single suggestion strip above the number row.

**Punctuation trial.** Tap period for a full stop, flick down for a comma, flick up for a straight apostrophe, right for a question mark and left for an exclamation mark. Keep mappings configurable. Decide on release and emit one action. Allow small tap drift, require a clear direction and keep a gesture attached to the key where it began. A swipe may end in the bottom gap or the row above without activating another key. Ignore new touches starting in the gap. A hold offers the same punctuation when there is little room for a downward swipe. Never turn a Space cursor gesture into punctuation. Preserve contractions such as `don't` without inserting spaces.

### Autofill in the suggestion strip

On Android 11 and above, use [Android's inline suggestion callbacks](https://developer.android.com/reference/android/inputmethodservice/InputMethodService#onCreateInlineSuggestionsRequest(android.os.Bundle)) with `supportsInlineSuggestions`, `onCreateInlineSuggestionsRequest` and `onInlineSuggestionsResponse`. Show the provider's inline views in place of predictions when available. Allow horizontal scrolling. Preserve strip height and the resting position of every key. Drop stale responses when focus changes. Restore normal predictions only in eligible fields.

Use the user's chosen Android autofill service. [Proton Pass](https://proton.me/support/use-pass-android) is the first device test. Keep credentials and autofill interactions out of training, diagnostics and backups. Never fill an empty password strip with personal suggestions. Keep ordinary Android autofill available when inline suggestions are unavailable.

On this layout the former period position falls inside Space, very close to its right edge. N remains directly above Space. Check the high N miss separately from the sideways period miss. Calibrate on the layout actually used. A wider bar can change thumb posture, so compare the two layouts in live trials.

**Resizing must preserve autocorrect.** Route keys by their action regardless of row index, width or screen position. Every explicit Space should deliver one word boundary to the prediction engine. Keep dictionaries, app preferences, language learning and correction policy independent of layout versions. Recheck geometry-specific touch distributions after moving keys.

### Original portrait reference

[Measured portrait geometry](design/portrait-reference.json) records approximate key centers from the supplied Pixel 8 Pro screenshot. Coordinates are in the 575 × 1280 reference image. Scale horizontal positions by the available keyboard width divided by 575. The toolbar and original bottom row belong to the comparison layout only. Retain three suggestion slots, the number row, half-key stagger on A–L and single left Shift in the trial.

The visible spacebar center is about half a letter key to the right of screen center. N is above its right end and M is above period. A is above and slightly right of Shift. The screenshot shows visible positions only. The proposed grid boundaries are a baseline for testing.

Test the following on both layouts.

- Compare the landing positions of explicit spaces with genuine N and period taps. Check for separate clusters by preceding letter and thumb. If high Space taps cluster under N, try a local change near that corner while measuring any loss of genuine N taps.
- Measure both tap position and timing for Shift. Compare mid-sentence names with genuine A words, including the pair “call Tom” and “split the atom”. Retain pointer down and up events for overlapping presses during the exercise.
- Separate a physical Space tap, an accepted suggestion with a pending separator, and an omitted Space in the training data. Only the first provides a Space coordinate. Preserve edge and gap touches in the calibration screen even when the starting grid has no assigned key there.

## Calibration and replay

### Before showing any keys

1. Ask the user to hold the phone comfortably. On a blank surface, display a single key name at a fixed position above the typing area. Give a brief haptic acknowledgement without showing a target, key outline or previous touch. Offer Skip and Retry.
2. Proposed first pass for this layout: ask for T, P, A, Shift, Enter and Space three times each, mixed across rounds. Separately prompt Space for each thumb the participant uses. Use equivalent landmarks for other layouts and grips. Repeat only inconsistent landmarks. Keep these taps separate from ordinary typing statistics.
3. Fit two parameters, the gap above the bottom system inset and the vertical scale of the key rows. Use median heights per landmark, then per row so repeated Space taps do not dominate. Fit a line to vertical distance above the usable bottom against the reference row centers measured from the bottom of the key grid. Its intercept gives the gap and slope gives row scale. Use a robust fit and constrain the result to keep the suggestion strip and all keys visible. Keep horizontal geometry fixed initially.
4. Reveal the first keyboard preview with separate **Key height** and **Bottom gap** controls. If taps disagree about row order or are too sparse, offer a quick retry or a neutral adjustable preview. Let the user skip to manual adjustment at any time.
5. Validate with a short burst of fast typing. If the taps on every row sit high by the same amount, trial a larger gap. If the discrepancy grows up the keyboard, trial taller rows. Compare between blocks and settle the geometry before fitting individual keys. Keep the gap empty, including when the shortcut toolbar is absent.

### Guided typing

Once the user has chosen height and gap, conduct training and held-out validation through the installed Kbd input method. Use the same suggestion strip height and navigation clearance as in ordinary apps. Keep the standalone keyboard for an optional preview only. Allow a new round using the current height and gap. Keep the existing profile available until the user chooses to save a new one. During training only the current setup field may receive the physical taps. Switching to another app must restore normal operation.

Allow 10–15 minutes of guided practice, split into short blocks. Highlight progress through the reference phrase and hide the raw typed text and mistakes. Use the most likely aligned prefix for progress. When alignment is uncertain, wait or offer a retry at the end of the phrase. Never force a tap to match a character just to advance the highlight.

1. **Baseline.** Record ordinary typing before personalization. Give the user a phrase to read and then type quickly. Include unassisted trials with explicit spaces and Shift so that suggestion taps and automatic capitalization cannot hide those movements.
2. **Targeted practice.** Select extra practice using observed confusions. For the Pixel trial repeat short phrases with different preceding and following letters around Space, N, period, Shift and A. Mix in genuine N, period and A taps. Include names mid-sentence. Let both thumbs strike Space naturally.
3. **Natural use.** Enable suggestions and allow the user's usual rhythm. Record which text was supplied by the keyboard. Only physical touches provide location samples.
4. **Evaluation.** Reserve unseen prompts for evaluation. Replay identical tap sequences through the stock and personalized maps with language scoring held fixed. Repeat with language scoring enabled and keep evaluation separate from learning. Test actual center-tap flow live as replay cannot measure a user's response to a changed suggestion.

Match the touch sequence to the intended phrase allowing extra taps, missed taps, substitutions, and edits. Treat Shift as an action in its own right. Skip ambiguous alignments. One missing space must not relabel every subsequent touch. A missing tap provides no coordinates.

Start each key near its drawn location and gradually learn its typical landing point and spread. Allow more than one landing region for Space if the data supports it. Keep some influence from the original layout for rarely used keys. Store geometry relative to the layout and check for changes after resizing.

During calibration and normal use, learn from clear manual fixes, including later cursor edits. Compare the original strike with the intended replacement using the active layout. A quick Backspace and a neighboring replacement provide two samples of the intended key. Give the original miss less weight than the successful retry. A distant replacement is more likely to be a spelling or wording change. Skip the spatial update for the original tap in that case. Keep adjacent transpositions, whole-word edits and undoing a suggestion separate. Never train on the keyboard's own unconfirmed guesses as if they were intended touches.

Measure missed spaces and Shift taps alongside the opposite errors, such as a real N becoming Space or A becoming Shift. Also track wrong changes to valid words, undo frequency, center suggestion accuracy, typing speed, and time from tap to updated suggestions.

Use guided exercises for saved diagnostic replays. Keep the prompt, touch positions and times, layout version, automatic actions, edits and model versions together. Replays must be read-only and removable. Compare recognition using identical recorded taps. To measure whether seeing warped keys helps, run separate live trials with matched prompts and the same recognition model.

## Layout history

- Freeze visible geometry while typing. Stage any adjustments and apply them between keyboard launches. Show a brief, nonblocking notice for more than subtle changes, with a shortcut to history. Determine the notice threshold from live trials.
- Keep dated versions and allow stepping backward and forward. Record the date each version was **first used**, preserving it on return. Maintain forward history when reviewing an older map. Include the history when exporting training data.
- Proposed behavior: restore geometry and its matching touch calibration together. Keep personal language learning independent. A restored choice should stay put until the user resumes automatic updates. When device dimensions change, preview the fit and offer recalibration before applying old touch offsets.

## Prediction

Use a lightweight variable-order Markov model. Keep the following sources separate so each can be disabled, replaced or reset.

| Source | Role |
| --- | --- |
| General language | Common words, spelling, capitalization and likely next words. Fall back to shorter contexts when a longer sequence is rare. |
| Industry vocabulary | Optional boosts for software, operating systems and hardware. Preserve preferred spelling and casing such as CPU, syscall, terminal and TTY. |
| Personal usage | Learn recurring vocabulary, transitions and longer repeated sequences. Give a phrase more influence as the user repeats it in the same context. |
| App context | When the host app is known, use the user's own history there to bias the first predictions. With little evidence, fall back to the shared model. |
| Recent conversation | Use short-lived evidence from the current editing session to adapt to a topic. Clear it on changing contexts. |

For the first participant, WhatsApp may lean towards family, Signal towards technical discussions, and ChatGPT towards project work. Treat these as examples. Learn associations per user and let current words outweigh the app preference. App identity alone cannot identify a recipient or thread. Start with text typed in the active editor. Avoid carrying recent names or fragments across sessions. Keep this separate from manual per-app settings, which can come later.

Use up to three words for ordinary continuations only when the entire sequence is highly likely. Shorten to the longest confident prefix. A long recurring personal unit, such as a first address line, can exceed three words. Preserve punctuation, capitalization and line breaks in the insertion. Show a compact return symbol for a newline and an ellipsis for overflow. Never wrap or shrink the other slots. An immediate Backspace undoes the full insertion as one action.

Proposed interpretation of divergence: compare a fresh tap with the expected next letter using the personalized map. When it is an implausible match, discard the phrase immediately and show single words until the next word boundary. Always process the new tap. Do not autocorrect it back to the abandoned phrase.

### Training material

- Build optional topic packs offline from relevant articles with surrounding sentences. Start with local Wikipedia material if available. Keep source and revision information with the build inputs. Extract contextual sequences as well as terms. Evaluate on separate prompts and check that everyday English such as “airport terminal” survives.
- Later, offer local imports from ChatGPT and Claude sessions and WhatsApp and Signal exports. Identify the user's role or sender before learning. Skip ambiguous speakers, generated replies, tool output, quoted replies, pasted logs and secrets where identifiable. Preview the selected authors and sample text before import. Keep each import removable and separate from distributed packs. Preserve meaningful line breaks.

Rank possible interpretations of recent touches using both spatial and language evidence. Separately decide whether a candidate is safe to apply automatically. A likely suggestion can still require a tap. Touch evidence should distinguish a real A from a missed Shift in these examples.

| Typed | Possible intent | Counterexample or constraint |
| --- | --- | --- |
| `meetnat` | `meet at` | Preserve the N in `meant` |
| `meet.at` | `meet at` | Preserve the domain in a URL field |
| `meetat` | `meet at` | No Space touch to learn from |
| `call atom` | `call Tom` | Preserve `split the atom` |
| `can` | `can` | A longer completion alone should not displace a precise match |

Literal mode protects one whitespace-delimited token from corrections, generated punctuation gaps and training. The user can explicitly save a reusable spelling in the personal dictionary. Incognito applies across words and fields.

## Learning and recovery

- Work offline without internet permission. Never learn from password or sensitive fields, or in incognito mode.
- Keep word and transition counts and statistical touch distributions locally. Limit raw touch and text retention to what is needed for recent corrections. Treat retained personal phrases as private text.
- Support separate resets of touch learning, vocabulary and correction preferences.
- **[Manual transfer](design/backup.md).** Let users choose settings, training data or both. Offer password-based encryption and warn that an unprotected file can reveal personal words and phrases. Preview the contents by category before applying an import. Validate the format, version and any password before replacing anything. Leave unselected categories untouched. Exclude diagnostics and raw typing sessions.
- Offer regular encrypted backups to a file the user can copy or upload independently. Include personalization, learned phrases, dictionaries, layout and preferences. Proposed restore test: restore onto a fresh install and verify the same predictions and touch behavior. Check a failed restore leaves current learning intact.

## Decisions for the next prototype

- Tune flick sensitivity and test the emoji shortcut. Define a keyboard launch for layout changes and choose the notification threshold.
- Confirm the divergence rule, exact-match precedence and whether sensitive long phrases need explicit approval before being suggested.
- Choose the initial language variant and measure how quickly the predictor should adapt to repeated corrections.
- Set boundaries for automatic changes to committed words and define backup scheduling and recovery.
