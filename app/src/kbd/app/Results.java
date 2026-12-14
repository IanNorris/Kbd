package kbd.app;

import android.widget.LinearLayout;
import kbd.spatial.Practice;
import kbd.spatial.SpatialModel;

final class Results {
    private final Setup activity;
    private final Profile profile;
    private final Runnable back;
    private final Ui ui;

    Results(Setup activity, Profile profile, Runnable back) {
        this.activity = activity;
        this.profile = profile;
        this.back = back;
        ui = new Ui(activity);
    }

    void review(int row, int gap, Practice practice) {
        SpatialModel model = practice.model();
        SpatialModel previous = practice.previousModel();
        BoardPage screen = new BoardPage(activity);
        screen.resize(row, gap);
        screen.board.setTraining(false);
        screen.board.setModel(model);
        screen.board.setDiagnostic(true);
        LinearLayout body = screen.content;
        ValidationSummary summary = new ValidationSummary(practice.replay(), previous, model);
        boolean worse = summary.after.errors() > summary.before.errors();
        String comparison = previous == null ? "Original → fitted" : "Previous → refined";
        ui.add(body, ui.label("Practice results", 24, Ui.TEXT), 0);
        ui.add(body, ui.label(model.samples() + " samples   ·   " + comparison, 15, Ui.MUTED), 5);
        ui.add(body, ui.label("Errors    " + summary.totals(), 24, worse ? Ui.BLUE : Ui.MINT), 10);
        if (worse) {
            ui.add(body, ui.label("The new map made more errors. Try another round before switching.", 14, Ui.MUTED), 6);
        }
        ui.add(body, ui.label(summary.keyDetails(), 15, Ui.TEXT), 10);
        ui.add(body, ui.button("Use this layout", true, () -> {
            profile.save(row, gap, model, previous);
            back.run();
        }), 12);
        ui.add(body, ui.button("Keep current layout", false, back), 8);
        ui.add(body, ui.label(summary.phrases, 14, Ui.MUTED), 14);
        activity.show(screen.page);
        activity.onPageBack(back);
    }
}
