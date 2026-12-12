package kbd.app;

import android.widget.*;
import kbd.spatial.*;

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
        display(profile.row(), profile.gap(), profile.validationModel(), profile.replay(), false);
    }

    void review(int row, int gap, Practice practice) {
        display(row, gap, practice.model(), practice.replay(), true);
    }

    private void display(int row, int gap, SpatialModel model, String replay, boolean fresh) {
        BoardPage screen = new BoardPage(activity);
        screen.resize(row, gap);
        screen.board.setTraining(false);
        screen.board.setModel(model);
        screen.board.setDiagnostic(true);
        LinearLayout body = screen.content;
        ui.add(body, ui.label("Validation replay", 24, Ui.TEXT), 0);
        ui.add(body, ui.label(model.samples() + " training samples  ·  Original → fitted", 15, Ui.MUTED), 5);
        int stock = 0, trained = 0;
        StringBuilder details = new StringBuilder();
        for (String data : replay.split("\n")) {
            Trial trial = Trial.decode(data);
            Evaluation before = trial.evaluate(null);
            Evaluation after = trial.evaluate(model);
            stock += before.errors();
            trained += after.errors();
            details.append(trial.prompt()).append("    ").append(before.errors())
                .append(" → ").append(after.errors()).append("\n");
        }
        ui.add(body, ui.label("Errors    " + stock + " → " + trained, 24, trained <= stock ? Ui.MINT : Ui.BLUE), 10);
        if (fresh && trained > stock) {
            ui.add(body, ui.label("The original map did better. Try another round before switching.", 14, Ui.MUTED), 6);
        }
        if (fresh) {
            ui.add(body, ui.button("Use this layout", true, () -> {
                profile.save(row, gap, model, replay);
                activity.home();
            }), 12);
        }
        ui.add(body, ui.button(fresh ? "Keep current layout" : "Done", false, activity::home), 8);
        if (!fresh) {
            ui.add(body, ui.button("Export for Linux", false, activity::exportReplay), 8);
            ui.add(body, ui.label("Includes your touch map and guided validation taps only. Save this file privately.", 14, Ui.MUTED), 6);
        }
        ui.add(body, ui.label(details.toString().trim(), 14, Ui.MUTED), 14);
        activity.show(screen.page);
    }
}
