package kbd.keys;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class EmojiUsage {
    static final int CAPACITY = 128;
    private static final Comparator<Map.Entry<String, Integer>> RANK = Comparator
        .<Map.Entry<String, Integer>, Integer>comparing(Map.Entry::getValue)
        .reversed().thenComparing(Map.Entry::getKey);
    private final Map<String, Integer> counts = new HashMap<>();

    void record(String glyph) {
        Integer count = counts.get(glyph);
        if (count != null) {
            if (count < Integer.MAX_VALUE) counts.put(glyph, count + 1);
            return;
        }
        // Make room for a new selection so it can gain rank on subsequent picks.
        if (counts.size() == CAPACITY) {
            String leastUsed = counts.entrySet().stream().max(RANK).get().getKey();
            counts.remove(leastUsed);
        }
        counts.put(glyph, 1);
    }

    List<String> ranked() {
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(counts.entrySet());
        entries.sort(RANK);
        List<String> glyphs = new ArrayList<>(entries.size());
        for (Map.Entry<String, Integer> entry : entries) glyphs.add(entry.getKey());
        return glyphs;
    }

    String encode() {
        StringBuilder stored = new StringBuilder();
        for (String glyph : ranked()) {
            stored.append(glyph).append('\t').append(counts.get(glyph)).append('\n');
        }
        return stored.toString();
    }

    public static String canonical(String stored) {
        return decode(stored).encode();
    }

    static EmojiUsage decode(String stored) {
        EmojiUsage usage = new EmojiUsage();
        for (String row : stored.split("\n")) {
            int tab = row.indexOf('\t');
            if (tab <= 0) continue;
            try {
                int count = Integer.parseInt(row.substring(tab + 1));
                if (count > 0) usage.counts.put(row.substring(0, tab), count);
                if (usage.counts.size() == CAPACITY) break;
            } catch (NumberFormatException ignored) {
                // Ignore an invalid entry without losing the rest of the history.
            }
        }
        return usage;
    }
}
