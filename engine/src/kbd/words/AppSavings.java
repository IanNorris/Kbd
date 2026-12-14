package kbd.words;

import java.util.LinkedHashMap;
import java.util.Map;

/** Bounded optional breakdown of net keystrokes saved by app. */
public final class AppSavings {
    private static final int MAX_TOTAL_WIDTH = Long.toString(Long.MIN_VALUE).length();
    private static final int MAX_ENCODED_LENGTH = InsightCounts.MAX_APPS
            * (InsightCounts.MAX_PACKAGE_LENGTH + MAX_TOTAL_WIDTH + 2);

    private final Map<String, Long> apps = new LinkedHashMap<>();

    public void add(String app, long saved) {
        if (!InsightCounts.validApp(app)) return;
        Long previous = apps.remove(app);
        if (previous == null && apps.size() == InsightCounts.MAX_APPS) {
            apps.remove(apps.keySet().iterator().next());
        }
        apps.put(app, previous == null ? saved : previous + saved);
    }

    public Map<String, Long> snapshot() { return new LinkedHashMap<>(apps); }

    public String encode() {
        StringBuilder rows = new StringBuilder();
        apps.forEach((app, total) -> rows.append(app).append('\t').append(total).append('\n'));
        return rows.toString();
    }

    public static AppSavings decode(String encoded) {
        AppSavings counts = new AppSavings();
        if (encoded == null || encoded.length() > MAX_ENCODED_LENGTH) return counts;
        String[] rows = encoded.split("\n");
        if (rows.length > InsightCounts.MAX_APPS) return counts;
        for (String row : rows) {
            int split = row.indexOf('\t');
            if (split <= 0) continue;
            String app = row.substring(0, split);
            if (counts.apps.containsKey(app)) continue;
            try {
                counts.add(app, Long.parseLong(row.substring(split + 1)));
            } catch (NumberFormatException invalid) {
                // Ignore the damaged row and keep the remaining app totals.
            }
        }
        return counts;
    }
}
