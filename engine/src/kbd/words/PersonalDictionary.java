package kbd.words;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.function.Consumer;

/** Explicit spellings have their own budget so typing history cannot displace them. */
final class PersonalDictionary {
    private static final int MAX_WORDS = 512;
    private final NavigableMap<String, String> words = new TreeMap<>();

    static boolean valid(String word) {
        return word != null && WordText.learnable(word);
    }

    List<String> words() {
        return new ArrayList<>(words.values());
    }

    String get(String folded) {
        return words.get(folded);
    }

    boolean add(String word) {
        if (!valid(word)) return false;
        String folded = WordText.fold(word);
        String previous = words.get(folded);
        if (word.equals(previous) || (previous == null && words.size() >= MAX_WORDS)) return false;
        words.put(folded, word);
        return true;
    }

    boolean rename(String original, String replacement) {
        if (!valid(original) || !valid(replacement)) return false;
        String oldKey = WordText.fold(original);
        String newKey = WordText.fold(replacement);
        String previous = words.get(oldKey);
        if (previous == null || previous.equals(replacement)) return false;
        if (!oldKey.equals(newKey) && words.containsKey(newKey)) return false;
        words.remove(oldKey);
        words.put(newKey, replacement);
        return true;
    }

    boolean remove(String folded) {
        return words.remove(folded) != null;
    }

    boolean hasPrefix(String folded) {
        if (folded.isEmpty()) return false;
        String first = words.ceilingKey(folded);
        return first != null && first.startsWith(folded);
    }

    void complete(String folded, Consumer<String> offer) {
        if (folded.isEmpty()) return;
        for (Map.Entry<String, String> entry : words.tailMap(folded, true).entrySet()) {
            if (!entry.getKey().startsWith(folded)) break;
            offer.accept(entry.getValue());
        }
    }
}
