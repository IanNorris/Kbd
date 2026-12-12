package kbd.words;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class LanguageModel {
    static final int MAXIMUM_COUNT = 250;
    private final int capacity;
    private final Map<String, Map<String, Integer>> transitions = new LinkedHashMap<>();
    private int size;

    LanguageModel(int capacity) {
        this.capacity = capacity;
    }

    void observe(List<String> context, String next) {
        for (int order = 0; order <= context.size(); order++) {
            String key = WordText.contextKey(context, order);
            int old = terms(key).getOrDefault(next, 0);
            set(key, next, Math.min(old + 1, MAXIMUM_COUNT));
        }
    }

    void set(String context, String term, int count) {
        Map<String, Integer> words = transitions.computeIfAbsent(context, ignored -> new LinkedHashMap<>());
        if (words.put(term, count) == null && ++size > capacity) {
            evict();
        }
    }

    Map<String, Integer> terms(String context) {
        return transitions.getOrDefault(context, Collections.emptyMap());
    }

    Map<String, Map<String, Integer>> entries() {
        return transitions;
    }

    private void evict() {
        // Keep the vocabulary available when evicting old contextual transitions.
        String key = transitions.keySet().stream().filter(context -> !context.isEmpty())
                .findFirst().orElse("");
        Map<String, Integer> words = transitions.get(key);
        words.remove(words.keySet().iterator().next());
        if (words.isEmpty()) {
            transitions.remove(key);
        }
        size--;
    }
}
