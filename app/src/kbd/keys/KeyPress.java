package kbd.keys;

final class KeyPress {
    private static final float TAP_DRIFT = 0.36f;
    private static final float CURSOR_SWIPE_DISTANCE = 0.42f;
    private static final float PERIOD_FLICK_DP = 8f;
    private static final float PERIOD_SIDEWAYS_DP = 14f;
    private static final float DIRECTION_RATIO = 1.15f;
    private static final float CURSOR_STEP = 0.29f;

    final KeyboardLayout.Key physical;
    final String code;
    final float x;
    final float y;
    KeyPress earlierShift;
    float lastX;
    float lastY;
    boolean moved;
    boolean used;
    boolean deleting;
    boolean cursor;
    float cursorAnchor;
    long repeatInterval;
    Runnable timer;
    private String periodFlick;
    private boolean periodSideways;

    KeyPress(KeyboardLayout.Key physical, String code, float x, float y) {
        this.physical = physical;
        this.code = code;
        this.x = x;
        this.y = y;
        lastX = x;
        lastY = y;
        cursorAnchor = x;
    }

    void move(float x, float y) {
        lastX = x;
        lastY = y;
        moved |= Math.abs(x - this.x) >= TAP_DRIFT || Math.abs(y - this.y) >= TAP_DRIFT;
    }

    boolean horizontalSwipe() {
        float dx = Math.abs(lastX - x);
        return dx >= CURSOR_SWIPE_DISTANCE && dx >= Math.abs(lastY - y) * DIRECTION_RATIO;
    }

    boolean periodOrigin() {
        String drawn = physical == null ? null : physical.code;
        return KeyboardLayout.PERIOD.equals(drawn)
            || (KeyboardLayout.PERIOD.equals(code) && !reserved(drawn));
    }

    boolean detectPeriodFlick(float keyWidthDp, float rowHeightDp) {
        if (used || periodFlick != null) return false;
        float dx = Math.abs(lastX - x) * keyWidthDp;
        float dy = (lastY - y) * rowHeightDp;
        moved |= Math.max(dx, Math.abs(dy)) >= PERIOD_FLICK_DP;
        periodSideways |= dx >= PERIOD_SIDEWAYS_DP && dx >= Math.abs(dy) * DIRECTION_RATIO;
        if (Math.abs(dy) < PERIOD_FLICK_DP || Math.abs(dy) < dx * DIRECTION_RATIO) return false;
        // Keep the first qualifying direction when the thumb curls back before release.
        periodFlick = dy > 0 ? KeyboardLayout.COMMA : "'";
        return true;
    }

    String periodFlick() {
        return periodFlick;
    }

    boolean periodSideways() {
        return periodSideways;
    }

    boolean movedControl() {
        return moved && physical != null
            && (KeyboardLayout.BACKSPACE.equals(physical.code)
                || KeyboardLayout.SPACE.equals(physical.code));
    }

    private static boolean reserved(String key) {
        return KeyboardLayout.SPACE.equals(key) || KeyboardLayout.SHIFT.equals(key)
            || KeyboardLayout.BACKSPACE.equals(key) || KeyboardLayout.MODE.equals(key)
            || KeyboardLayout.ENTER.equals(key);
    }

    int cursorSteps() {
        int steps = (int) ((lastX - cursorAnchor) / CURSOR_STEP);
        cursorAnchor += steps * CURSOR_STEP;
        return steps;
    }
}
