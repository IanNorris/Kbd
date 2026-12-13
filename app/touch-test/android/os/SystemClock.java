package android.os;

public final class SystemClock {
    static long time;

    public static long uptimeMillis() {
        return time;
    }
}
