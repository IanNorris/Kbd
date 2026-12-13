package kbd.words;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

final class DictionaryCompletions {
    private DictionaryCompletions() {}

    static List<String> best(WordLexicon words, String lowercasePrefix, int limit) {
        if (limit <= 0 || !WordLexicon.validPrefix(lowercasePrefix) || lowercasePrefix.isEmpty()) {
            return Collections.emptyList();
        }
        int start = words.lowerBound(lowercasePrefix);
        int end = words.prefixEnd(lowercasePrefix);
        if (start < end && words.lengthAt(start) == lowercasePrefix.length()) start++;
        if (start == end) return Collections.emptyList();

        int capacity = Math.min(limit, end - start);
        PriorityQueue<Integer> retained = new PriorityQueue<>(capacity,
                (first, second) -> compare(words, second, first));
        for (int index = start; index < end; index++) {
            // Keep the weakest match at the head. Rejected matches never become strings.
            if (retained.size() < capacity) {
                retained.add(index);
            } else if (compare(words, index, retained.element()) < 0) {
                retained.remove();
                retained.add(index);
            }
        }

        List<String> ranked = new ArrayList<>(capacity);
        while (!retained.isEmpty()) ranked.add(words.wordAt(retained.remove()));
        Collections.reverse(ranked);
        return ranked;
    }

    private static int compare(WordLexicon words, int first, int second) {
        int frequency = Integer.compare(words.frequencyAt(second), words.frequencyAt(first));
        if (frequency != 0) return frequency;
        int length = Integer.compare(words.lengthAt(first), words.lengthAt(second));
        // Lexicon indexes are in alphabetical order.
        return length == 0 ? Integer.compare(first, second) : length;
    }
}
