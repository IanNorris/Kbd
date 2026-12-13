package kbd.app;

import android.widget.LinearLayout;
import kbd.spatial.Practice;
import kbd.spatial.ReplayFile;
import kbd.spatial.SpatialModel;

final class Results {
    private final Setup activity;
    private final Profile profile;
    private final Ui ui;

    Results(Setup activity) {
        this.activity = activity;
        profile = new Profile(activity);
        ui = new Ui(activity);
    }

    void saved() {
        display(profile.row(), profile.gap(), profile.validationModel(), profile.replay(),
            profile.comparisonModel(), false);
    }

    void review(int row, int gap, Practice practice) {
        display(row, gap, practice.model(), practice.replay(), practice.previousModel(), true);
    }

    private void display(int row, int gap, SpatialModel model, String replay, SpatialModel previous, boolean fresh) {
        BoardPage screen = new BoardPage(activity);
        screen.resize(row, gap);
        screen.board.setTraining(false);
        screen.board.setModel(model);
        screen.board.setDiagnostic(true);
        LinearLayout body = screen.content;
        ValidationSummary summary = new ValidationSummary(replay, previous, model);
        boolean worse = summary.after.errors() > summary.before.errors();
        String comparison = previous == null ? "Original → fitted" : "Previous → refined";
        ui.add(body, ui.label("Validation replay", 24, Ui.TEXT), 0);
        ui.add(body, ui.label(model.samples() + " samples   ·   " + comparison, 15, Ui.MUTED), 5);
        ui.add(body, ui.label("Errors    " + summary.totals(), 24, worse ? Ui.BLUE : Ui.MINT), 10);
        if (fresh && worse) {
            ui.add(body, ui.label("The new map made more errors. Try another round before switching.", 14, Ui.MUTED), 6);
        }
        ui.add(body, ui.label(summary.keyDetails(), 15, Ui.TEXT), 10);
        if (fresh) {
            ui.add(body, ui.button("Use this layout", true, () -> {
                profile.save(row, gap, model, replay, previous);
                activity.home();
            }), 12);
        }
        ui.add(body, ui.button(fresh ? "Keep current layout" : "Done", false, activity::home), 8);
        if (fresh) {
            String filename = "kbd-trial-" + System.currentTimeMillis() + ".kbd";
            activity.addReplayActions(body, filename, ReplayFile.encode(model, replay, previous));
        } else {
            activity.addSavedReplayActions(body);
        }
        ui.add(body, ui.label(summary.phrases, 14, Ui.MUTED), 14);
        activity.show(screen.page);
    }
}
