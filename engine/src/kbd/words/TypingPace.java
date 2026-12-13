package kbd.words;

/** Retains a count and a running estimate of the median gap within a typed word. */
final class TypingPace {
    static final int WARMUP_WORDS = 12;

    private static final int MIN_GAP_MS = 30;
    private static final int MAX_GAP_MS = 900;
    private static final int MICROS_PER_MILLI = 1000;
    private static final int INITIAL_WORDS = WARMUP_WORDS / 2;
    private static final int INITIAL_WEIGHT = 2;
    private static final int WARMUP_WEIGHT = 4;
    private static final int READY_WEIGHT = 8;
    private static final int INITIAL_DEVIATION_MULTIPLIER = 2;
    private static final int DEVIATION_DIVISOR = 2;
    private static final int DELIBERATE_PERCENT = 165;
    private static final int DELIBERATE_EXTRA_MS = 75;
    private static final int PERCENT_SCALE = 100;

    private int samples;
    // Fractional milliseconds keep small adjustments from rounding away when learning.
    private int gapUs;

    static boolean validGap(int gapMs) {
        return gapMs >= MIN_GAP_MS && gapMs <= MAX_GAP_MS;
    }

    synchronized void observe(int wordMedianMs) {
        if (!validGap(wordMedianMs)) return;
        int measuredUs = wordMedianMs * MICROS_PER_MILLI;
        if (samples == 0) {
            gapUs = measuredUs;
        } else {
            // Give the early estimate room to recover from an atypical first word.
            boolean initial = samples < INITIAL_WORDS;
            int limit = initial ? gapUs * INITIAL_DEVIATION_MULTIPLIER : gapUs / DEVIATION_DIVISOR;
            int weight = initial ? INITIAL_WEIGHT : samples < WARMUP_WORDS ? WARMUP_WEIGHT : READY_WEIGHT;
            // Clip isolated pauses while letting sustained changes move the estimate in either direction.
            int difference = Math.max(-limit, Math.min(limit, measuredUs - gapUs));
            gapUs += difference / weight;
        }
        if (samples < WARMUP_WORDS) samples++;
    }

    synchronized boolean deliberate(int wordMedianMs) {
        int typical = typicalGapMs();
        return typical > 0 && validGap(wordMedianMs)
                && wordMedianMs - typical >= DELIBERATE_EXTRA_MS
                && wordMedianMs * PERCENT_SCALE >= typical * DELIBERATE_PERCENT;
    }

    synchronized int typicalGapMs() {
        return samples < WARMUP_WORDS ? 0 : (gapUs + MICROS_PER_MILLI / 2) / MICROS_PER_MILLI;
    }

    synchronized int samples() {
        return samples;
    }

    synchronized void reset() {
        samples = 0;
        gapUs = 0;
    }

    synchronized void appendRecord(StringBuilder output, String tag) {
        if (samples > 0) output.append(tag).append('\t').append(samples).append('\t').append(gapUs).append('\n');
    }

    synchronized void restore(String countField, String gapField) {
        if (samples > 0) return;
        int count = Integer.parseInt(countField);
        int micros = Integer.parseInt(gapField);
        if (count > 0 && count <= WARMUP_WORDS && Integer.toString(count).equals(countField)
                && micros >= MIN_GAP_MS * MICROS_PER_MILLI && micros <= MAX_GAP_MS * MICROS_PER_MILLI
                && Integer.toString(micros).equals(gapField)) {
            samples = count;
            gapUs = micros;
        }
    }
}
