package kbd.app;

import kbd.spatial.KeyLayout;
import kbd.spatial.SpatialModel;
import kbd.spatial.Trial;

public final class ValidationSummaryTest {
    public static void main(String[] args) {
        SpatialModel learned = new SpatialModel();
        KeyLayout.Key f = KeyLayout.key("F");
        float miss = f.left - 0.08f;
        for (int sample = 0; sample < 20; sample++) learned.learn("F", miss, f.centerY());
        Trial trial = new Trial("f");
        trial.tap("D", miss, f.centerY());
        ValidationSummary first = new ValidationSummary(trial.encode(), null, learned);
        check(first.totals().equals("1 → 0"));
        check(first.keyDetails().contains("F read as D (1)    1 → 0"));
        check(!first.keyDetails().contains("D read as F"));
        ValidationSummary refine = new ValidationSummary(trial.encode(), learned, learned);
        check(refine.totals().equals("0 → 0"));
        Trial shift = new Trial("A");
        shift.tap("A", 1f, 2.5f);
        ValidationSummary combined = new ValidationSummary(
            trial.encode() + "\n" + shift.encode(), null, learned);
        check(combined.phrases.contains("A    1 → 1"));
        check(combined.keyDetails().contains("Missed Shift (1)    1 → 1"));
    }

    private static void check(boolean value) {
        if (!value) throw new AssertionError("Unexpected validation comparison");
    }
}
