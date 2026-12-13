package kbd.chars;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import kbd.spatial.KeyLayout;
import kbd.spatial.SpatialModel;

/** Ranks equal-length spellings of an observed run of letter taps. */
public final class TouchDecoder {
    private static final int MIN_LENGTH = 3;
    private static final int MAX_LENGTH = 32;
    private static final int BEAM_WIDTH = 12;
    private static final int MAX_CHANGES = 2;
    // A small deficit means the two keys were nearly tied in the spatial model.
    private static final double MAX_MARGIN_DEFICIT = 0.46;
    private static final double CHANGE_COST = 1.25;
    private static final double COST_PER_GRID_UNIT = 8;
    private static final double MIN_LOG_GAIN = 1;
    private static final Comparator<Path> BEST_FIRST = Comparator.comparingDouble((Path p) -> p.score).reversed();

    private final CharacterModel language;

    public TouchDecoder(CharacterModel language) {
        this.language = Objects.requireNonNull(language);
    }

    public String decode(SpatialModel map, float[] xs, float[] ys) {
        if (xs.length != ys.length) throw new IllegalArgumentException("Mismatched touch coordinates");
        String literal = recognize(map, xs, ys);
        if (literal.length() < MIN_LENGTH || literal.length() > MAX_LENGTH) return literal;

        List<Path> beam = new ArrayList<>();
        beam.add(new Path("", 0, 0));
        for (int i = 0; i < literal.length(); i++) {
            List<Path> next = new ArrayList<>();
            char raw = literal.charAt(i);
            extend(beam, next, raw, 0);
            double best = map.margin(key(raw), xs[i], ys[i]);
            for (char alternate = 'a'; alternate <= 'z'; alternate++) {
                if (alternate == raw) continue;
                double deficit = best - map.margin(key(alternate), xs[i], ys[i]);
                if (deficit <= MAX_MARGIN_DEFICIT) {
                    extend(beam, next, alternate, CHANGE_COST + COST_PER_GRID_UNIT * deficit);
                }
            }
            next.sort(BEST_FIRST);
            beam = next.subList(0, Math.min(BEAM_WIDTH, next.size()));
        }
        // Even if search pruned the literal path, a correction must still beat it.
        double threshold = language.logScore(literal) + MIN_LOG_GAIN;
        String answer = literal;
        for (Path path : beam) {
            double score = path.score + language.logProbability(path.word, '$');
            if (score > threshold) {
                threshold = score;
                answer = path.word;
            }
        }
        return answer;
    }

    private static String recognize(SpatialModel map, float[] xs, float[] ys) {
        StringBuilder literal = new StringBuilder(xs.length);
        for (int i = 0; i < xs.length; i++) {
            String hit = map.predict(xs[i], ys[i]);
            if (hit == null || hit.length() != 1 || hit.charAt(0) < 'A' || hit.charAt(0) > 'Z') {
                throw new IllegalArgumentException("Expected a run of letter taps");
            }
            literal.append(Character.toLowerCase(hit.charAt(0)));
        }
        return literal.toString();
    }

    private static KeyLayout.Key key(char letter) {
        return KeyLayout.key(String.valueOf(Character.toUpperCase(letter)));
    }

    private void extend(List<Path> beam, List<Path> next, char letter, double penalty) {
        for (Path prior : beam) {
            int changes = prior.changes + (penalty > 0 ? 1 : 0);
            if (changes > MAX_CHANGES) continue;
            double score = prior.score + language.logProbability(prior.word, letter) - penalty;
            next.add(new Path(prior.word + letter, score, changes));
        }
    }

    private static final class Path {
        final String word;
        final double score;
        final int changes;

        Path(String word, double score, int changes) {
            this.word = word;
            this.score = score;
            this.changes = changes;
        }
    }
}
