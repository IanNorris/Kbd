package kbd.keys;

final class KeyPress {
    private static final float TAP_DRIFT = 0.36f;
    private static final float CURSOR_SWIPE_DISTANCE = 0.42f;
    private static final float PERIOD_VERTICAL_FLICK_DP = 8f;
    private static final float PERIOD_HORIZONTAL_FLICK_DP = 14f;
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
    long holdAt = Long.MAX_VALUE;
    boolean holdPreview;
    long repeatInterval;
    Runnable repeatTimer;
    private String periodFlick;
    private boolean periodDrag;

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
        float dx = (lastX - x) * keyWidthDp;
        float dy = (lastY - y) * rowHeightDp;
        float horizontal = Math.abs(dx);
        float vertical = Math.abs(dy);
        float distance = Math.max(horizontal, vertical);
        moved |= distance >= PERIOD_VERTICAL_FLICK_DP;
        // A large diagonal that never settles on either axis should not type a period.
        periodDrag |= distance >= PERIOD_HORIZONTAL_FLICK_DP;
        // Keep the first qualifying direction when the thumb curls back before release.
        if (vertical >= PERIOD_VERTICAL_FLICK_DP && vertical >= horizontal * DIRECTION_RATIO) {
            periodFlick = dy > 0 ? KeyboardLayout.COMMA : "'";
        } else if (horizontal >= PERIOD_HORIZONTAL_FLICK_DP && horizontal >= vertical * DIRECTION_RATIO) {
            periodFlick = dx > 0 ? "?" : "!";
        }
        return periodFlick != null;
    }

    boolean movedFromPeriod(float keyWidthDp, float rowHeightDp) {
        return moved || Math.abs(lastX - x) * keyWidthDp >= PERIOD_VERTICAL_FLICK_DP
            || Math.abs(lastY - y) * rowHeightDp >= PERIOD_VERTICAL_FLICK_DP;
    }

    String periodFlick() {
        return periodFlick;
    }

    boolean periodDrag() {
        return periodDrag;
    }

    boolean movedControl() {
        return moved && physical != null
            && (KeyboardLayout.BACKSPACE.equals(physical.code)
                || KeyboardLayout.SPACE.equals(physical.code)
                || KeyboardLayout.MODE.equals(physical.code)
                || KeyboardLayout.SYMBOL_PAGE.equals(physical.code)
                || KeyboardLayout.SETTINGS.equals(physical.code));
    }

    private static boolean reserved(String key) {
        return KeyboardLayout.SPACE.equals(key) || KeyboardLayout.SHIFT.equals(key)
            || KeyboardLayout.BACKSPACE.equals(key) || KeyboardLayout.MODE.equals(key)
            || KeyboardLayout.SYMBOL_PAGE.equals(key)
            || KeyboardLayout.ENTER.equals(key) || KeyboardLayout.SETTINGS.equals(key);
    }

    int cursorSteps() {
        int steps = (int) ((lastX - cursorAnchor) / CURSOR_STEP);
        cursorAnchor += steps * CURSOR_STEP;
        return steps;
    }
}
