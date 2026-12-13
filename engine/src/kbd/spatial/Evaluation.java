package kbd.spatial;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Read-only replay counts for intended actions and recognized keys. */
public final class Evaluation {
    private static final String SPACE = "Space";
    final Map<String, Integer> intended = new HashMap<>();
    final Map<String, Integer> omitted = new HashMap<>();
    private final Map<String, Map<String, Integer>> confusions = new HashMap<>();
    int ambiguous;
    int insertions;
    int correctedAttempts;
    int correctedMisses;
    private int substitutions;

    Evaluation() {}

    public static Evaluation combine(List<Evaluation> results) {
        Evaluation total = new Evaluation();
        for (Evaluation result : results) {
            merge(total.intended, result.intended);
            merge(total.omitted, result.omitted);
            for (Map.Entry<String, Map<String, Integer>> entry : result.confusions.entrySet()) {
                Map<String, Integer> wrongKeys = total.confusions.computeIfAbsent(
                        entry.getKey(), key -> new HashMap<>());
                merge(wrongKeys, entry.getValue());
            }
            total.ambiguous += result.ambiguous;
            total.insertions += result.insertions;
            total.correctedAttempts += result.correctedAttempts;
            total.correctedMisses += result.correctedMisses;
            total.substitutions += result.substitutions;
        }
        return total;
    }

    private static void merge(Map<String, Integer> total, Map<String, Integer> counts) {
        counts.forEach((key, count) -> total.merge(key, count, Integer::sum));
    }

    void record(String expected, String actual) {
        if (!expected.equals(actual)) {
            substitutions++;
            confusions.computeIfAbsent(expected, key -> new HashMap<>()).merge(actual, 1, Integer::sum);
        }
    }

    public int intended(String key) {
        return intended.getOrDefault(key, 0);
    }

    public int intendedActions() {
        return sum(intended);
    }

    public int omissions(String key) {
        return omitted.getOrDefault(key, 0);
    }

    public int omissions() {
        return sum(omitted);
    }

    public int ambiguous() {
        return ambiguous;
    }

    public int insertions() {
        return insertions;
    }

    public int substitutions() {
        return substitutions;
    }

    public int confusions(String expected, String actual) {
        Map<String, Integer> observedWrongKeys = confusions.get(expected);
        return observedWrongKeys == null ? 0 : observedWrongKeys.getOrDefault(actual, 0);
    }

    /** Counts intended strikes that were omitted or recognized as another key. */
    public int missed(String key) {
        Map<String, Integer> wrongKeys = confusions.get(key);
        return omissions(key) + (wrongKeys == null ? 0 : sum(wrongKeys));
    }

    /** Counts strikes aligned to other intended keys that were recognized as this key. */
    public int falseHits(String key) {
        int count = 0;
        for (Map<String, Integer> wrongKeys : confusions.values()) {
            count += wrongKeys.getOrDefault(key, 0);
        }
        return count;
    }

    public int missedSpaces() {
        return missed(SPACE);
    }

    public int falseSpaces() {
        return falseHits(SPACE);
    }

    public double missedSpaceRate() {
        return rate(missedSpaces(), intended(SPACE));
    }

    public double falseSpaceRate() {
        return rate(falseSpaces(), intendedActions() - intended(SPACE));
    }

    public int correctedAttempts() {
        return correctedAttempts;
    }

    public int correctedMisses() {
        return correctedMisses;
    }

    public int errors() {
        return omissions() + substitutions + insertions;
    }

    private static int sum(Map<String, Integer> counts) {
        int total = 0;
        for (int count : counts.values()) {
            total += count;
        }
        return total;
    }

    private static double rate(int part, int total) {
        return total == 0 ? 0 : (double) part / total;
    }
}
