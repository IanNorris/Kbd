package android.view;

public final class MotionEvent {
    public static final int ACTION_DOWN = 0;
    public static final int ACTION_UP = 1;
    public static final int ACTION_MOVE = 2;
    public static final int ACTION_CANCEL = 3;
    public static final int ACTION_POINTER_DOWN = 5;
    public static final int ACTION_POINTER_UP = 6;
    public static final int FLAG_CANCELED = 32;

    private final int action;
    private final int flags;
    private final int index;
    private final long time;
    private final int[] pointers;
    private final float[] x;
    private final float[] y;
    private final MotionEvent historical;

    public MotionEvent(int action, int flags, int index, long time, int[] pointers,
                       float[] x, float[] y, MotionEvent historical) {
        this.action = action;
        this.flags = flags;
        this.index = index;
        this.time = time;
        this.pointers = pointers;
        this.x = x;
        this.y = y;
        this.historical = historical;
    }

    public int getActionMasked() { return action; }
    public int getActionIndex() { return index; }
    public int getFlags() { return flags; }
    public int getPointerCount() { return pointers.length; }
    public int getPointerId(int pointer) { return pointers[pointer]; }
    public float getX(int pointer) { return x[pointer]; }
    public float getY(int pointer) { return y[pointer]; }
    public long getEventTime() { return time; }
    public int getHistorySize() { return historical == null ? 0 : 1; }
    public long getHistoricalEventTime(int sample) { return historical.getEventTime(); }
    public float getHistoricalX(int pointer, int sample) { return historical.getX(pointer); }
    public float getHistoricalY(int pointer, int sample) { return historical.getY(pointer); }
}
