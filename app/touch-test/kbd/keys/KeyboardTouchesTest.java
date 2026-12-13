package kbd.keys;

import android.view.MotionEvent;
import java.util.Arrays;
import static android.view.MotionEvent.*;

public final class KeyboardTouchesTest {
    public static void main(String[] args) {
        deadlineStartsAtThePointerEvent();
        releaseCanMatureAnUnprocessedHold();
        shortReleaseClearsAnAlreadyDisplayedPreview();
        batchedMotionBeforeTheDeadlineCancelsTheHold();
        backspaceFirstHoldUsesCustomDelay();
        queuedReleasePreventsWordDeletion();
        canceledPressesDoNotHold();
        existingHoldPrecedesLaterPointerDown();
        shiftChordRemainsATap();
    }

    private static void deadlineStartsAtThePointerEvent() {
        KeyboardView view = new KeyboardView(137);
        view.clock.advanceTo(1090);
        view.touches.handle(event(view, ACTION_DOWN, 1000, "A"));
        view.clock.advanceTo(1136);
        assert view.touches.picker() == null;
        view.clock.advanceTo(1137);
        assert view.touches.picker() != null;
        view.touches.handle(event(view, ACTION_UP, 1137, "A"));
        expect(view, "@");
    }

    private static void releaseCanMatureAnUnprocessedHold() {
        KeyboardView view = new KeyboardView(137);
        view.touches.handle(event(view, ACTION_DOWN, 1000, KeyboardLayout.MODE));
        view.touches.handle(event(view, ACTION_UP, 1137, KeyboardLayout.MODE));
        view.clock.advanceTo(1300);
        expect(view, "settings");
    }

    private static void shortReleaseClearsAnAlreadyDisplayedPreview() {
        KeyboardView view = new KeyboardView(137);
        view.touches.handle(event(view, ACTION_DOWN, 1000, "A"));
        view.clock.advanceTo(1150);
        assert view.touches.picker() != null;
        view.touches.handle(event(view, ACTION_UP, 1136, "A"));
        assert view.touches.picker() == null;
        view.touches.handle(event(view, ACTION_DOWN, 1200, KeyboardLayout.SPACE));
        view.clock.advanceTo(1350);
        view.touches.handle(event(view, ACTION_UP, 1336, KeyboardLayout.SPACE));
        expect(view, "A", KeyboardLayout.SPACE);
    }

    private static void batchedMotionBeforeTheDeadlineCancelsTheHold() {
        KeyboardView view = new KeyboardView(137);
        view.touches.handle(event(view, ACTION_DOWN, 1000, "A"));
        view.clock.advanceTo(1140);
        assert view.touches.picker() != null;
        MotionEvent moved = event(view, ACTION_MOVE, 1136, "S");
        view.touches.handle(event(view, ACTION_MOVE, 1150, 0, 0, moved, "A"));
        view.touches.handle(event(view, ACTION_UP, 1160, "A"));
        expect(view, "A");
    }

    private static void backspaceFirstHoldUsesCustomDelay() {
        KeyboardView view = new KeyboardView(81);
        String key = KeyboardLayout.BACKSPACE;
        view.touches.handle(event(view, ACTION_DOWN, 1000, key));
        view.clock.advanceTo(1080);
        expect(view);
        view.clock.advanceTo(1081);
        expect(view, "delete");
        view.clock.advanceTo(1490);
        expect(view, "delete");
        view.clock.advanceTo(1491);
        expect(view, "delete", "delete");
        view.clock.advanceTo(1846);
        view.touches.handle(event(view, ACTION_UP, 1847, key));
        view.clock.advanceTo(2500);
        expect(view, "delete", "delete", "delete", "finish");
    }

    private static void queuedReleasePreventsWordDeletion() {
        KeyboardView view = new KeyboardView(81);
        String key = KeyboardLayout.BACKSPACE;
        view.touches.handle(event(view, ACTION_DOWN, 1000, key));
        view.clock.postAtTime(() -> view.touches.handle(event(view, ACTION_UP, 1080, key)),
            null, 1081);
        view.clock.advanceTo(1090);
        expect(view, key);
    }

    private static void canceledPressesDoNotHold() {
        KeyboardView view = new KeyboardView(81);
        view.touches.handle(event(view, ACTION_DOWN, 1000, KeyboardLayout.BACKSPACE));
        view.touches.handle(event(view, ACTION_CANCEL, 1090, KeyboardLayout.BACKSPACE));
        view.clock.advanceTo(1200);
        view.touches.handle(event(view, ACTION_DOWN, 1200, KeyboardLayout.SHIFT));
        view.touches.handle(event(view, ACTION_POINTER_DOWN, 1201, 0, 1, null,
            KeyboardLayout.SHIFT, KeyboardLayout.BACKSPACE));
        view.touches.handle(event(view, ACTION_POINTER_UP, 1290, FLAG_CANCELED, 1, null,
            KeyboardLayout.SHIFT, KeyboardLayout.BACKSPACE));
        view.clock.advanceTo(1300);
        expect(view);
    }

    private static void shiftChordRemainsATap() {
        KeyboardView view = new KeyboardView(81);
        String shift = KeyboardLayout.SHIFT;
        view.touches.handle(event(view, ACTION_DOWN, 1000, shift));
        view.touches.handle(event(view, ACTION_POINTER_DOWN, 1010, 0, 1, null, shift, "A"));
        view.touches.handle(event(view, ACTION_POINTER_UP, 1090, 0, 1, null, shift, "A"));
        view.touches.handle(event(view, ACTION_UP, 1091, shift));
        view.clock.advanceTo(1200);
        expect(view, shift, "A");
    }

    private static void existingHoldPrecedesLaterPointerDown() {
        KeyboardView view = new KeyboardView(81);
        view.touches.handle(event(view, ACTION_DOWN, 1000, "A"));
        view.touches.handle(event(view, ACTION_POINTER_DOWN, 1081, 0, 1, null, "A", "S"));
        assert view.touches.picker() != null;
        view.touches.handle(event(view, ACTION_POINTER_UP, 1090, 0, 1, null, "A", "S"));
        view.touches.handle(event(view, ACTION_UP, 1091, "A"));
        expect(view, "@");
    }

    private static MotionEvent event(KeyboardView view, int action, long time, String key) {
        return event(view, action, time, 0, 0, null, key);
    }

    private static MotionEvent event(KeyboardView view, int action, long time, int flags,
                                     int index, MotionEvent historical, String... codes) {
        int[] ids = new int[codes.length];
        float[] x = new float[codes.length];
        float[] y = new float[codes.length];
        for (int pointer = 0; pointer < codes.length; pointer++) {
            KeyboardLayout.Key key = KeyboardLayout.named(view.keys(), codes[pointer]);
            ids[pointer] = pointer;
            x[pointer] = (key.left + key.right) / 2;
            y[pointer] = key.row + 0.5f;
        }
        return new MotionEvent(action, flags, index, time, ids, x, y, historical);
    }

    private static void expect(KeyboardView view, String... expected) {
        assert view.actions.equals(Arrays.asList(expected)) : view.actions;
    }
}
