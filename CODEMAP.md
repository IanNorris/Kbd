# Code map

The engine under `engine/src` has no Android imports. The input method and setup app share the same key grid, touch model and text editor. Keep platform-specific actions at the Android boundary.

## Setup and calibration

| File | Responsibility |
| --- | --- |
| [Setup](app/src/kbd/app/Setup.java) | Launcher, settings, Android keyboard picker, history navigation and document picker |
| [Ui](app/src/kbd/app/Ui.java) | Shared controls, density conversions and keyboard sizing |
| [Anchors](app/src/kbd/app/Anchors.java) | Blank-screen prompts and bottom-relative tap measurements |
| [BoardPage](app/src/kbd/app/BoardPage.java) | Shared scrollable panel above a bottom-aligned keyboard |
| [Geometry](app/src/kbd/app/Geometry.java) | Preview and manual height and gap adjustment |
| [Guided](app/src/kbd/app/Guided.java) | Hidden-input typing practice, progress and validation |
| [Results](app/src/kbd/app/Results.java) | Comparison and decision to save a layout |
| [Profile](app/src/kbd/app/Profile.java) | Dated geometry revisions, frozen validation maps and separate touch refinements |
| [ReplayExport](app/src/kbd/app/ReplayExport.java) | Writes the selected replay using Android's document provider |
| [Sandbox](app/src/kbd/app/Sandbox.java) | Scratch editor using an in-memory predictor |

## Input method and portable modules

- [KeyboardService](app/src/kbd/ime/KeyboardService.java) coordinates Android input sessions, the active map, deferred repairs, word history and autofill. [SuggestionRow](app/src/kbd/ime/SuggestionRow.java) displays three single-line slots and Redo.
- The [keyboard view map](design/keys-map.md) covers drawing, touches, cursor dragging, the long-press picker and the inline autofill host.
- The [spatial map](design/spatial-map.md) covers geometry, sequence alignment, learning, evaluation and the replay format. [Replay](engine/cli/kbd/cli/Replay.java) runs the evaluation on Linux.
- The [word engine map](design/words-map.md) covers prediction, tokenisation, undo and the Android input connection.

## Build and verification

[AndroidManifest.xml](app/AndroidManifest.xml) registers the launcher and bound input method. [ime.xml](app/res/xml/ime.xml) declares English and inline suggestions. [build.sh](build.sh) compiles, packages, signs and verifies the APK. [scripts/env.sh](scripts/env.sh) configures the SDK and temp paths, and [scripts/dependencies.sh](scripts/dependencies.sh) pins the AndroidX inputs. [test.sh](test.sh) discovers standalone JVM test entry points in the engine and keyboard tests. [replay.sh](replay.sh) compiles and invokes the Linux CLI.
