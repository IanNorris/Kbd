package kbd.words;

import java.util.Arrays;
import kbd.spatial.KeyLayout;
import kbd.spatial.SpatialModel;

/** Aligns dictionary words to one run of typed keys. */
final class KeyboardEditDistance {
    static final int GAP_COST = 105;
    private static final int SWAP_COST = 75;
    private static final int SUBSTITUTION_FLOOR = 22;
    private static final int MARGIN_WEIGHT = 44;
    private static final int NEIGHBOR_MARGIN = 1;
    private static final int DISTANT_KEY_WEIGHT = 38;
    private static final int LETTERS = 26;
    private static final KeyLayout.Key[] KEYS = letterKeys();
    private static final int[][] STOCK_COSTS = stockCosts();

    private final String source;
    private final int[][] costs;
    private final int[][] distances;
    private int remainingCells;

    KeyboardEditDistance(String source, TouchWord touches, int cellBudget) {
        this.source = source;
        remainingCells = cellBudget;
        double[][] margins = touches.margins(source, KEYS);
        costs = new int[source.length()][];
        for (int index = 0; index < source.length(); index++) {
            int typed = source.charAt(index) - 'a';
            costs[index] = margins == null ? STOCK_COSTS[typed] : substitutionCosts(margins[index], typed);
        }
        distances = new int[source.length() + 1][WordLexicon.MAX_WORD_LENGTH + 1];
        for (int typed = 0; typed <= source.length(); typed++) distances[typed][0] = typed * GAP_COST;
        for (int target = 1; target <= WordLexicon.MAX_WORD_LENGTH; target++) distances[0][target] = target * GAP_COST;
    }

    boolean exhausted() {
        return remainingCells < 0;
    }

    int cost(String word, int limit) {
        int excessLength = word.length() - source.length();
        // Moving beyond the required length difference needs a deletion and an insertion.
        int possibleGapPairs = (limit / GAP_COST - Math.abs(excessLength)) / 2;
        int firstOffset = Math.min(0, excessLength) - possibleGapPairs;
        int lastOffset = Math.max(0, excessLength) + possibleGapPairs;
        int unreachable = limit + 1;
        boolean lastRowViable = true;
        for (int typed = 1; typed <= source.length(); typed++) {
            int[] substitutions = costs[typed - 1];
            int[] row = distances[typed];
            int[] previous = distances[typed - 1];
            int start = Math.max(1, typed + firstOffset);
            int end = Math.min(word.length(), typed + lastOffset);
            remainingCells -= end - start + 1;
            if (exhausted()) return unreachable;
            Arrays.fill(row, 1, word.length() + 1, unreachable);
            boolean viable = row[0] + Math.abs(excessLength + typed) * GAP_COST <= limit;
            for (int target = start; target <= end; target++) {
                char letter = word.charAt(target - 1);
                int best = previous[target - 1] + substitutions[letter - 'a'];
                int gap = Math.min(previous[target], row[target - 1]) + GAP_COST;
                best = Math.min(best, gap);
                if (typed >= 2 && target >= 2 && source.charAt(typed - 2) == letter
                        && source.charAt(typed - 1) == word.charAt(target - 2)) {
                    best = Math.min(best, distances[typed - 2][target - 2] + SWAP_COST);
                }
                // Leave room for the minimum gaps still needed to reach the other end of the word.
                if (best + Math.abs(excessLength + typed - target) * GAP_COST <= limit) {
                    row[target] = best;
                    viable = true;
                }
            }
            // A swap can jump over one unusable row.
            if (!viable && !lastRowViable) return unreachable;
            lastRowViable = viable;
        }
        return distances[source.length()][word.length()];
    }

    private static int[] substitutionCosts(double[] margins, int typed) {
        int[] costs = new int[LETTERS];
        for (int target = 0; target < LETTERS; target++) {
            if (target == typed) continue;
            // Just outside the intended edge is much more plausible than deep in another key.
            double gap = Math.max(0, margins[typed] - margins[target]);
            double cost = SUBSTITUTION_FLOOR + MARGIN_WEIGHT * gap
                    + DISTANT_KEY_WEIGHT * Math.max(0, gap - NEIGHBOR_MARGIN);
            costs[target] = Math.min(2 * GAP_COST, (int) Math.round(cost));
        }
        return costs;
    }

    private static KeyLayout.Key[] letterKeys() {
        KeyLayout.Key[] keys = new KeyLayout.Key[LETTERS];
        for (int index = 0; index < LETTERS; index++) keys[index] = KeyLayout.key(String.valueOf((char) ('A' + index)));
        return keys;
    }

    private static int[][] stockCosts() {
        SpatialModel stock = new SpatialModel();
        int[][] costs = new int[LETTERS][];
        double[] margins = new double[LETTERS];
        for (int typed = 0; typed < LETTERS; typed++) {
            for (int target = 0; target < LETTERS; target++) {
                margins[target] = stock.margin(KEYS[target], KEYS[typed].centerX(), KEYS[typed].centerY());
            }
            costs[typed] = substitutionCosts(margins, typed);
        }
        return costs;
    }
}
