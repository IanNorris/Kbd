# Touch calibration and replay

| File | Responsibility |
| --- | --- |
| [KeyLayout](../engine/src/kbd/spatial/KeyLayout.java) | Defines the stock key geometry in logical grid units. |
| [AnchorFit](../engine/src/kbd/spatial/AnchorFit.java) | Estimates row height and the bottom gap from blind numeric distances. The screen clamps the preview to its available area. |
| [SpatialModel](../engine/src/kbd/spatial/SpatialModel.java) | Recognizes taps in the five-row layout and stores confirmed personal landing distributions. |
| [LandingStats](../engine/src/kbd/spatial/LandingStats.java) | Updates weighted landing means and spreads without storing raw touches. |
| [RepairTracker](../engine/src/kbd/spatial/RepairTracker.java) | Supplies low-weight observations for quick nearby replacements during normal typing. |
| [Practice](../engine/src/kbd/spatial/Practice.java) | Runs training phrases, freezes the recognition model, and records three held-out phrases. |
| [Trial](../engine/src/kbd/spatial/Trial.java) | Records the prompt and timed physical taps, tracks edits, trains on confidently aligned strikes, and scores replay. |
| [TrialAlignment](../engine/src/kbd/spatial/TrialAlignment.java) | Aligns strikes to expected actions with separate insertion, omission and substitution costs. |
| [Evaluation](../engine/src/kbd/spatial/Evaluation.java) | Reports replay counts, directional confusions and space error rates. |
| [ReplayFile](../engine/src/kbd/spatial/ReplayFile.java) | Packages the versioned model and held-out trials into one UTF-8 export. |
| [Replay](../engine/cli/kbd/cli/Replay.java) | Reads a calibration export on Linux and compares recognition for each held-out phrase and for the full set. |
| [SpatialTest](../engine/test/kbd/spatial/SpatialTest.java) | Checks geometry, fit, recognition, alignment, replay, repairs and trial isolation. |
| [ReplayTest](../engine/test/kbd/cli/ReplayTest.java) | Checks exported files, command output, usage and malformed inputs on the JVM. |

Tap coordinates use one letter width on the horizontal axis and one key row on the vertical axis. The number row starts at zero. The bottom edge is five. Record uncovered touches as `Gap` during an exercise. The stock map leaves the A–L gutters blank. Learned recognition may reach into those gutters, and the area below the bottom row stays empty.

Training uses a drawn layout with explicit Shift and Space. Held-out drills compare the same recorded strikes and alignment against stock geometry and the learned model. The report counts confidently aligned substitutions, definite omissions, and extra taps. It also lists ambiguous actions and first strikes in clear manual retries separately. The recognition model keeps weighted summaries. The guided replay export includes timed touch positions and excludes normal typing.

For live repairs, call `RepairTracker.reset()` when the editor context changes or a non-tap gesture breaks the sequence. The caller can stage updates on a pending model and apply them when the next keyboard session starts.

The Linux entry point is `kbd.cli.Replay`. Pass a calibration export produced by `ReplayFile.encode` as the only argument. The first line carries the model encoded as Base64 after a version marker. Each following line is one encoded held-out trial.
