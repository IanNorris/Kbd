package kbd.spatial;

/** Finds immediate, neighboring key replacements in normal typing. */
public final class RepairTracker {
    private static final long MAX_REPAIR_MILLIS = 850;
    private static final double MAX_NEARBY_DISTANCE = 0.50;
    private static final double MISS_WEIGHT = 0.20;
    private static final double RETRY_WEIGHT = 0.60;
    private Strike lastKey;
    private Strike erased;
    private long backspaceTime;

    public boolean tap(SpatialModel pending, String key, float x, float y, long timeMs) {
        if (!KeyLayout.onGrid(x, y)) {
            reset();
            return false;
        }
        if ("Backspace".equals(key)) {
            erased = lastKey != null && quick(lastKey.time, timeMs) ? lastKey : null;
            backspaceTime = timeMs;
            lastKey = null;
            return false;
        }
        KeyLayout.Key target = KeyLayout.key(key);
        if (target == null || "Shift".equals(key) || "?123".equals(key) || "Enter".equals(key)) {
            reset();
            return false;
        }

        boolean changed = false;
        if (erased != null && quick(backspaceTime, timeMs)
                && !erased.key.equals(key)
                && target.margin(erased.x, erased.y) >= -MAX_NEARBY_DISTANCE
                && target.margin(x, y) >= -MAX_NEARBY_DISTANCE) {
            int samples = pending.samples();
            pending.learn(key, erased.x, erased.y, MISS_WEIGHT);
            pending.learn(key, x, y, RETRY_WEIGHT);
            changed = pending.samples() != samples;
        }
        erased = null;
        lastKey = new Strike(key, x, y, timeMs);
        return changed;
    }

    public void reset() {
        lastKey = null;
        erased = null;
    }

    private static boolean quick(long from, long to) {
        return to >= from && to - from <= MAX_REPAIR_MILLIS;
    }

    private static final class Strike {
        final String key;
        final float x;
        final float y;
        final long time;

        Strike(String key, float x, float y, long time) {
            this.key = key;
            this.x = x;
            this.y = y;
            this.time = time;
        }
    }
}
