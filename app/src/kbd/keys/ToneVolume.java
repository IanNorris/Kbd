package kbd.keys;

/** Local gain for every Kbd sound style. Android retains control of the output stream. */
public final class ToneVolume {
    public static final int MAX_PERCENT = 100;
    public static final int DEFAULT_PERCENT = MAX_PERCENT;

    private ToneVolume() {}

    public static boolean valid(int percent) {
        return percent >= 0 && percent <= MAX_PERCENT;
    }

    static float gain(int percent) {
        if (!valid(percent)) return 0f;
        // More slider travel at low amplitudes makes quiet typing levels easier to tune.
        float fraction = percent / (float) MAX_PERCENT;
        return fraction * fraction;
    }
}
