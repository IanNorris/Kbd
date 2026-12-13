package kbd.spatial;

import java.util.List;

/** Edit alignment against a prompt with explicit physical key actions. */
final class TrialAlignment {
    private static final double INSERTION = 1.18;
    private static final double OMISSION = 1.04;
    private static final double AMBIGUITY = 0.10;
    private static final double NEARBY_DISTANCE = 0.55;
    private static final double NEARBY_COST = 0.55;
    private static final double DISTANT_COST = 1.60;
    static final int OMITTED = -1;
    static final int AMBIGUOUS = -2;

    private final List<String> expected;
    private final List<Trial.Attempt> observed;
    private final double[][] prefix;
    private double[][] suffix;

    TrialAlignment(List<String> expected, List<Trial.Attempt> observed) {
        this.expected = expected;
        this.observed = observed;
        prefix = buildPrefix();
    }

    int progressActions() {
        double[] last = prefix[observed.size()];
        double best = Double.POSITIVE_INFINITY;
        for (double cost : last) {
            best = Math.min(best, cost);
        }
        for (int i = 0; i < last.length; i++) {
            if (last[i] <= best + AMBIGUITY) {
                return i;
            }
        }
        throw new AssertionError("No prefix alignment");
    }

    int[] matches() {
        int[] result = new int[expected.size()];
        ensureSuffix();
        double threshold = threshold();
        for (int action = 0; action < expected.size(); action++) {
            result[action] = match(action, suffix, threshold);
        }
        return result;
    }

    int insertions() {
        // The number of extra taps can be certain even when two strikes are interchangeable.
        int tap = observed.size();
        int action = expected.size();
        int count = 0;
        while (tap > 0 && action > 0) {
            double best = prefix[tap][action];
            if (best == prefix[tap - 1][action - 1] + cost(tap - 1, action - 1)) {
                tap--;
                action--;
            } else if (best == prefix[tap][action - 1] + OMISSION) {
                action--;
            } else {
                tap--;
                count++;
            }
        }
        return count + tap;
    }

    private void ensureSuffix() {
        if (suffix == null) {
            suffix = buildSuffix();
        }
    }

    private double threshold() {
        return prefix[observed.size()][expected.size()] + AMBIGUITY;
    }

    private int match(int action, double[][] suffix, double threshold) {
        int candidate = OMITTED;
        boolean omission = false;
        for (int tap = 0; tap <= observed.size(); tap++) {
            double prior = prefix[tap][action];
            if (prior + OMISSION + suffix[tap][action + 1] <= threshold) {
                omission = true;
            }
            if (tap < observed.size()
                    && prior + cost(tap, action) + suffix[tap + 1][action + 1] <= threshold) {
                if (candidate != OMITTED) {
                    return AMBIGUOUS;
                }
                candidate = tap;
            }
        }
        return omission && candidate != OMITTED ? AMBIGUOUS : candidate;
    }

    private double[][] buildPrefix() {
        double[][] costs = new double[observed.size() + 1][expected.size() + 1];
        for (int tap = 0; tap <= observed.size(); tap++) {
            costs[tap][0] = tap * INSERTION;
        }
        for (int action = 0; action <= expected.size(); action++) {
            costs[0][action] = action * OMISSION;
        }
        for (int tap = 1; tap <= observed.size(); tap++) {
            for (int action = 1; action <= expected.size(); action++) {
                costs[tap][action] = minimum(costs[tap - 1][action] + INSERTION,
                        costs[tap][action - 1] + OMISSION,
                        costs[tap - 1][action - 1] + cost(tap - 1, action - 1));
            }
        }
        return costs;
    }

    private double[][] buildSuffix() {
        int taps = observed.size();
        int actions = expected.size();
        double[][] costs = new double[taps + 1][actions + 1];
        for (int tap = taps; tap >= 0; tap--) {
            costs[tap][actions] = (taps - tap) * INSERTION;
        }
        for (int action = actions; action >= 0; action--) {
            costs[taps][action] = (actions - action) * OMISSION;
        }
        for (int tap = taps - 1; tap >= 0; tap--) {
            for (int action = actions - 1; action >= 0; action--) {
                costs[tap][action] = minimum(costs[tap + 1][action] + INSERTION,
                        costs[tap][action + 1] + OMISSION,
                        costs[tap + 1][action + 1] + cost(tap, action));
            }
        }
        return costs;
    }

    private static double minimum(double first, double second, double third) {
        return Math.min(first, Math.min(second, third));
    }

    private double cost(int tapIndex, int actionIndex) {
        Trial.Tap tap = observed.get(tapIndex).tap;
        String key = expected.get(actionIndex);
        if (key.equals(tap.key)) {
            return 0;
        }
        if (Trial.QUESTION_MARK.equals(key) || Trial.QUESTION_MARK.equals(tap.key)) {
            // The picker action and a period tap use the same origin but select different text.
            return ".".equals(tap.key) || ".".equals(key) ? NEARBY_COST : DISTANT_COST;
        }
        double distance = distance(tap, key);
        return distance <= NEARBY_DISTANCE
                ? NEARBY_COST + distance : DISTANT_COST;
    }

    static boolean canLearn(Trial.Tap tap, String key) {
        if (Trial.QUESTION_MARK.equals(key) || Trial.QUESTION_MARK.equals(tap.key)) {
            return false;
        }
        return key.equals(tap.key) || distance(tap, key) <= NEARBY_DISTANCE;
    }

    private static double distance(Trial.Tap tap, String key) {
        return Math.max(0, -KeyLayout.key(key).margin(tap.x, tap.y));
    }
}
