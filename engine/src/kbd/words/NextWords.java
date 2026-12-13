package kbd.words;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ObjIntConsumer;

/** Interpolates the retained Markov transitions for one editing context. */
final class NextWords {
    // A suffix with eight observations shares its influence equally with shorter contexts.
    private static final double BACKOFF_OBSERVATIONS = 8;
    // Convert a probability to the same scale as the seeded and personal word scores.
    private static final int PERCENT = 100;
    private static final int SCORE_SCALE = 55;
    private static final double RESCUE_PROBABILITY = 0.06;
    private static final double REORDER_PROBABILITY = 0.025;
    private static final double CONTRACTION_PROBABILITY = 0.15;
    private static final int MIN_LEAD = 4;

    private final Map<String, Double> probabilities = new HashMap<>();

    NextWords(List<WordMarkov.Next> continuations) {
        // Longest suffix first. Pruned continuations must not inflate the remaining probabilities.
        double remaining = 1;
        double weight = 0;
        int order = 0;
        for (WordMarkov.Next next : continuations) {
            if (order != next.order) {
                order = next.order;
                weight = remaining / (next.total + BACKOFF_OBSERVATIONS);
                remaining = weight * BACKOFF_OBSERVATIONS;
            }
            String word = WordText.fold(Contractions.canonical(next.word));
            probabilities.merge(word, weight * next.count, Double::sum);
        }
    }

    boolean hasEvidence() {
        return !probabilities.isEmpty();
    }

    int scoreExact(String folded) {
        return points(probabilities.getOrDefault(folded, 0.0));
    }

    private static int points(double probability) {
        return (int) Math.round(SCORE_SCALE * Math.log1p(PERCENT * probability));
    }

    void score(String prefix, ObjIntConsumer<String> scorer) {
        probabilities.forEach((word, probability) -> {
            if (word.startsWith(prefix)) {
                int bonus = points(probability);
                if (bonus > 0) scorer.accept(word, bonus);
            }
        });
    }

    List<String> expected() {
        List<String> expected = new ArrayList<>();
        probabilities.forEach((word, probability) -> {
            if (probability >= RESCUE_PROBABILITY) expected.add(word);
        });
        expected.sort((one, two) -> {
            int comparison = Double.compare(probabilities.get(two), probabilities.get(one));
            return comparison == 0 ? one.compareTo(two) : comparison;
        });
        return expected;
    }

    Spelling rank(Spelling repair, String prefix) {
        if (repair == Spelling.NONE || repair.automatic) return repair;
        // Moving a contraction ahead of a valid literal needs stronger evidence than choosing
        // between two proposed repairs. Neither decision changes what Space will commit.
        if (repair.literalFirst) {
            if (Contractions.ambiguous(prefix) && favors(repair.word, prefix, CONTRACTION_PROBABILITY)) {
                return new Spelling(repair.word, false, false, "");
            }
        } else if (!repair.alternative.isEmpty() && favors(repair.alternative, repair.word, REORDER_PROBABILITY)) {
            return new Spelling(repair.alternative, false, false, repair.word);
        }
        return repair;
    }

    private boolean favors(String word, String other, double minimum) {
        double probability = probabilities.getOrDefault(WordText.fold(word), 0.0);
        return probability >= minimum && probability >= MIN_LEAD * probabilities.getOrDefault(WordText.fold(other), 0.0);
    }
}
