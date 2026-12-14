package kbd.words;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Bounded per-app counters for live prediction comparisons. */
public final class InsightCounts {
    static final int MAX_APPS = 32;
    static final int MAX_WORDS_PER_APP = 1_000_000;
    private static final String FORMAT = "kbd-insights-1\n";
    private static final int MAX_PACKAGE_LENGTH = 255;
    private static final int COUNT_FIELDS = 7;
    private static final int COUNT_FIELD_WIDTH = Integer.toString(MAX_WORDS_PER_APP).length();
    private static final int MAX_ROW_LENGTH = MAX_PACKAGE_LENGTH + COUNT_FIELDS * (COUNT_FIELD_WIDTH + 1) + 1;
    private static final int MAX_ENCODED_LENGTH = FORMAT.length() + MAX_APPS * MAX_ROW_LENGTH;
    private static final Pattern PACKAGE_ID = Pattern.compile("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)*");

    private final Map<String, PredictionTotals> apps = new LinkedHashMap<>();

    public Map<String, PredictionTotals> snapshot() {
        return new LinkedHashMap<>(apps);
    }

    public boolean record(String appId, PredictionTotals result) {
        if (!validApp(appId) || !withinWordLimit(result)) return false;
        // Refresh recency on successful observations so viewing the dashboard cannot affect retention.
        PredictionTotals previous = apps.remove(appId);
        if (previous == null && apps.size() == MAX_APPS) apps.remove(apps.keySet().iterator().next());
        if (previous != null && previous.words <= MAX_WORDS_PER_APP - result.words) result = previous.plus(result);
        apps.put(appId, result);
        return true;
    }

    public String encode() {
        StringBuilder output = new StringBuilder(FORMAT);
        apps.forEach((appId, total) -> output.append(appId)
            .append('\t').append(total.words).append('\t').append(total.stockCentre).append('\t').append(total.stockAny)
            .append('\t').append(total.personalCentre).append('\t').append(total.personalAny)
            .append('\t').append(total.centreGains).append('\t').append(total.centreLosses).append('\n'));
        return output.toString();
    }

    public static InsightCounts decode(String encoded) {
        InsightCounts counts = new InsightCounts();
        if (encoded == null || encoded.length() > MAX_ENCODED_LENGTH || !encoded.startsWith(FORMAT)) return counts;
        String[] rows = encoded.substring(FORMAT.length()).split("\n");
        if (rows.length > MAX_APPS) return counts;
        for (String row : rows) counts.restore(row);
        return counts;
    }

    private void restore(String row) {
        String[] fields = row.split("\t", -1);
        if (fields.length != COUNT_FIELDS + 1 || !validApp(fields[0]) || apps.containsKey(fields[0])) return;
        try {
            PredictionTotals total = new PredictionTotals(Integer.parseInt(fields[1]), Integer.parseInt(fields[2]),
                Integer.parseInt(fields[3]), Integer.parseInt(fields[4]), Integer.parseInt(fields[5]),
                Integer.parseInt(fields[6]), Integer.parseInt(fields[7]));
            if (withinWordLimit(total)) apps.put(fields[0], total);
        } catch (IllegalArgumentException invalid) {
            // A damaged row does not discard valid counters for the other apps.
        }
    }

    private static boolean validApp(String appId) {
        return appId != null && !appId.isEmpty() && appId.length() <= MAX_PACKAGE_LENGTH
            && PACKAGE_ID.matcher(appId).matches();
    }

    private static boolean withinWordLimit(PredictionTotals total) {
        return total != null && total.words > 0 && total.words <= MAX_WORDS_PER_APP;
    }
}
