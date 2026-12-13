package kbd.keys;

/** Millisecond values that can be saved for the first hold on a key. */
public final class HoldDelay {
    public static final int DEVICE_DEFAULT_MS = 0;
    public static final int MIN_MS = 80;
    public static final int MAX_MS = 1000;
    public static final int QUICK_PRESET_MS = 170;

    private HoldDelay() {}

    public static boolean valid(int ms) {
        return ms == DEVICE_DEFAULT_MS || (ms >= MIN_MS && ms <= MAX_MS);
    }

    public static int effectiveMs(int customMs, int deviceMs) {
        return customMs >= MIN_MS && customMs <= MAX_MS ? customMs : deviceMs;
    }
}
