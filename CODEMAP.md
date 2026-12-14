# Code map

The engine under `engine/src` has no Android imports. The input method and setup app share the same key grid, touch model and text editor. Keep platform-specific actions at the Android boundary.

## Setup and calibration

| File | Responsibility |
| --- | --- |
| [Setup](app/src/kbd/app/Setup.java) | First launch, page navigation, Android keyboard picker and document picker |
| [SettingsHome](app/src/kbd/app/SettingsHome.java) | Dashboard, settings navigation, Incognito and prediction recording |
| [LayoutPage](app/src/kbd/app/LayoutPage.java) | Android setup and exercise checks, layout controls, practice entry points and dated layout history |
| [TypingSettings](app/src/kbd/app/TypingSettings.java) | Correction, pace, line learning, address options and shortcuts |
| [MusicalKeysPage](app/src/kbd/app/MusicalKeysPage.java) | Tone volume, sound styles and playlist choices |
| [PaceDialog](app/src/kbd/app/PaceDialog.java) | Shows warm-up progress or the usual gap between letters. Resets the timing estimate in the current profile. |
| [DictionaryPage](app/src/kbd/app/DictionaryPage.java) | Search, save, edit and forget vocabulary, or clear spelling feedback. [Profile](app/src/kbd/app/Profile.java) guards updates against concurrent IME saves and restores. |
| [TextImportPage](app/src/kbd/app/TextImportPage.java) | Local file selection, count preview and independent replacement or removal of [text training](engine/src/kbd/words/TextTraining.java). |
| [TypoPage](app/src/kbd/app/TypoPage.java) | Opt-in control, review, removal and plain-text export of a [spelling pair snapshot](engine/src/kbd/words/TypoReport.java). |
| [Ui](app/src/kbd/app/Ui.java) | Shared controls, density conversions and keyboard sizing |
| [Anchors](app/src/kbd/app/Anchors.java) | Blank-screen prompts and bottom-relative tap measurements |
| [BoardPage](app/src/kbd/app/BoardPage.java) | Shared scrollable panel above a bottom-aligned keyboard |
| [Geometry](app/src/kbd/app/Geometry.java) | Preview and manual height and gap adjustment |
| [Guided](app/src/kbd/app/Guided.java) | Focused Android exercise field, prompt progress and validation |
| [TypingCounts](app/src/kbd/app/TypingCounts.java) | Try keyboard rates, definitions and counts-only export |
| [DiagnosticRecording](app/src/kbd/app/DiagnosticRecording.java) | Records timing between touches, visible suggestions and applied edits for a dedicated test |
| [DiagnosticPlayer](app/src/kbd/app/DiagnosticPlayer.java) | Seek and replay recorded events and the suggestion strip on Android |
| [DiagnosticTrace](engine/src/kbd/diagnostics/DiagnosticTrace.java) and [DiagnosticReplay](engine/cli/kbd/cli/DiagnosticReplay.java) | Bounded file format and [desktop timeline player](replay-diagnostic.sh) |
| [RetypeExamples](engine/src/kbd/diagnostics/RetypeExamples.java) | Finds possible single-word retries for review after manual edits or undo |
| [TypingSession](app/src/kbd/app/TypingSession.java) | Matches the active test field to Kbd and forwards successful edits to the counters |
| [PracticeSession](app/src/kbd/app/PracticeSession.java) | Matches the current exercise field to the input service and forwards only active practice taps |
| [LiveTyping](app/src/kbd/app/LiveTyping.java) | Hosts the Try keyboard editor, review, replay, temporary retry prompts and diagnostic export confirmation |
| [ValidationSummary](app/src/kbd/app/ValidationSummary.java) | Compares the two maps on the same taps, with directional errors for Shift, D, F and Space |
| [Results](app/src/kbd/app/Results.java) | Comparison and decision to save a layout |
| [Profile](app/src/kbd/app/Profile.java) | Dated geometry revisions, frozen validation maps and separate touch refinements |
| [ReplayExport](app/src/kbd/app/ReplayExport.java) | Writes the selected replay or test summary using Android’s document provider |
| [Sandbox](app/src/kbd/app/Sandbox.java) | Optional in-app preview using an in-memory predictor |

## Input method and portable modules

- [KeyboardService](app/src/kbd/ime/KeyboardService.java) coordinates Android input sessions, the active map, deferred repairs, word history and autofill. [SuggestionRow](app/src/kbd/ime/SuggestionRow.java) displays three single-line slots and Redo, and handles the centre hold for literal typing.
- [KeepNotes](app/src/kbd/ime/KeepNotes.java) identifies Keep prose fields that suppress suggestions. [Typing](app/src/kbd/ime/Typing.java) enables read-only predictions there. [KeepNotesTest](app/android-test/kbd/ime/KeepNotesTest.java) checks the package, flags and protected field exclusions.
- [VoiceInput](app/src/kbd/ime/VoiceInput.java) owns one on-device recognition session. [MicrophonePermission](app/src/kbd/app/MicrophonePermission.java) requests microphone access from a foreground activity. [MicrophoneButton](app/src/kbd/ime/MicrophoneButton.java) shows the available action inside the right suggestion slot.
- [VoiceSettings](app/src/kbd/app/VoiceSettings.java) shows dictation and permission status. [SpeechPack](app/src/kbd/app/SpeechPack.java) checks the on-device provider and requests downloads. [SpeechLanguage](app/src/kbd/app/SpeechLanguage.java) matches the device locale to the reported languages.
- [VoiceInputTest](app/voice-test/kbd/ime/VoiceInputTest.java) exercises permission, cancellation, timeout and stale callbacks with isolated Android test doubles. Only the JVM voice test compiles these doubles.
- [InputView](app/src/kbd/ime/InputView.java) reserves the overlapping portion of Android's navigation bar below the IME's calibrated keyboard and manual gap. [BottomClearance](app/src/kbd/ime/BottomClearance.java) calculates the overlap from window and input edges.
- The [keyboard view map](design/keys-map.md) covers drawing, touches, cursor dragging, the long-press picker and the inline autofill host.
- The [spatial map](design/spatial-map.md) covers geometry, sequence alignment, learning, evaluation and the replay format. [Replay](engine/cli/kbd/cli/Replay.java) runs the evaluation on Linux.
- [BoundaryTouches](engine/src/kbd/words/BoundaryTouches.java) checks taps against the active map. [BoundaryRanking](engine/src/kbd/words/BoundaryRanking.java) scores missed Space and Shift candidates for [tap-only recovery](design/word-prediction.md#missed-space-and-shift-in-025).
- The [word engine map](design/words-map.md) covers prediction, tokenisation, undo and the Android input connection.

## Hold timing and line suggestions

[HoldTimingDialog](app/src/kbd/app/HoldTimingDialog.java) measures a trial press and saves the delay validated by [HoldDelay](app/src/kbd/keys/HoldDelay.java). [TouchHold](app/src/kbd/keys/TouchHold.java) schedules against Android event time for the keyboard and [LiteralSlot](app/src/kbd/ime/LiteralSlot.java). [KeyboardTouchesTest](app/touch-test/kbd/keys/KeyboardTouchesTest.java) runs the handler against a controlled clock.

[LineSession](engine/src/kbd/words/LineSession.java) restricts pairs to confirmed edits. [LineContinuations](engine/src/kbd/words/LineContinuations.java) maintains bounded per-app evidence. [Typing](app/src/kbd/ime/Typing.java) checks the field and [Editor](engine/src/kbd/words/Editor.java) handles centre acceptance and undo.

## Adaptive correction

[KeyboardTouches](app/src/kbd/keys/KeyboardTouches.java) forwards physical release times through [KeyboardView](app/src/kbd/keys/KeyboardView.java) and [Typing](app/src/kbd/ime/Typing.java). [WordPace](engine/src/kbd/words/WordPace.java) measures an uninterrupted prefix. [TypingPace](engine/src/kbd/words/TypingPace.java) holds the shared estimate. [Editor](engine/src/kbd/words/Editor.java) checks it on Space and confirms each observation only after a successful edit. See the [word engine map](design/words-map.md).

## Prediction insights

[PredictionSample](engine/src/kbd/words/PredictionSample.java) identifies manually typed words after successful commits. [InsightSampler](app/src/kbd/ime/InsightSampler.java) evaluates them off the typing thread. The [comparison](engine/src/kbd/words/PredictionComparison.java) shares its exact offer search with the [desktop benchmark](engine/cli/kbd/cli/KeystrokeBenchmark.java). [InsightStore](app/src/kbd/app/InsightStore.java) gates observations and persists [per-app counts](engine/src/kbd/words/InsightCounts.java) outside the profile. [PredictionInsights](app/src/kbd/app/PredictionInsights.java) selects an app and [PredictionInsightResults](app/src/kbd/app/PredictionInsightResults.java) displays its [totals](engine/src/kbd/words/PredictionTotals.java).

[KeystrokeSavings](engine/src/kbd/words/KeystrokeSavings.java) estimates action costs from committed edits in [Typing](app/src/kbd/ime/Typing.java). [InsightStore](app/src/kbd/app/InsightStore.java) batches a device total and optional [per-app savings](engine/src/kbd/words/AppSavings.java). [KeystrokeSavingsTest](engine/test/kbd/words/KeystrokeSavingsTest.java) covers undo, automatic gaps, retyping and app data.

## Profile backups

[BackupPage](app/src/kbd/app/BackupPage.java) coordinates the document picker and review. [BackupPassword](app/src/kbd/app/BackupPassword.java) collects credentials. [BackupStore](app/src/kbd/app/BackupStore.java) snapshots and replaces selected profile sections. [BackupData](app/src/kbd/app/BackupData.java) validates transferable fields, and [BackupFile](engine/src/kbd/backup/BackupFile.java) handles the portable binary container. [Format and tests](design/backup.md).

## Character prediction and training

The [training and evaluation guide](design/characters.md) describes the pipeline and its limits. The Android typing path works with or without the local language pack.

| File | Responsibility |
| --- | --- |
| [train-characters.sh](train-characters.sh) | Runs local extraction, training and evaluation |
| [zim_prose.cpp](training/zim_prose.cpp) and [html_prose.hpp](training/html_prose.hpp) | Selects archive entries and extracts paragraph text |
| [sample.py](training/sample.py) | Selects sources and splits deduplicated documents |
| [EnglishTokens](engine/cli/kbd/cli/EnglishTokens.java) and [TrainCharacters](engine/cli/kbd/cli/TrainCharacters.java) | Finds words in prose and writes a model atomically |
| [TrainLexicon](engine/cli/kbd/cli/TrainLexicon.java) and [TrainingFiles](engine/cli/kbd/cli/TrainingFiles.java) | Counts corpus terms and shares staged writes with character training |
| [WordSequences](engine/cli/kbd/cli/WordSequences.java) | Splits training and evaluation text into runs of ordinary words with internal apostrophes |
| [TrainWordMarkov](engine/cli/kbd/cli/TrainWordMarkov.java) and [TransitionCounts](engine/cli/kbd/cli/TransitionCounts.java) | Count word transitions and select bounded one-word and two-word contexts |
| [WordPredictionBenchmark](engine/cli/kbd/cli/WordPredictionBenchmark.java) | Compares next-word and prefix predictions with and without the stock model |
| [KeystrokeBenchmark](engine/cli/kbd/cli/KeystrokeBenchmark.java) | Counts first exact offers before a word is fully typed |
| [import_messages.py](training/import_messages.py), [whatsapp_text.py](training/whatsapp_text.py) and [signal_text.py](training/signal_text.py) | Select outgoing text and prepare [private chronological samples](design/personal-samples.md) |
| [PersonalBenchmark](engine/cli/kbd/cli/PersonalBenchmark.java) | Compares stock and learned predictions on later messages without saving personal counts |
| [RescueBenchmark](engine/cli/kbd/cli/RescueBenchmark.java) and [RescueCases](engine/cli/kbd/words/RescueCases.java) | Generate repeatable compound errors and measure corrections and Space changes |
| [LanguageAssets](app/src/kbd/ime/LanguageAssets.java) | Loads and caches the optional mixed models for Android |
| [CharacterModel](engine/src/kbd/chars/CharacterModel.java) | Counts, smooths and quantizes letter transitions and scores spellings |
| [TouchDecoder](engine/src/kbd/chars/TouchDecoder.java) | Searches nearby letter alternatives with spatial penalties |
| [CharacterBenchmark](engine/cli/kbd/cli/CharacterBenchmark.java) | Measures held-out letter probabilities and seeded synthetic touch errors |
| [LetterEditBenchmark](engine/cli/kbd/cli/LetterEditBenchmark.java) | Tests missing, extra and doubled letters through the editor on a repeatable sample of held-out words |
| [CharacterReplay](engine/cli/kbd/spatial/CharacterReplay.java) | Uses the fitted tap map to find letter runs and scores decoded changes against replay alignment |
| [compile-engine.sh](scripts/compile-engine.sh) | Compiles the Java engine and desktop CLIs for training and both replay scripts |

## Build and verification

[scripts/emoji-catalogue.py](scripts/emoji-catalogue.py) generates [emoji.tsv](app/assets/emoji.tsv) from checksum-pinned Unicode Emoji 16.0 and CLDR 47 English annotations. Run `python3 scripts/emoji-catalogue.py DIRECTORY` with `emoji-test.txt`, `annotations.xml` and `derived.xml` from the [listed sources](THIRD_PARTY_NOTICES.txt).

[TrailerMelody](app/src/kbd/keys/TrailerMelody.java) stores the plucked lead from Open Source Input. [ClassicMelodies](app/src/kbd/keys/ClassicMelodies.java) indexes eight scores using [MelodyNotes](app/src/kbd/keys/MelodyNotes.java) for pitch and duration. Append new scores to keep the bit positions in saved settings stable. [Toccata](app/src/kbd/keys/Toccata.java) adapts bars 1–5, 12–14 and 30–34 of [Mutopia’s public-domain BWV 565 score](https://www.mutopiaproject.org/cgibin/piece-info.cgi?id=1780) for one voice.

[MelodySession](app/src/kbd/keys/MelodySession.java) keeps the keyboard’s two [MelodySequence](app/src/kbd/keys/MelodySequence.java) positions across view changes. Each advances only after successful playback. [MelodyTiming](app/src/kbd/keys/MelodyTiming.java) schedules real and completion notes using the recent typing pace. [KeySounds](app/src/kbd/keys/KeySounds.java) handles the visible keyboard’s SoundPool, DND and ringer checks and the [chromatic mapping](app/src/kbd/keys/KeyNotes.java).

[SoundSettings](app/src/kbd/keys/SoundSettings.java) selects the note samples, score and [local gain](app/src/kbd/keys/ToneVolume.java). [key-sounds.py](scripts/key-sounds.py) renders the original and [soft piano](scripts/soft_piano.py) samples during the build. The keyboard loads only the pitches needed for the current selection.

[PrintMelody](scripts/PrintMelody.java) exports both sets of scores at build time. [The synthesizer](scripts/key-sounds.py) renders each unique pitch to uncompressed PCM for the APK and mixes the local listening preview. Its single-directory command still renders the original chromatic tones for the promo.

[AndroidManifest.xml](app/AndroidManifest.xml) registers the launcher and bound input method. [ime.xml](app/res/xml/ime.xml) declares English and inline suggestions. [build.sh](build.sh) compiles, packages, signs and verifies the APK. [scripts/env.sh](scripts/env.sh) configures the SDK and temp paths, and [scripts/dependencies.sh](scripts/dependencies.sh) pins the AndroidX inputs. [test.sh](test.sh) discovers standalone JVM test entry points in the engine and keyboard tests. [replay.sh](replay.sh) compiles and invokes the Linux CLI.

[Android APK](.github/workflows/android.yml) verifies pull requests, builds installable artifacts on main and publishes versioned releases on request. [Signing and release notes](design/github-builds.md) explain the separate build identities.

## Promo

[Promo production notes](promo/README.md) map the [timed script](promo/SCRIPT.md), Android demo editor and capture tools to the frame renderer, musical tap mix and final proof sheet. None of the demo editor or movie tooling is compiled into Kbd.

The [live typing cut](promo/live/SCRIPT.md) uses [Android test instrumentation](promo/editor/Take.java) to capture the demo field and keyboard after each tap. [Timing](promo/live/timing.py) synchronises [the enlarged editor](promo/live/editor.py), [chapters](promo/live/scenes.py), [closing edit](promo/live/closing.py) and [audio](promo/live/sound.py). [Checks](promo/live/check.py) run against local takes. [live.sh](promo/live.sh) assembles and verifies the edit, and [archive.py](promo/live/archive.py) packages the selected demo takes locally.
