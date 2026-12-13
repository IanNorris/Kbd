# Keyboard view

| File | Responsibility |
| --- | --- |
| [KeyboardView](../app/src/kbd/keys/KeyboardView.java) | Hosts the grid, selects the tap interpretation and forwards editor actions. |
| [KeyboardLayout](../app/src/kbd/keys/KeyboardLayout.java) | Defines letter and symbol grids, the mode cycle and long-press choices. |
| [KeyboardTouches](../app/src/kbd/keys/KeyboardTouches.java) | Tracks Android pointer IDs, hold timers, pickers and word deletion repeats. |
| [KeyPress](../app/src/kbd/keys/KeyPress.java) | Classifies movement and tracks incremental cursor displacement for one press. |
| [KeyNotes](../app/src/kbd/keys/KeyNotes.java) | Assigns chromatic MIDI notes to board positions and fixed notes to controls. |
| [KeySounds](../app/src/kbd/keys/KeySounds.java) | Preloads and plays short bundled tones on a worker while the board is visible and sound is enabled. |
| [ShiftChord](../app/src/kbd/keys/ShiftChord.java) | Pairs a letter with a preceding Shift that stays down through the letter's release. |
| [KeyboardPicker](../app/src/kbd/keys/KeyboardPicker.java) | Positions the long-press options and hit-tests their selection. |
| [KeyboardDrawing](../app/src/kbd/keys/KeyboardDrawing.java) | Draws keys, press state and the long-press picker. |
| [KeyboardBoundaries](../app/src/kbd/keys/KeyboardBoundaries.java) | Samples the active recognition map for the diagnostic overlay. |
| [AutofillStrip](../app/src/kbd/ime/AutofillStrip.java) | Hosts provider content or the normal suggestion row in the same strip. |
| [Sandbox](../app/src/kbd/app/Sandbox.java) | Runs the editor and keyboard together in a scratchpad with an in-memory predictor. |
| [EmojiPanel](../app/src/kbd/keys/EmojiPanel.java) | Hosts the grid, favourites and local search keyboard. The bottom row shares the main board’s row height and mode key width so ABC stays under the same thumb in both views. Loads and filters the catalogue by device font off the UI thread. |
| [EmojiCatalogue](../app/src/kbd/keys/EmojiCatalogue.java) | Parses the packaged names, ranks keyword and prefix matches, and supplies startup choices. |
| [EmojiSession](../app/src/kbd/keys/EmojiSession.java) | Keeps query edits separate from committed emoji and handles learning eligibility. |
| [EmojiUsage](../app/src/kbd/keys/EmojiUsage.java) | Bounds and ranks app-private favourite counts. |
| [EmojiTest](../app/test/kbd/keys/EmojiTest.java) | Checks real and synthetic catalogue searches, private sessions and favourites. |
| [KeysTest](../app/test/kbd/keys/KeysTest.java) | Exercises physical layout, punctuation directions, cursor steps and picker bounds. |

Size the view to the five key rows. Ordinary taps report down coordinates, with x from 0 to 10 and y from 0 to 5. The enclosing screen owns the suggestions, row height and bottom gap. The view keeps bottom-row strokes attached to their original keys through release.

Tapping the mode key cycles through symbols, emoji and letters. The adjacent page selector on the right of Space switches between the two symbol grids. Holding it or tapping the gear on the symbols page opens settings. The editor owns Shift state and double-tap Caps Lock. When Shift goes down first and the letter lifts first, the letter release sends Shift and then the letter. Lifting that Shift pointer sends no duplicate. Flicked punctuation and normal picker choices carry NaN in both coordinate fields. A Backspace hold sends one deletion request and haptic per repeat, then calls `finishDelete` once when the gesture ends.

**Musical key sounds** is off by default. Chromatic pitches stay attached to the printed positions as the recognition map adapts. Both melody styles estimate tempo from the last six letter intervals. A pause longer than 650 ms resets the tempo estimate. The two playback positions survive pauses and keyboard recreation for the lifetime of the IME process. The practice board uses a separate session. Changing the playlist keeps the current position if the tune remains selected. Otherwise playback starts at the first selected tune.

The editor counts net added code points on a successful choice. Audio receives only that count. A physical tap cancels pending completion notes. Accepted taps and picker selections play once. A Backspace hold plays on the first deletion only. Kbd applies the square of the volume fraction to both SoundPool channels. Android’s system stream sets the ceiling. At zero the worker releases the player. The worker checks [Android’s interruption filter](https://developer.android.com/reference/android/app/NotificationManager#getCurrentInterruptionFilter()) and ringer before each note, including queued notes. Only an unrestricted filter and a normal ringer allow playback. Sensitive editors and calibration suppress the tones.

Outside training, a held letter or digit highlights its corner symbol and gives a haptic tick. A stationary release commits that symbol. Sliding into the picker selects an alternative, and sliding away cancels. The same table supplies corner hints on the letters page. The symbols page has a dedicated £ key. The second page starts with angle brackets, vertical bar and tilde. Both grids together cover printable ASCII punctuation.

The optional comma key occupies the first three quarters of a letter width inside the normal Space key. Its printed bounds take priority over the saved map. Guided calibration and the other pages use the original geometry.

A punctuation flick can begin on the drawn period key or in its personalized touch area. The first clear direction locks the preview and gives a haptic tick. Up or down needs 8 dp for an apostrophe or comma. Right or left needs 14 dp for a question mark or exclamation mark. Release inserts the preview. Small drift keeps the original tap interpretation, large unresolved diagonals cancel, and holding opens the punctuation picker. Space and control keys retain their own gestures.

Training uses the stock visible layout. It forwards margin taps in the A–L row as `Gap` and hides pressed-key highlights. Holding period opens a picker with period and question mark. A selection records the original period touch coordinates. Diagnostic mode draws sampled recognition boundaries when the alphabet page is visible. Call `setModel` after updating the active map to refresh the overlay.
