# Keyboard view

| File | Responsibility |
| --- | --- |
| [KeyboardView](../app/src/kbd/keys/KeyboardView.java) | Hosts the grid, selects the tap interpretation and forwards editor actions. |
| [KeyboardLayout](../app/src/kbd/keys/KeyboardLayout.java) | Uses the replay engine's stock geometry for all three pages and defines symbol, emoji and long-press choices. |
| [KeyboardTouches](../app/src/kbd/keys/KeyboardTouches.java) | Tracks Android pointer IDs, hold timers, pickers and word deletion repeats. |
| [KeyPress](../app/src/kbd/keys/KeyPress.java) | Classifies movement and tracks incremental cursor displacement for one press. |
| [ShiftChord](../app/src/kbd/keys/ShiftChord.java) | Pairs a letter with a preceding Shift that stays down through the letter's release. |
| [KeyboardPicker](../app/src/kbd/keys/KeyboardPicker.java) | Positions the long-press options and hit-tests their selection. |
| [KeyboardDrawing](../app/src/kbd/keys/KeyboardDrawing.java) | Draws keys, press state and the long-press picker. |
| [KeyboardBoundaries](../app/src/kbd/keys/KeyboardBoundaries.java) | Samples the active recognition map for the diagnostic overlay. |
| [AutofillStrip](../app/src/kbd/ime/AutofillStrip.java) | Hosts provider content or the normal suggestion row in the same strip. |
| [Sandbox](../app/src/kbd/app/Sandbox.java) | Runs the editor and keyboard together in a scratchpad with an in-memory predictor. |
| [KeysTest](../app/test/kbd/keys/KeysTest.java) | Exercises physical layout, punctuation directions, cursor steps and picker bounds. |

Size the view to the five key rows. Ordinary taps report down coordinates, with x from 0 to 10 and y from 0 to 5. The enclosing screen owns the suggestions, row height and bottom gap. The view keeps bottom-row strokes attached to their original keys through release.

The mode key opens symbols on tap and emoji on hold. The editor owns Shift state and double-tap Caps Lock. When Shift goes down first and the letter lifts first, the letter release sends Shift and then the letter. Lifting that Shift pointer sends no duplicate. Flicked punctuation and normal picker choices carry NaN in both coordinate fields. A Backspace hold sends one deletion request and haptic per repeat, then calls `finishDelete` once when the gesture ends.

Outside training, a held digit highlights the UK number-row symbol and gives a haptic tick. A stationary release commits that symbol. Sliding into the picker selects an alternative, and sliding away cancels. The same table supplies corner hints on the letters page. The symbols page has a dedicated £ key. Tilde is available under the adjacent backtick.

The optional comma key occupies the first three quarters of a letter width inside the normal Space key. Its printed bounds take priority over the saved map. Guided calibration and the other pages use the original geometry.

A punctuation flick can begin on the drawn period key or in its personalized touch area. The first predominantly vertical move of at least 8 dp previews a comma (down) or apostrophe (up) and gives a haptic tick. Release inserts the preview. Small drift keeps the original tap interpretation, deliberate sideways swipes cancel, and holding opens the punctuation picker. Space and control keys retain their own gestures.

Training uses the stock visible layout. It forwards margin taps in the A–L row as `Gap` and hides pressed-key highlights. Holding period opens a picker with period and question mark. A selection records the original period touch coordinates. Diagnostic mode draws sampled recognition boundaries when the alphabet page is visible. Call `setModel` after updating the active map to refresh the overlay.
