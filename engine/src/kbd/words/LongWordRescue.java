package kbd.words;

/** Suggests a long repair only when the surviving keys identify a clear dictionary match. */
final class LongWordRescue {
    private static final int MIN_SOURCE_LENGTH = 10;
    private static final int MIN_WINNER_COUNT = 60;
    private static final int MIN_SHARED_PAIRS = 2;
    private static final int MAX_ALIGNMENT_CELLS = 120_000;
    // Four neighboring center taps fit the budget at ten letters. Longer words can absorb more slips.
    private static final int MAX_COST_PER_LETTER = 28;
    private static final int MIN_LEAD_PER_LETTER = 4;

    private LongWordRescue() {}

    static String find(String source, WordLexicon lexicon, TouchWord touches) {
        int length = source.length();
        if (length < MIN_SOURCE_LENGTH) return "";
        int runnerLimit = MAX_COST_PER_LETTER + MIN_LEAD_PER_LETTER;
        // A length mismatch costs at least one gap per letter. Include plausible runners over the limit.
        int shortest = Math.max(RescueIndex.MIN_WORD_LENGTH, length - length * runnerLimit / KeyboardEditDistance.GAP_COST);
        int longest = Math.min(WordLexicon.MAX_WORD_LENGTH,
                length * KeyboardEditDistance.GAP_COST / (KeyboardEditDistance.GAP_COST - runnerLimit));
        int[] candidates = lexicon.rescueIndex.matching(source, shortest, longest);
        if (candidates.length < MIN_SHARED_PAIRS) return "";
        KeyboardEditDistance distance = new KeyboardEditDistance(source, touches, MAX_ALIGNMENT_CELLS);
        double best = Double.POSITIVE_INFINITY;
        double runner = Double.POSITIVE_INFINITY;
        String winner = "";
        int winnerCount = 0;
        for (int first = 0; first < candidates.length;) {
            int index = candidates[first];
            int after = first + 1;
            while (after < candidates.length && candidates[after] == index) after++;
            if (after - first >= MIN_SHARED_PAIRS) {
                String word = lexicon.wordAt(index);
                int size = Math.max(word.length(), length);
                double cost = distance.cost(word, runnerLimit * size) / (double) size;
                if (distance.exhausted()) return "";
                if (cost < best) {
                    runner = best;
                    best = cost;
                    winner = word;
                    winnerCount = lexicon.frequencyAt(index);
                } else {
                    runner = Math.min(runner, cost);
                }
            }
            first = after;
        }
        return winnerCount >= MIN_WINNER_COUNT && best <= MAX_COST_PER_LETTER
                && runner - best >= MIN_LEAD_PER_LETTER ? winner : "";
    }
}
