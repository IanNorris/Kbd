package kbd.words;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/** Provides the same bounded synthetic cases to each editor build under comparison. */
public final class RescueCases {
    public static final int MIN_LENGTH = 7;
    public static final int MAX_LENGTH = 12;
    public static final int FREQUENCY_FLOOR = 100;
    public static final int MAX_PER_LENGTH = 256;
    private static final int CONTROL_ATTEMPTS_PER_WORD = 16;
    private static final int INITIAL_SUBSTITUTIONS = 3;
    private static final int LONG_WORD_LENGTH = 10;
    private static final long HASH_SEED = 0xcbf29ce484222325L;
    private static final long HASH_MULTIPLIER = 0x100000001b3L;
    private static final String CONSONANTS = "bcdfghjklmnprstvwxyz";
    private static final String VOWELS = "aeiou";
    private static final Comparator<Sample> BY_RANK =
            Comparator.comparingLong((Sample word) -> word.rank).thenComparing(word -> word.text);

    public enum Kind {
        TWO_NEIGHBORS("Two neighboring substitutions"),
        THREE_NEIGHBORS("Three neighboring substitutions"),
        FOUR_NEIGHBORS("Four neighboring substitutions on long words"),
        FIVE_NEIGHBORS("Five neighboring substitutions on long words"),
        DELETION_AND_NEIGHBOR("Deletion and neighboring substitution"),
        UNTOUCHED_UNKNOWN("Untouched out-of-lexicon controls");

        public final String label;

        Kind(String label) { this.label = label; }
    }

    @FunctionalInterface
    public interface Visitor {
        void visit(Kind kind, String intended, String typed);
    }

    private RescueCases() {}

    public static void each(WordLexicon words, int perLength, Visitor visitor) {
        if (perLength < 1 || perLength > MAX_PER_LENGTH) {
            throw new IllegalArgumentException("Sample size must be 1–" + MAX_PER_LENGTH);
        }
        List<TreeSet<Sample>> buckets = sample(words, perLength);
        for (int length = MIN_LENGTH; length <= MAX_LENGTH; length++) {
            for (Sample word : buckets.get(length - MIN_LENGTH)) corrupt(word, visitor);
            controls(words, length, perLength, visitor);
        }
    }

    private static List<TreeSet<Sample>> sample(WordLexicon words, int perLength) {
        List<TreeSet<Sample>> buckets = new ArrayList<>();
        for (int length = MIN_LENGTH; length <= MAX_LENGTH; length++) {
            buckets.add(new TreeSet<>(BY_RANK));
        }
        for (int position = 0; position < words.size(); position++) {
            int length = words.lengthAt(position);
            if (length < MIN_LENGTH || length > MAX_LENGTH
                    || words.frequencyAt(position) <= FREQUENCY_FLOOR) continue;
            TreeSet<Sample> bucket = buckets.get(length - MIN_LENGTH);
            Sample word = new Sample(words.wordAt(position));
            if (bucket.size() < perLength || BY_RANK.compare(word, bucket.last()) < 0) {
                bucket.add(word);
                if (bucket.size() > perLength) bucket.pollLast();
            }
        }
        return buckets;
    }

    private static void corrupt(Sample word, Visitor visitor) {
        Random random = new Random(word.rank);
        int[] positions = positions(word.text.length(), random);
        char[] corrupted = word.text.toCharArray();
        replace(corrupted, positions[0], random);
        replace(corrupted, positions[1], random);
        visitor.visit(Kind.TWO_NEIGHBORS, word.text, new String(corrupted));
        replace(corrupted, positions[2], random);
        visitor.visit(Kind.THREE_NEIGHBORS, word.text, new String(corrupted));

        if (corrupted.length >= LONG_WORD_LENGTH) {
            char[] longer = corrupted.clone();
            // Draw additional positions separately to preserve the original benchmark cases.
            shuffle(positions, INITIAL_SUBSTITUTIONS, random);
            replace(longer, positions[3], random);
            visitor.visit(Kind.FOUR_NEIGHBORS, word.text, new String(longer));
            shuffle(positions, INITIAL_SUBSTITUTIONS + 1, random);
            replace(longer, positions[4], random);
            visitor.visit(Kind.FIVE_NEIGHBORS, word.text, new String(longer));
        }
        corrupted[positions[2]] = word.text.charAt(positions[2]);
        // Deleting the first edited position leaves exactly one substitution in the surviving letters.
        visitor.visit(Kind.DELETION_AND_NEIGHBOR, word.text,
                new StringBuilder(new String(corrupted)).deleteCharAt(positions[0]).toString());
    }

    private static int[] positions(int length, Random random) {
        int[] positions = new int[length];
        for (int position = 0; position < length; position++) positions[position] = position;
        // Partially shuffle to choose three distinct positions, including either end.
        for (int use = 0; use < INITIAL_SUBSTITUTIONS; use++) shuffle(positions, use, random);
        return positions;
    }

    private static void shuffle(int[] positions, int use, Random random) {
        int selected = use + random.nextInt(positions.length - use);
        int position = positions[use];
        positions[use] = positions[selected];
        positions[selected] = position;
    }

    private static void replace(char[] word, int position, Random random) {
        String neighbors = KeyNeighbors.letters(word[position]);
        word[position] = neighbors.charAt(random.nextInt(neighbors.length()));
    }

    private static void controls(WordLexicon words, int length, int limit, Visitor visitor) {
        Random random = new Random(HASH_SEED ^ length);
        Set<String> seen = new HashSet<>();
        for (int attempt = 0; attempt < CONTROL_ATTEMPTS_PER_WORD * limit && seen.size() < limit; attempt++) {
            StringBuilder control = new StringBuilder(length);
            for (int step = 0; step < length; step++) {
                String letters = step % 2 == 0 ? CONSONANTS : VOWELS;
                control.append(letters.charAt(random.nextInt(letters.length())));
            }
            String text = control.toString();
            if (words.frequency(text) == 0 && seen.add(text)) {
                visitor.visit(Kind.UNTOUCHED_UNKNOWN, text, text);
            }
        }
    }

    private static final class Sample {
        final String text;
        final long rank;

        Sample(String text) {
            this.text = text;
            long hash = HASH_SEED;
            for (int index = 0; index < text.length(); index++) {
                hash = (hash ^ text.charAt(index)) * HASH_MULTIPLIER;
            }
            rank = hash ^ (hash >>> 32);
        }
    }
}
