package kbd.keys;

import android.os.Handler;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;

final class KeyboardView {
    final Handler clock = new Handler();
    final List<String> actions = new ArrayList<>();
    final KeyboardTouches touches = new KeyboardTouches(this);
    final int delay;

    KeyboardView(int delay) {
        this.delay = delay;
    }

    static final class DisplayMetrics {
        final float density = 1f;
    }

    static final class Resources {
        DisplayMetrics getDisplayMetrics() { return new DisplayMetrics(); }
    }

    Handler getHandler() { return clock; }
    int holdDelayMs() { return delay; }
    int getWidth() { return 40 * KeyboardLayout.WIDTH; }
    int getHeight() { return 40 * KeyboardLayout.HEIGHT; }
    Resources getResources() { return new Resources(); }
    float logicalX(float x) { return x; }
    float logicalY(float y) { return y; }
    boolean training() { return false; }
    boolean shifted() { return false; }
    List<KeyboardLayout.Key> keys() { return KeyboardLayout.keys(KeyboardLayout.Mode.LETTERS, false); }

    KeyPress pressAt(float x, float y) {
        KeyboardLayout.Key key = KeyboardLayout.hit(keys(), x, y);
        return key == null ? null : new KeyPress(key, key.code, x, y);
    }

    void tap(KeyPress press, long time) { actions.add(press.code); }
    void pickerKey(String choice, KeyPress owner) { actions.add(choice); }
    void flick(KeyPress press) { actions.add(press.periodFlick()); }
    void moveCursor(int steps) { actions.add("cursor " + steps); }
    void openSettings() { actions.add("settings"); touches.cancel(); }
    void deleteWord() { actions.add("delete"); }
    void finishDelete() { actions.add("finish"); }
    void postDelayed(Runnable action, long delay) {
        clock.postAtTime(action, null, SystemClock.uptimeMillis() + delay);
    }
    void removeCallbacks(Runnable action) { clock.removeCallbacks(action); }
    void interruptPace() {}
    void invalidate() {}
    void gestureHaptic(int feedback) {}
    void performHapticFeedback(int feedback) {}
    void backspaceHaptic() {}
    void sound(KeyPress press) {}
}
