package kbd.words;

import java.util.Arrays;

/** Temporary timing for one uninterrupted word. Keeps no letters or surrounding text. */
final class WordPace {
    static final int UNKNOWN = 0;
    private static final int MIN_GAPS = 2;
    private final int[] gaps = new int[WordLexicon.MAX_WORD_LENGTH - 1];
    private int letters;
    private int gapCount;
    private long lastTap;
    private Edit pendingEdit;
    private int pendingMedian;

    void tap(String text, long time) {
        if (time < 0 || text.length() != 1 || !Character.isLetter(text.charAt(0))
                || letters > 0 && time <= lastTap) {
            clearWord();
            return;
        }
        if (letters > 0 && letters <= gaps.length) {
            long gap = time - lastTap;
            // Overlapping thumbs and pauses contribute no evidence of deliberate typing.
            if (gap <= Integer.MAX_VALUE && TypingPace.validGap((int) gap)) gaps[gapCount++] = (int) gap;
        }
        lastTap = time;
        letters++;
    }

    int median(String prefix) {
        if (letters != prefix.length() || gapCount < MIN_GAPS || !WordText.ordinaryAsciiCase(prefix)) {
            return UNKNOWN;
        }
        // The lower median needs a strict majority of slow intervals, even in a three-letter word.
        Arrays.sort(gaps, 0, gapCount);
        return gaps[(gapCount - 1) / 2];
    }

    void clearWord() {
        Arrays.fill(gaps, 0, gapCount, 0);
        letters = 0;
        gapCount = 0;
        lastTap = 0;
    }

    void stage(Edit edit, int median) {
        if (median == UNKNOWN) return;
        pendingEdit = edit;
        pendingMedian = median;
    }

    void confirm(Edit edit, TypingPace baseline) {
        if (pendingEdit == null || pendingEdit != edit) return;
        baseline.observe(pendingMedian);
        discardPending();
    }

    void discardPending() {
        pendingEdit = null;
        pendingMedian = UNKNOWN;
    }
}
