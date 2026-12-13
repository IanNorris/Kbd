package kbd.keys;

import android.util.SparseArray;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import java.util.IdentityHashMap;
import java.util.Map;

final class KeyboardTouches {
    private static final long FIRST_REPEAT_MS = 410;
    private static final long MIN_REPEAT_MS = 84;
    private static final long REPEAT_ACCELERATION_MS = 55;

    private final KeyboardView view;
    private final SparseArray<KeyPress> presses = new SparseArray<>();
    private final Map<KeyPress, TouchHold> holds = new IdentityHashMap<>();
    private final ShiftChord shifts = new ShiftChord();
    private KeyboardPicker picker;
    private int pickerPointer = -1;
    private KeyPress deleting;
    private boolean gestureActive;

    KeyboardTouches(KeyboardView view) {
        this.view = view;
    }

    KeyboardPicker picker() {
        return picker;
    }

    boolean pressed(KeyboardLayout.Key key) {
        for (int index = 0; index < presses.size(); index++) {
            KeyPress press = presses.valueAt(index);
            if (press.physical == key && !press.used) return true;
        }
        return false;
    }

    String periodPreview() {
        for (int index = 0; index < presses.size(); index++) {
            String flick = presses.valueAt(index).periodFlick();
            if (flick != null) return flick;
        }
        return null;
    }

    boolean handle(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) gestureActive = true;
        // A reset or mode change clears the gesture even if another pointer remains down.
        if (!gestureActive) return true;
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                down(event);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                // An existing finger can open its picker before the next finger lands.
                move(event);
                if (gestureActive) down(event);
                break;
            case MotionEvent.ACTION_MOVE:
                move(event);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                up(event);
                if (action == MotionEvent.ACTION_UP) gestureActive = false;
                break;
            case MotionEvent.ACTION_CANCEL:
                cancel();
                break;
            default:
                return false;
        }
        view.invalidate();
        return true;
    }

    void cancel() {
        gestureActive = false;
        for (int index = 0; index < presses.size(); index++) {
            stopTimer(presses.valueAt(index));
        }
        presses.clear();
        shifts.clear();
        finishDelete(deleting);
        picker = null;
        pickerPointer = -1;
        view.interruptPace();
        view.invalidate();
    }

    private void down(MotionEvent event) {
        int index = event.getActionIndex();
        int pointer = event.getPointerId(index);
        float x = view.logicalX(event.getX(index));
        float y = view.logicalY(event.getY(index));
        if (picker != null) {
            if (picker.index(x, y) >= 0 && pickerPointer == -1) {
                pickerPointer = pointer;
                picker.owner.move(x, y);
            } else if (pickerPointer == -1) {
                picker = null;
            }
            return;
        }
        KeyPress press = view.pressAt(x, y);
        if (press == null) return;
        presses.put(pointer, press);
        shifts.down(press);
        if (!view.training() || press.periodOrigin()) startHold(press, event.getEventTime());
    }

    private void move(MotionEvent event) {
        for (int index = 0; index < event.getPointerCount(); index++) {
            int pointer = event.getPointerId(index);
            KeyPress press = presses.get(pointer);
            if (press != null) update(event, index, press);
            else if (picker != null && pickerPointer == pointer) {
                picker.owner.move(view.logicalX(event.getX(index)), view.logicalY(event.getY(index)));
            }
        }
    }

    private void up(MotionEvent event) {
        int index = event.getActionIndex();
        int pointer = event.getPointerId(index);
        KeyPress press = presses.get(pointer);
        boolean canceled = (event.getFlags() & MotionEvent.FLAG_CANCELED) != 0;
        if (press != null) {
            if (!canceled) {
                long time = event.getEventTime();
                if (time < press.holdAt) undoHoldPreview(press);
                update(event, index, press);
            }
            presses.remove(pointer);
            shifts.end(press);
            stopTimer(press);
        }
        if (canceled) {
            finishDelete(press);
            if (pickerPointer == pointer) {
                picker = null;
                pickerPointer = -1;
            }
            return;
        }
        if (pickerPointer == pointer) {
            choose(event, index, press);
            return;
        }
        // Releases reach the editor in the same order as the resulting letters.
        if (press != null) resolve(press, event.getEventTime());
    }

    private void update(MotionEvent event, int index, KeyPress press) {
        if (!view.training() && press.periodOrigin()) {
            updatePeriod(event, index, press);
            return;
        }
        for (int sample = 0; sample < event.getHistorySize(); sample++) {
            position(press, event.getHistoricalX(index, sample), event.getHistoricalY(index, sample),
                event.getHistoricalEventTime(sample));
        }
        long time = event.getEventTime();
        position(press, event.getX(index), event.getY(index), time);
        if (view.training()) return;
        if (physically(press, KeyboardLayout.SPACE)
                && ((press.cursor && (!press.holdPreview || time >= press.holdAt))
                    || press.horizontalSwipe())) {
            press.cursor = true;
            int steps = press.cursorSteps();
            if (steps != 0) view.moveCursor(steps);
        }
    }

    private void position(KeyPress press, float x, float y, long time) {
        if (time > press.holdAt) advanceHold(press, time);
        press.move(view.logicalX(x), view.logicalY(y));
        settleHold(press, press.moved, time);
    }

    private void updatePeriod(MotionEvent event, int index, KeyPress press) {
        float density = view.getResources().getDisplayMetrics().density;
        float keyWidthDp = view.getWidth() / (KeyboardLayout.WIDTH * density);
        float rowHeightDp = view.getHeight() / (KeyboardLayout.HEIGHT * density);
        // Coalesced samples can contain the flick before the current point curls back.
        for (int sample = 0; sample < event.getHistorySize(); sample++) {
            periodSample(press, event.getHistoricalX(index, sample),
                event.getHistoricalY(index, sample), event.getHistoricalEventTime(sample),
                keyWidthDp, rowHeightDp);
        }
        periodSample(press, event.getX(index), event.getY(index), event.getEventTime(),
            keyWidthDp, rowHeightDp);
    }

    private void periodSample(KeyPress press, float x, float y, long time,
                              float keyWidthDp, float rowHeightDp) {
        if (time > press.holdAt) advanceHold(press, time);
        press.move(view.logicalX(x), view.logicalY(y));
        settleHold(press, press.movedFromPeriod(keyWidthDp, rowHeightDp), time);
        if (press.detectPeriodFlick(keyWidthDp, rowHeightDp)) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
    }

    private void settleHold(KeyPress press, boolean moved, long time) {
        if (moved) {
            if (time <= press.holdAt) undoHoldPreview(press);
            stopHold(press);
        } else if (time == press.holdAt) {
            advanceHold(press, time);
        }
    }

    private void undoHoldPreview(KeyPress press) {
        if (!press.holdPreview) return;
        // A queued touch sample can precede a preview the clock has already displayed.
        press.holdPreview = false;
        press.cursor = false;
        if (picker != null && picker.owner == press) {
            picker = null;
            pickerPointer = -1;
            press.used = false;
        }
    }

    private void resolve(KeyPress press, long tapTimeMs) {
        if (press.deleting) {
            finishDelete(press);
        } else if (!press.used && !press.cursor) {
            releaseTap(press, tapTimeMs);
        }
    }

    private void releaseTap(KeyPress press, long tapTimeMs) {
        if (press.periodFlick() != null) {
            view.flick(press);
            return;
        }
        if (press.periodDrag()) return;
        if (!view.training() && press.movedControl()) return;
        KeyPress shift = shifts.takeFor(press);
        if (shift != null) {
            stopTimer(shift);
            view.tap(shift, tapTimeMs);
        }
        view.tap(press, tapTimeMs);
    }

    private void startHold(KeyPress press, long downTime) {
        KeyboardLayout.Key anchor = press.periodOrigin()
            ? KeyboardLayout.named(view.keys(), KeyboardLayout.PERIOD) : press.physical;
        if (anchor == null) return;
        String code = anchor.code;
        String[] alternatives = KeyboardLayout.alternatives(code, view.training());
        if (!KeyboardLayout.SPACE.equals(code) && !KeyboardLayout.BACKSPACE.equals(code)
                && !KeyboardLayout.MODE.equals(code) && alternatives == null) return;
        TouchHold hold = new TouchHold(view.getHandler(), downTime, view.holdDelayMs(),
            () -> hold(press, anchor, alternatives));
        press.holdAt = hold.deadline();
        holds.put(press, hold);
    }

    private void advanceHold(KeyPress press, long time) {
        TouchHold hold = holds.get(press);
        if (hold != null) hold.advanceTo(time);
    }

    private void hold(KeyPress press, KeyboardLayout.Key anchor, String[] alternatives) {
        if (picker != null || press.moved) return;
        switch (anchor.code) {
            case KeyboardLayout.SPACE:
                press.cursor = true;
                press.holdPreview = true;
                break;
            case KeyboardLayout.BACKSPACE:
                startDelete(press);
                break;
            case KeyboardLayout.MODE:
                press.used = true;
                view.gestureHaptic(HapticFeedbackConstants.LONG_PRESS);
                view.sound(press);
                view.openSettings();
                break;
            default:
                showPicker(press, anchor, alternatives);
                break;
        }
        view.invalidate();
    }

    private void showPicker(KeyPress press, KeyboardLayout.Key anchor, String[] alternatives) {
        int index = presses.indexOfValue(press);
        if (index < 0) return;
        press.used = true;
        press.holdPreview = true;
        picker = new KeyboardPicker(press, anchor, alternatives, view.shifted());
        pickerPointer = presses.keyAt(index);
        if (picker.hasDefaultChoice()) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
    }

    private void choose(MotionEvent event, int index, KeyPress press) {
        float x = view.logicalX(event.getX(index));
        float y = view.logicalY(event.getY(index));
        pickerPointer = -1;
        // Pickers without a hinted symbol stay open on a stationary release.
        if (picker.staysOpen(press)) return;
        String choice = picker.releaseChoice(press, x, y);
        KeyPress owner = picker.owner;
        boolean defaultChoice = picker.hasDefaultChoice();
        picker = null;
        if (choice != null) {
            if (!defaultChoice) view.gestureHaptic(HapticFeedbackConstants.KEYBOARD_TAP);
            view.pickerKey(choice, owner);
        }
    }

    private void startDelete(KeyPress press) {
        if (deleting != null) {
            press.used = true;
            return;
        }
        deleting = press;
        press.deleting = true;
        view.sound(press);
        press.repeatInterval = FIRST_REPEAT_MS;
        press.repeatTimer = () -> repeatDelete(press);
        repeatDelete(press);
    }

    private void repeatDelete(KeyPress press) {
        view.deleteWord();
        view.backspaceHaptic();
        if (deleting != press) return;
        view.postDelayed(press.repeatTimer, press.repeatInterval);
        press.repeatInterval = Math.max(MIN_REPEAT_MS,
            press.repeatInterval - REPEAT_ACCELERATION_MS);
    }

    private void finishDelete(KeyPress press) {
        if (press == null || deleting != press) return;
        deleting = null;
        press.deleting = false;
        press.used = true;
        view.finishDelete();
    }

    private void stopTimer(KeyPress press) {
        stopHold(press);
        if (press.repeatTimer != null) view.removeCallbacks(press.repeatTimer);
    }

    private void stopHold(KeyPress press) {
        TouchHold hold = holds.remove(press);
        if (hold != null) hold.cancel();
    }

    private static boolean physically(KeyPress press, String code) {
        return press.physical != null && code.equals(press.physical.code);
    }
}
