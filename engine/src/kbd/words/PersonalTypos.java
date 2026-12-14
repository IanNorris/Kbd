package kbd.words;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** A bounded history of independently demonstrated manual spelling repairs. */
final class PersonalTypos {
    private static final int MAX_PAIRS = 256;
    private static final int MIN_WORD_LENGTH = 3;
    private static final int MIN_OBSERVATIONS = 3;
    private static final int MAX_OBSERVATIONS = 10_000;
    private final Map<String, Map<String, Integer>> observations = new LinkedHashMap<>();
    private int pairs;

    static boolean validPair(String original, String replacement) {
        if (!word(original) || !word(replacement)) return false;
        String source = WordText.fold(original);
        String target = WordText.fold(replacement);
        // A strict extension could be a word the user had paused before finishing.
        if (target.startsWith(source) || Math.abs(source.length() - target.length()) > 1) return false;
        int mismatch = 0;
        int limit = Math.min(source.length(), target.length());
        while (mismatch < limit && source.charAt(mismatch) == target.charAt(mismatch)) mismatch++;
        if (source.length() > target.length()) return sameSuffix(source, mismatch + 1, target, mismatch);
        if (target.length() > source.length()) return sameSuffix(source, mismatch, target, mismatch + 1);
        if (KeyNeighbors.adjacent(source.charAt(mismatch), target.charAt(mismatch))
                && sameSuffix(source, mismatch + 1, target, mismatch + 1)) return true;
        int next = mismatch + 1;
        return next < limit && source.charAt(mismatch) == target.charAt(next)
                && source.charAt(next) == target.charAt(mismatch)
                && sameSuffix(source, next + 1, target, next + 1);
    }

    private static boolean word(String word) {
        return WordText.ordinaryAsciiCase(word) && word.length() >= MIN_WORD_LENGTH;
    }

    private static boolean sameSuffix(String source, int start, String target, int targetStart) {
        return source.regionMatches(start, target, targetStart, source.length() - start);
    }

    boolean record(String original, String replacement) {
        if (!validPair(original, replacement)) return false;
        String source = WordText.fold(original);
        String target = WordText.fold(replacement);
        Map<String, Integer> choices = observations.get(source);
        int count = choices == null ? 0 : choices.getOrDefault(target, 0);
        if (count >= MAX_OBSERVATIONS) return false;
        set(source, target, count + 1);
        return true;
    }

    void restore(String original, String replacement, int count) {
        if (count > 0 && count <= MAX_OBSERVATIONS && validPair(original, replacement)) {
            set(WordText.fold(original), WordText.fold(replacement), count);
        }
    }

    private void set(String source, String target, int count) {
        Map<String, Integer> choices = observations.remove(source);
        if (choices == null) choices = new LinkedHashMap<>();
        if (choices.put(target, count) == null) pairs++;
        observations.put(source, choices);
        // Forget all variants of an older source at once so eviction cannot make it unambiguous.
        if (pairs > MAX_PAIRS) {
            String oldest = observations.keySet().iterator().next();
            pairs -= observations.remove(oldest).size();
        }
    }

    String correction(String original) {
        if (!word(original)) return "";
        Map<String, Integer> choices = observations.get(WordText.fold(original));
        if (choices == null || choices.size() != 1) return "";
        Map.Entry<String, Integer> only = choices.entrySet().iterator().next();
        return only.getValue() >= MIN_OBSERVATIONS ? only.getKey() : "";
    }

    boolean forget(String folded) {
        Map<String, Integer> removed = observations.remove(folded);
        if (removed != null) pairs -= removed.size();
        boolean changed = removed != null;
        Iterator<Map<String, Integer>> choices = observations.values().iterator();
        while (choices.hasNext()) {
            Map<String, Integer> targets = choices.next();
            if (targets.remove(folded) != null) {
                pairs--;
                changed = true;
            }
            if (targets.isEmpty()) choices.remove();
        }
        return changed;
    }

    boolean remove(String original, String replacement) {
        if (original == null || replacement == null) return false;
        String source = WordText.fold(original);
        Map<String, Integer> choices = observations.get(source);
        if (choices == null || choices.remove(WordText.fold(replacement)) == null) return false;
        pairs--;
        if (choices.isEmpty()) observations.remove(source);
        return true;
    }

    int size() { return pairs; }

    void clear() {
        observations.clear();
        pairs = 0;
    }

    void forEach(Encoder encode) {
        observations.forEach((source, choices) -> choices.forEach((target, count) -> encode.write(source, target, count)));
    }

    interface Encoder {
        void write(String original, String replacement, int count);
    }
}
