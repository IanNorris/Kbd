package kbd.app;

import java.util.ArrayList;
import java.util.List;
import kbd.spatial.Evaluation;
import kbd.spatial.SpatialModel;
import kbd.spatial.Trial;

/** Both maps see identical validation taps, even when the training set changes. */
final class ValidationSummary {
    private static final String SHIFT = "Shift";
    private static final String F = "F";
    private static final String D = "D";
    final Evaluation before;
    final Evaluation after;
    final String phrases;

    ValidationSummary(String replay, SpatialModel initial, SpatialModel fitted) {
        List<Evaluation> original = new ArrayList<>();
        List<Evaluation> adjusted = new ArrayList<>();
        StringBuilder details = new StringBuilder();
        for (String data : replay.split("\n")) {
            Trial trial = Trial.decode(data);
            Evaluation first = trial.evaluate(initial);
            Evaluation second = trial.evaluate(fitted);
            original.add(first);
            adjusted.add(second);
            details.append(trial.prompt()).append("    ").append(change(first.errors(), second.errors())).append("\n");
        }
        before = Evaluation.combine(original);
        after = Evaluation.combine(adjusted);
        phrases = details.toString().trim();
    }

    String totals() { return change(before.errors(), after.errors()); }

    String keyDetails() {
        List<String> lines = new ArrayList<>();
        addConfusion(lines, F, D);
        addConfusion(lines, D, F);
        if (before.intended(SHIFT) > 0) {
            lines.add("Missed Shift (" + before.intended(SHIFT) + ")    "
                + change(before.missed(SHIFT), after.missed(SHIFT)));
            lines.add("Unwanted Shift    " + change(before.falseHits(SHIFT), after.falseHits(SHIFT)));
        }
        lines.add("Missed spaces (" + before.intended("Space") + ")    "
            + change(before.missedSpaces(), after.missedSpaces()));
        lines.add("Unwanted spaces    " + change(before.falseSpaces(), after.falseSpaces()));
        return String.join("\n", lines);
    }

    private void addConfusion(List<String> lines, String intended, String other) {
        if (before.intended(intended) == 0) return;
        lines.add(intended + " read as " + other + " (" + before.intended(intended) + ")    "
            + change(before.confusions(intended, other), after.confusions(intended, other)));
    }

    private static String change(int before, int after) {
        return before + " → " + after;
    }
}
