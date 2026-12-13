package kbd.words;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class LanguageModel {
    static final int MAXIMUM_COUNT = 250;
    static final String OPENING = "^";
    private final int capacity;
    private final Map<String, Map<String, Integer>> transitions = new LinkedHashMap<>();
    private int contextualSize;

    LanguageModel(int capacity) {
        this.capacity = capacity;
    }

    void observe(List<String> context, String next) {
        if (context.isEmpty()) increment(OPENING, next);
        for (int order = 0; order <= context.size(); order++) {
            String key = WordText.contextKey(context, order);
            increment(key, next);
        }
    }

    private void increment(String context, String word) {
        int old = terms(context).getOrDefault(word, 0);
        set(context, word, Math.min(old + 1, MAXIMUM_COUNT));
    }

    void set(String context, String term, int count) {
        // Refresh on observations only. Asking for predictions must not change eviction order.
        Map<String, Integer> words = transitions.remove(context);
        if (words == null) words = new LinkedHashMap<>();
        transitions.put(context, words);
        boolean added = words.remove(term) == null;
        words.put(term, count);
        // Separate budgets prevent a large vocabulary from evicting every phrase.
        if (context.isEmpty()) {
            if (words.size() > capacity) removeOldest(words);
        } else if (added && ++contextualSize > capacity) {
            evictContextTerm();
        }
    }

    Map<String, Integer> terms(String context) {
        return transitions.getOrDefault(context, Collections.emptyMap());
    }

    Map<String, Map<String, Integer>> entries() {
        return transitions;
    }

    private void evictContextTerm() {
        for (String key : transitions.keySet()) {
            if (key.isEmpty()) continue;
            Map<String, Integer> words = transitions.get(key);
            removeOldest(words);
            if (words.isEmpty()) transitions.remove(key);
            contextualSize--;
            return;
        }
    }

    private static void removeOldest(Map<String, Integer> words) {
        words.remove(words.keySet().iterator().next());
    }
}
