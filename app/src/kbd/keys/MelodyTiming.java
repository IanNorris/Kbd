package kbd.keys;

import java.util.ArrayDeque;

/** Schedules sound onsets in monotonic milliseconds. Only real letter taps shape the cadence. */
final class MelodyTiming {
    static final long NO_NOTE = Long.MAX_VALUE;
    private static final long NO_TAP = -1;
    private static final int RECENT_INTERVALS = 6;
    private static final long PHRASE_BREAK_MS = 650;
    private static final long DEFAULT_BEAT_MS = 160;
    private static final long FASTEST_BEAT_MS = 65;
    private static final long SLOWEST_BEAT_MS = 240;
    private static final long MIN_DELAY_MS = 12;
    private static final long MAX_DELAY_MS = 76;
    private static final long MIN_COMPLETION_INTERVAL_MS = 45;
    // A long completion can play on its own, bounded even when it contains a large pasted token.
    private static final int MAX_COMPLETION_NOTES = 12;

    private final ArrayDeque<Long> taps = new ArrayDeque<>();
    private final long[] recent = new long[RECENT_INTERVALS];
    private int intervalCount;
    private int intervalIndex;
    private long lastLetter = NO_TAP;
    private long lastPlayed = NO_TAP;
    private int completionNotes;
    private long completionEarliest;
    private long completionBeat;

    void tap(long time, boolean letter) {
        taps.addLast(time);
        // Fresh input takes over from pending virtual taps without skipping real inputs.
        completionNotes = 0;
        if (!letter) return;
        long gap = time - lastLetter;
        if (lastLetter == NO_TAP || gap > PHRASE_BREAK_MS) {
            intervalCount = 0;
            intervalIndex = 0;
        } else {
            recent[intervalIndex] = gap;
            intervalIndex = (intervalIndex + 1) % recent.length;
            intervalCount = Math.min(intervalCount + 1, recent.length);
        }
        lastLetter = time;
    }

    void complete(long time, int count) {
        if (count <= 0) return;
        completionBeat = beatAt(time);
        completionEarliest = time + MIN_DELAY_MS;
        completionNotes = Math.min(count, MAX_COMPLETION_NOTES);
    }

    long nextAt(int lastUnits) {
        if (taps.isEmpty()) {
            if (completionNotes == 0) return NO_NOTE;
            if (lastPlayed == NO_TAP) return completionEarliest;
            // Virtual notes can follow the score without the latency limit of a real tap.
            long interval = Math.max(MIN_COMPLETION_INTERVAL_MS,
                completionBeat * lastUnits / ClassicMelodies.UNITS_PER_BEAT);
            return Math.max(completionEarliest, lastPlayed + interval);
        }
        long tap = taps.getFirst();
        long preferred = lastPlayed + beatAt(tap) * lastUnits / ClassicMelodies.UNITS_PER_BEAT;
        if (lastPlayed == NO_TAP) preferred = tap;
        // Follow the score when it fits in a short audio buffer, including at burst boundaries.
        return Math.max(tap + MIN_DELAY_MS, Math.min(preferred, tap + MAX_DELAY_MS));
    }

    void consumed(long time, boolean played) {
        if (!taps.isEmpty()) taps.removeFirst();
        else {
            completionNotes--;
            completionEarliest = time + MIN_COMPLETION_INTERVAL_MS;
        }
        if (played) lastPlayed = time;
    }

    void clear() {
        taps.clear();
        completionNotes = 0;
        intervalCount = 0;
        intervalIndex = 0;
        lastLetter = NO_TAP;
        lastPlayed = NO_TAP;
    }

    private long beatAt(long time) {
        if (intervalCount == 0 || time - lastLetter > PHRASE_BREAK_MS) return DEFAULT_BEAT_MS;
        long sum = 0;
        for (int index = 0; index < intervalCount; index++) sum += recent[index];
        return Math.max(FASTEST_BEAT_MS, Math.min(sum / intervalCount, SLOWEST_BEAT_MS));
    }
}
