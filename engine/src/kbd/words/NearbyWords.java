package kbd.words;

import java.nio.CharBuffer;

/** Searches equal-length dictionary words for neighboring-key substitutions. */
final class NearbyWords {
    // Bound work per key even for very long words with many shared prefixes.
    private static final int MAX_LOOKUPS = 2_048;

    private NearbyWords() {}

    static Result find(String source, WordLexicon lexicon, boolean allowTwo) {
        if (!WordLexicon.validPrefix(source) || source.length() < Spelling.MIN_AUTOMATIC_LENGTH || lexicon.size() == 0) {
            return null;
        }
        Search search = new Search(source, lexicon);
        Result single = search.find(1);
        if (!allowTwo || (single != null && single.count >= Spelling.COMMON_COUNT)) return single;

        Result doubleChange = search.find(2);
        if (single == null) return doubleChange;
        if (doubleChange == null || single.count >= doubleChange.count) return single;
        return new Result(doubleChange.word, doubleChange.count,
                Math.max(doubleChange.runnerCount, single.count), doubleChange.changes);
    }

    static Result threeMisses(String source, WordLexicon lexicon) {
        if (!WordLexicon.validPrefix(source) || source.length() < Spelling.MIN_AUTOMATIC_LENGTH) return null;
        return new Search(source, lexicon).find(3);
    }

    static final class Result {
        final String word;
        final int count;
        final int runnerCount;
        final int changes;

        private Result(String word, int count, int runnerCount, int changes) {
            this.word = word;
            this.count = count;
            this.runnerCount = runnerCount;
            this.changes = changes;
        }
    }

    private static final class Search {
        private final char[] letters;
        private final CharBuffer query;
        private final WordLexicon lexicon;
        private int lookupsLeft = MAX_LOOKUPS;
        private boolean exhausted;
        private String bestWord;
        private int bestCount;
        private int runnerCount;

        Search(String source, WordLexicon lexicon) {
            letters = source.toCharArray();
            query = CharBuffer.wrap(letters);
            this.lexicon = lexicon;
        }

        Result find(int changes) {
            bestWord = null;
            bestCount = 0;
            runnerCount = 0;
            visit(0, changes);
            // A partial search cannot establish the strength of the runner-up.
            return exhausted || bestWord == null ? null
                    : new Result(bestWord, bestCount, runnerCount, changes);
        }

        private void visit(int offset, int changes) {
            if (exhausted) return;
            if (changes == 0) {
                considerWord();
                return;
            }
            char original = letters[offset];
            continueFrom(offset + 1, changes);
            String neighbors = KeyNeighbors.letters(original);
            for (int index = 0; index < neighbors.length() && !exhausted; index++) {
                letters[offset] = neighbors.charAt(index);
                continueFrom(offset + 1, changes - 1);
            }
            letters[offset] = original;
        }

        private void continueFrom(int prefixLength, int changes) {
            if (letters.length - prefixLength < changes) return;
            // Once all substitutions are made, the untouched suffix needs one exact lookup.
            query.limit(prefixLength);
            if (changes == 0 || (takeLookup() && lexicon.hasPrefix(query))) {
                visit(prefixLength, changes);
            }
        }

        private void considerWord() {
            if (!takeLookup()) return;
            query.limit(letters.length);
            int count = lexicon.frequencyOf(query);
            if (count == 0) return;
            String word = query.toString();
            if (count > bestCount) {
                runnerCount = bestCount;
                bestWord = word;
                bestCount = count;
            } else {
                runnerCount = Math.max(runnerCount, count);
                if (count == bestCount && word.compareTo(bestWord) < 0) bestWord = word;
            }
        }

        private boolean takeLookup() {
            if (lookupsLeft == 0) {
                exhausted = true;
                return false;
            }
            lookupsLeft--;
            return true;
        }
    }
}
