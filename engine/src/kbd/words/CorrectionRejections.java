package kbd.words;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/** Keeps only the rejected source and proposed spelling, without their surrounding text. */
final class CorrectionRejections {
    private static final int MAX_PAIRS = 512;
    private static final int TAP_ONLY_COUNT = 2;
    // Automatic and tap repair pairs are prose. Exclude mixed-case identifiers and numeric tokens.
    private static final Pattern PROSE_WORD = Pattern.compile("[A-Za-z][a-z]*(?:['’][a-z]+)*");
    private final Map<Pair, Integer> counts = new LinkedHashMap<>();

    void record(String original, String correction) {
        Pair pair = pair(original, correction);
        if (pair == null) return;
        set(pair, Math.min(TAP_ONLY_COUNT, counts.getOrDefault(pair, 0) + 1));
    }

    void restore(String original, String correction, int count) {
        Pair pair = pair(original, correction);
        if (pair != null && count > 0 && count <= TAP_ONLY_COUNT) set(pair, count);
    }

    private void set(Pair pair, int count) {
        counts.remove(pair);
        counts.put(pair, count);
        if (counts.size() > MAX_PAIRS) counts.remove(counts.keySet().iterator().next());
    }

    boolean tapOnly(String original, String correction) {
        return counts.getOrDefault(new Pair(WordText.fold(original), WordText.fold(correction)), 0)
                >= TAP_ONLY_COUNT;
    }

    boolean forget(String folded) {
        return counts.keySet().removeIf(pair -> pair.original.equals(folded) || pair.correction.equals(folded));
    }

    int size() {
        return counts.size();
    }

    void clear() {
        counts.clear();
    }

    void forEach(Encoder encode) {
        counts.forEach((pair, count) -> encode.write(pair.original, pair.correction, count));
    }

    private static Pair pair(String original, String correction) {
        if (!proseWord(original) || !proseWord(correction)) return null;
        String source = WordText.fold(original);
        String target = WordText.fold(correction);
        return source.equals(target) ? null : new Pair(source, target);
    }

    private static boolean proseWord(String word) {
        return word != null && WordText.learnable(word) && PROSE_WORD.matcher(word).matches();
    }

    interface Encoder {
        void write(String original, String correction, int count);
    }

    private static final class Pair {
        private final String original;
        private final String correction;

        Pair(String original, String correction) {
            this.original = original;
            this.correction = correction;
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof Pair)) return false;
            Pair pair = (Pair) other;
            return original.equals(pair.original) && correction.equals(pair.correction);
        }

        @Override public int hashCode() {
            return Objects.hash(original, correction);
        }
    }
}
