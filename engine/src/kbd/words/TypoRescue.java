package kbd.words;

import java.util.Collections;
import java.util.List;

/** Offers one conservative dictionary suggestion for a sequence of nearby typing errors. */
final class TypoRescue {
    private static final int MIN_NEIGHBOR_TRIPLE_LENGTH = 8;
    private static final int MIN_NEIGHBOR_TRIPLE_COUNT = 100;
    private static final int MIN_CONTEXT_LENGTH = 6;
    private static final int MIN_LENGTH_WITHOUT_CONTEXT = 7;
    private static final int MIN_THREE_EDIT_LENGTH = 9;
    private static final int MIN_THREE_EDIT_TARGET_LENGTH = 8;
    private static final int MIN_STANDALONE_THREE_EDIT_LENGTH = 10;
    private static final int MIN_COMMON_COUNT = 80;
    private static final int MIN_CONTEXT_COUNT = 60;
    private static final int MIN_THREE_EDIT_COUNT = 120;
    private static final int MIN_STANDALONE_THREE_EDIT_COUNT = 250;
    private static final int MAX_EXPECTED_WORDS = 8;
    private static final int PREFIX_LENGTH = 2;
    private static final int MAX_PREFIX_WORDS = 2_048;
    private static final int CONTEXT_MULTIPLIER = 4;
    private static final int WINNER_RATIO = 3;

    private TypoRescue() {}

    static String find(String source, WordLexicon lexicon, List<String> expected) {
        if (!WordLexicon.validPrefix(source) || source.length() < MIN_CONTEXT_LENGTH
                || lexicon.size() == 0 || lexicon.frequency(source) > 0) {
            return "";
        }

        List<String> context = expected == null ? Collections.emptyList()
                : expected.subList(0, Math.min(expected.size(), MAX_EXPECTED_WORDS));
        Ranking ranking = new Ranking(source);
        for (int index = 0; index < context.size(); index++) {
            String word = context.get(index);
            if (WordLexicon.validPrefix(word) && context.indexOf(word) == index) {
                ranking.consider(word, lexicon.frequency(word), true);
            }
        }
        if (source.length() >= MIN_LENGTH_WITHOUT_CONTEXT) {
            searchPrefix(source, lexicon, context, ranking);
        }
        // A tight geometric match can recover a mistyped prefix too. Never bypass a close contest.
        if (source.length() >= MIN_NEIGHBOR_TRIPLE_LENGTH && ranking.best.isEmpty() && !ranking.hasSimplerMatch) {
            NearbyWords.Result triple = NearbyWords.threeMisses(source, lexicon);
            if (triple != null && triple.count >= MIN_NEIGHBOR_TRIPLE_COUNT
                    && triple.count >= WINNER_RATIO * triple.runnerCount) return triple.word;
        }
        return ranking.result();
    }

    private static void searchPrefix(String source, WordLexicon lexicon, List<String> context, Ranking ranking) {
        String prefix = source.substring(0, PREFIX_LENGTH);
        int first = lexicon.lowerBound(prefix);
        int after = lexicon.prefixEnd(prefix);
        if (after - first > MAX_PREFIX_WORDS) return;

        for (int index = first; index < after; index++) {
            int count = lexicon.frequencyAt(index);
            int length = lexicon.lengthAt(index);
            if (count < MIN_COMMON_COUNT || length < MIN_CONTEXT_LENGTH
                    || Math.abs(source.length() - length) > 3) {
                continue;
            }
            String word = lexicon.wordAt(index);
            if (!context.contains(word)) ranking.consider(word, count, false);
        }
    }

    private static boolean anchored(String source, String word) {
        return sameStart(source, word) || sameEnd(source, word) || sharesThreeLetters(source, word);
    }

    private static boolean sameStart(String source, String word) {
        return source.regionMatches(0, word, 0, PREFIX_LENGTH);
    }

    private static boolean sameEnd(String source, String word) {
        return source.regionMatches(source.length() - PREFIX_LENGTH,
                word, word.length() - PREFIX_LENGTH, PREFIX_LENGTH);
    }

    private static boolean sharesThreeLetters(String source, String word) {
        final int runLength = 3;
        for (int left = 0; left <= source.length() - runLength; left++) {
            for (int right = 0; right <= word.length() - runLength; right++) {
                if (source.regionMatches(left, word, right, runLength)) return true;
            }
        }
        return false;
    }

    private enum Gap { NONE, EXTRA, MISSING }

    private static boolean within(String source, String word, int typed, int intended, int edits, Gap lastGap) {
        int sourceLeft = source.length() - typed;
        int targetLeft = word.length() - intended;
        if (Math.abs(sourceLeft - targetLeft) > edits) return false;
        while (typed < source.length() && intended < word.length()
                && source.charAt(typed) == word.charAt(intended)) {
            typed++;
            intended++;
            lastGap = Gap.NONE;
        }
        if (typed == source.length()) {
            return intended == word.length() || lastGap != Gap.EXTRA;
        }
        if (intended == word.length()) return lastGap != Gap.MISSING;
        if (edits == 0) return false;

        int remaining = edits - 1;
        if (KeyNeighbors.adjacent(source.charAt(typed), word.charAt(intended))
                && within(source, word, typed + 1, intended + 1, remaining, Gap.NONE)) {
            return true;
        }
        if (typed + 1 < source.length() && intended + 1 < word.length()
                && source.charAt(typed) == word.charAt(intended + 1)
                && source.charAt(typed + 1) == word.charAt(intended)
                && within(source, word, typed + 2, intended + 2, remaining, Gap.NONE)) {
            return true;
        }

        // An immediate insertion and deletion could disguise an arbitrary substitution.
        return lastGap != Gap.MISSING && within(source, word, typed + 1, intended, remaining, Gap.EXTRA)
                || lastGap != Gap.EXTRA && within(source, word, typed, intended + 1, remaining, Gap.MISSING);
    }

    private static final class Ranking {
        private final String source;
        private String best = "";
        private int bestScore;
        private int runnerScore;
        private int bestEdits = 3;
        private boolean hasSimplerMatch;

        Ranking(String source) {
            this.source = source;
        }

        void consider(String word, int count, boolean expected) {
            if (count < (expected ? MIN_CONTEXT_COUNT : MIN_COMMON_COUNT)
                    || word.length() < MIN_CONTEXT_LENGTH
                    || Math.abs(source.length() - word.length()) > 3
                    || (expected && !anchored(source, word))) {
                return;
            }
            if (within(source, word, 0, 0, 1, Gap.NONE)) {
                hasSimplerMatch = true;
                return;
            }
            int score = count * (expected ? CONTEXT_MULTIPLIER : 1);
            if (within(source, word, 0, 0, 2, Gap.NONE)) {
                record(word, score, 2);
            } else if (bestEdits == 3 && eligibleForThreeEdits(word, count, expected)
                    && within(source, word, 0, 0, 3, Gap.NONE)) {
                record(word, score, 3);
            }
        }

        private boolean eligibleForThreeEdits(String word, int count, boolean expected) {
            boolean standalone = count >= MIN_STANDALONE_THREE_EDIT_COUNT
                    && source.length() >= MIN_STANDALONE_THREE_EDIT_LENGTH
                    && word.length() >= MIN_STANDALONE_THREE_EDIT_LENGTH
                    && sameStart(source, word) && sameEnd(source, word);
            return standalone || (expected && count >= MIN_THREE_EDIT_COUNT
                    && source.length() >= MIN_THREE_EDIT_LENGTH
                    && word.length() >= MIN_THREE_EDIT_TARGET_LENGTH
                    && sharesThreeLetters(source, word));
        }

        private void record(String word, int score, int edits) {
            if (edits < bestEdits) {
                bestEdits = edits;
                bestScore = 0;
                runnerScore = 0;
            }
            if (score > bestScore) {
                runnerScore = bestScore;
                bestScore = score;
                best = word;
            } else {
                runnerScore = Math.max(runnerScore, score);
            }
        }

        String result() {
            return hasSimplerMatch || bestScore < WINNER_RATIO * runnerScore ? "" : best;
        }
    }
}
