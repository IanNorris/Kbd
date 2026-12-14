# Touch calibration and replay

| File | Responsibility |
| --- | --- |
| [KeyLayout](../engine/src/kbd/spatial/KeyLayout.java) | Defines the stock key geometry in logical grid units. |
| [AnchorFit](../engine/src/kbd/spatial/AnchorFit.java) | Estimates row height and the bottom gap from blind numeric distances. The screen clamps the preview to its available area. |
| [SpatialModel](../engine/src/kbd/spatial/SpatialModel.java) | Recognizes taps in the five-row layout and stores confirmed personal landing distributions. |
| [LandingStats](../engine/src/kbd/spatial/LandingStats.java) | Updates weighted landing means and spreads without storing raw touches. |
| [RepairTracker](../engine/src/kbd/spatial/RepairTracker.java) | Supplies low-weight observations for quick nearby replacements during normal typing. |
| [Practice](../engine/src/kbd/spatial/Practice.java) | Runs full calibration and focused inner-key refinement, then freezes recognition models and records held-out phrases. |
| [Trial](../engine/src/kbd/spatial/Trial.java) | Records the prompt and timed physical taps, tracks edits, trains on confidently aligned strikes, and scores replay. |
| [TrialAlignment](../engine/src/kbd/spatial/TrialAlignment.java) | Aligns strikes to expected actions with separate insertion, omission and substitution costs. |
| [Evaluation](../engine/src/kbd/spatial/Evaluation.java) | Reports replay counts, directional confusions and space error rates. |
| [ReplayFile](../engine/src/kbd/spatial/ReplayFile.java) | Packages the versioned model and held-out trials into one UTF-8 export. |
| [Replay](../engine/cli/kbd/cli/Replay.java) | Compares stock, personalized and optional previous recognition for each held-out phrase and for the full set. |
| [SpatialTest](../engine/test/kbd/spatial/SpatialTest.java) | Checks geometry, fit, recognition, alignment, replay, repairs and trial isolation. |
| [ReplayTest](../engine/test/kbd/cli/ReplayTest.java) | Checks exported files, command output, usage and malformed inputs on the JVM. |

Tap coordinates use one letter width on the horizontal axis and one key row on the vertical axis. The number row starts at zero. The bottom edge is five. Record uncovered touches as `Gap` during an exercise. The stock map leaves the A–L gutters blank. Learned recognition may reach into those gutters, and the area below the bottom row stays empty.

Training uses a drawn layout with explicit Shift and Space. Held-out drills compare the same recorded strikes and alignment against stock geometry and the learned model. The report counts confidently aligned substitutions, definite omissions, and extra taps. It also lists ambiguous actions and first strikes in clear manual retries separately. The recognition model keeps weighted summaries. The guided replay export includes timed touch positions and excludes normal typing.

Full calibration includes eight inner-key training phrases and four unseen checks alongside the original drills. Focused refinement starts from a copy of the current model and learns only Shift, A and the inner letter keys covered by those phrases. It compares the incoming and refined maps on the same held-out strikes. Space, N, punctuation and other unrelated landing distributions retain their prior weights and positions. A question mark selected from the period picker is recorded and scored as a literal action. It supplies no key position sample.

For live repairs, call `RepairTracker.reset()` when the editor context changes or a non-tap gesture breaks the sequence. The caller can stage updates on a pending model and apply them when the next keyboard session starts.

From 0.2.15 onwards, calibration taps are used for the current review only. These instructions apply to older validation exports. The Linux entry point is `kbd.cli.Replay`. Pass a calibration export produced by `ReplayFile.encode` as the only argument. Standard exports use the original version marker followed by a tab and the Base64-encoded personalized model. Focused exports use the second version marker and add the Base64-encoded incoming model as a third field. Each following line is one encoded held-out trial, shared by all comparisons.
