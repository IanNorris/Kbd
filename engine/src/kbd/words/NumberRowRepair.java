package kbd.words;

import kbd.spatial.KeyLayout;

/** Ranks dictionary spellings for a single number-row mis-hit. */
final class NumberRowRepair {
    private static final int MIN_LENGTH = 6;
    private static final int FIXED_LEADING_LETTERS = 2;
    private static final int MAX_LETTER_MISSES = 2;
    private static final int MIN_OFFER_FREQUENCY = 8;
    private static final int OFFER_RATIO = 2;
    private static final int MIN_AUTOMATIC_FREQUENCY = 64;
    private static final int AUTOMATIC_RATIO = 5;
    // Cap the work of a Space press, even with a larger or skewed dictionary.
    private static final int MAX_BUCKET_WORDS = 2_048;
    private static final String[] LEETSPEAK = {"o", "il", "z", "e", "a", "s", "g", "t", "b", "g"};

    private NumberRowRepair() {}

    static Result find(String prefix, WordLexicon lexicon) {
        if (prefix == null || prefix.length() < MIN_LENGTH
                || prefix.length() > WordLexicon.MAX_WORD_LENGTH || lexicon.size() == 0) {
            return null;
        }
        char[] source = prefix.toCharArray();
        int digit = normalize(source);
        if (digit < 0) return null;

        int fixed = digit == FIXED_LEADING_LETTERS ? FIXED_LEADING_LETTERS + 1 : FIXED_LEADING_LETTERS;
        String bucket = new String(source, 0, fixed);
        int start = lexicon.lowerBound(bucket);
        int end = lexicon.prefixEnd(bucket);
        if (end - start > MAX_BUCKET_WORDS) return null;

        Ranking ranking = new Ranking();
        for (int index = start; index < end; index++) {
            if (lexicon.lengthAt(index) != source.length) continue;
            String word = lexicon.wordAt(index);
            int misses = letterMisses(source, word, fixed, digit);
            if (misses >= 0) {
                ranking.consider(word, lexicon.frequencyAt(index), misses);
            }
        }
        Result result = ranking.result();
        if (result != null && result.automatic && hasLeetspeakReading(prefix.charAt(digit), source, digit, lexicon)) {
            return new Result(result.word, false);
        }
        return result;
    }

    private static int normalize(char[] source) {
        int digit = -1;
        for (int index = 0; index < source.length; index++) {
            char key = source[index];
            if (key >= 'a' && key <= 'z') continue;
            if (index == 0 && key >= 'A' && key <= 'Z') {
                source[index] = Character.toLowerCase(key);
            } else if (key >= '0' && key <= '9' && digit < 0
                    && index >= FIXED_LEADING_LETTERS && index < source.length - 1) {
                digit = index;
                source[index] = below(key);
            } else {
                return -1;
            }
        }
        return digit >= 0 && source[digit] != 0 ? digit : -1;
    }

    private static char below(char digit) {
        KeyLayout.Key key = KeyLayout.key(String.valueOf(digit));
        for (KeyLayout.Key candidate : KeyLayout.keys()) {
            char name = candidate.name.charAt(0);
            if (candidate.top == key.top + 1 && candidate.centerX() == key.centerX()
                    && candidate.name.length() == 1 && name >= 'A' && name <= 'Z') {
                return Character.toLowerCase(name);
            }
        }
        return 0;
    }

    private static int letterMisses(char[] source, String word, int fixed, int digit) {
        int misses = 0;
        for (int index = fixed; index < source.length; index++) {
            char actual = word.charAt(index);
            if (actual == source[index]) continue;
            if (index == digit || !KeyNeighbors.adjacent(source[index], actual)) return -1;
            misses++;
            if (misses > MAX_LETTER_MISSES) return -1;
        }
        return misses;
    }

    private static boolean hasLeetspeakReading(char digit, char[] source, int offset, WordLexicon lexicon) {
        String equivalents = LEETSPEAK[digit - '0'];
        for (int index = 0; index < equivalents.length(); index++) {
            source[offset] = equivalents.charAt(index);
            if (lexicon.frequency(new String(source)) > 0) return true;
        }
        return false;
    }

    static final class Result {
        final String word;
        final boolean automatic;

        private Result(String word, boolean automatic) {
            this.word = word;
            this.automatic = automatic;
        }
    }

    private static final class Ranking {
        String bestWord;
        int bestCount;
        int runnerCount;
        boolean hasDigitOnlyReading;

        void consider(String word, int count, int misses) {
            if (misses == 0) hasDigitOnlyReading = true;
            if (count > bestCount) {
                runnerCount = bestCount;
                bestWord = word;
                bestCount = count;
            } else {
                runnerCount = Math.max(runnerCount, count);
            }
        }

        Result result() {
            if (bestCount < MIN_OFFER_FREQUENCY || bestCount < OFFER_RATIO * runnerCount) {
                return null;
            }
            // A word obtained by changing only the digit may be intentional leetspeak.
            boolean automatic = !hasDigitOnlyReading && bestCount >= MIN_AUTOMATIC_FREQUENCY
                    && bestCount >= AUTOMATIC_RATIO * runnerCount;
            return new Result(bestWord, automatic);
        }
    }
}
