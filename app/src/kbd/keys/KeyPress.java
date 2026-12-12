package kbd.keys;

final class KeyPress {
    private static final float TAP_DRIFT = 0.36f;
    private static final float FLICK_DISTANCE = 0.42f;
    private static final float DIRECTION_RATIO = 1.15f;
    private static final float CURSOR_STEP = 0.29f;

    final KeyboardLayout.Key physical;
    final String code;
    final float x;
    final float y;
    float lastX;
    float lastY;
    boolean moved;
    boolean used;
    boolean deleting;
    boolean cursor;
    float cursorAnchor;
    long repeatInterval;
    Runnable timer;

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
        return dx >= FLICK_DISTANCE && dx >= Math.abs(lastY - y) * DIRECTION_RATIO;
    }

    String periodAction() {
        float dy = lastY - y;
        if (Math.abs(dy) >= FLICK_DISTANCE && Math.abs(dy) >= Math.abs(lastX - x) * DIRECTION_RATIO) {
            return dy > 0 ? "," : "'";
        }
        return moved ? null : KeyboardLayout.PERIOD;
    }

    int cursorSteps() {
        int steps = (int) ((lastX - cursorAnchor) / CURSOR_STEP);
        cursorAnchor += steps * CURSOR_STEP;
        return steps;
    }
}
