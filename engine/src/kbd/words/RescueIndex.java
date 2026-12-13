package kbd.words;

import java.util.Arrays;

/** Packed postings for exact letter pairs anywhere in a potential repair. */
final class RescueIndex {
    static final int MIN_WORD_LENGTH = 9;
    private static final int MIN_INDEX_COUNT = Spelling.COMMON_COUNT;
    private static final int LETTERS = 26;
    private static final int PAIRS = LETTERS * LETTERS;
    private static final int BUCKETS = (WordLexicon.MAX_WORD_LENGTH - MIN_WORD_LENGTH + 1) * PAIRS;
    // A pair can survive a single intervening typo even when adjacent letters do not match.
    private static final int MAX_PAIR_SPAN = 2;
    private static final int MAX_INDEX_POSTINGS = 1_000_000;
    private static final int MAX_QUERY_POSTINGS = 16_384;
    private static final RescueIndex EMPTY = new RescueIndex(new int[0], new int[0]);
    private static final int[] NO_MATCHES = new int[0];

    private final int[] starts;
    private final int[] postings;

    private RescueIndex(int[] starts, int[] postings) {
        this.starts = starts;
        this.postings = postings;
    }

    static RescueIndex build(WordLexicon lexicon) {
        if (lexicon.size() == 0) return EMPTY;
        int[] starts = new int[BUCKETS + 1];
        int total = index(lexicon, starts, null);
        if (total <= 0) return EMPTY;
        for (int bucket = 1; bucket < starts.length; bucket++) starts[bucket] += starts[bucket - 1];
        int[] postings = new int[total];
        index(lexicon, starts.clone(), postings);
        return new RescueIndex(starts, postings);
    }

    private static int index(WordLexicon lexicon, int[] positions, int[] postings) {
        int[] seen = new int[PAIRS];
        int total = 0;
        for (int word = 0; word < lexicon.size(); word++) {
            int length = lexicon.lengthAt(word);
            if (length < MIN_WORD_LENGTH || lexicon.frequencyAt(word) < MIN_INDEX_COUNT) continue;
            for (int left = 0; left < length; left++) {
                int end = Math.min(length, left + MAX_PAIR_SPAN + 1);
                for (int right = left + 1; right < end; right++) {
                    int pair = pair(lexicon.letterAt(word, left), lexicon.letterAt(word, right));
                    if (seen[pair] == word + 1) continue;
                    seen[pair] = word + 1;
                    int bucket = bucket(length, pair);
                    if (postings == null) positions[bucket + 1]++;
                    else postings[positions[bucket]++] = word;
                    if (++total > MAX_INDEX_POSTINGS) return -1;
                }
            }
        }
        return total;
    }

    /** Returns one entry index per matching letter pair, with equal entry indexes grouped. */
    int[] matching(String source, int shortest, int longest) {
        if (postings.length == 0) return NO_MATCHES;
        int[] pairs = new int[source.length() * MAX_PAIR_SPAN];
        boolean[] seen = new boolean[PAIRS];
        int pairCount = 0;
        for (int left = 0; left < source.length(); left++) {
            int end = Math.min(source.length(), left + MAX_PAIR_SPAN + 1);
            for (int right = left + 1; right < end; right++) {
                int pair = pair(source.charAt(left), source.charAt(right));
                if (seen[pair]) continue;
                seen[pair] = true;
                pairs[pairCount++] = pair;
            }
        }
        int total = 0;
        for (int length = shortest; length <= longest; length++) {
            for (int index = 0; index < pairCount; index++) {
                int bucket = bucket(length, pairs[index]);
                total += starts[bucket + 1] - starts[bucket];
                // A partial lookup could hide a close alternative.
                if (total > MAX_QUERY_POSTINGS) return NO_MATCHES;
            }
        }
        int[] result = new int[total];
        int next = 0;
        for (int length = shortest; length <= longest; length++) {
            for (int index = 0; index < pairCount; index++) {
                int bucket = bucket(length, pairs[index]);
                int size = starts[bucket + 1] - starts[bucket];
                System.arraycopy(postings, starts[bucket], result, next, size);
                next += size;
            }
        }
        Arrays.sort(result);
        return result;
    }

    private static int pair(char left, char right) {
        return (left - 'a') * LETTERS + right - 'a';
    }

    private static int bucket(int length, int pair) {
        return (length - MIN_WORD_LENGTH) * PAIRS + pair;
    }
}
