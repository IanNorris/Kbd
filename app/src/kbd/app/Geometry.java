package kbd.app;

import android.widget.*;
import kbd.spatial.AnchorFit;

final class Geometry {
    private final Setup activity;
    private final Ui ui;
    private final Profile profile;
    private final Runnable back;
    private final BoardPage preview;
    private SeekBar row;
    private SeekBar gap;
    private TextView rowLabel;
    private TextView gapLabel;

    Geometry(Setup activity, Profile profile, Runnable back) {
        this.activity = activity;
        this.profile = profile;
        this.back = back;
        ui = new Ui(activity);
        preview = new BoardPage(activity);
    }

    void manual() { display(profile.row(), profile.gap(), "Adjust your current layout", false); }

    void preview(AnchorFit fit) {
        if (fit != null && fit.valid()) {
            float density = activity.getResources().getDisplayMetrics().density;
            display(Math.round(fit.rowHeight() / density), Math.round(fit.gap() / density),
                "A starting fit from your taps", true);
        } else {
            display(profile.row(), profile.gap(), fit == null ? "Choose your fit" :
                "Taps varied. Adjust the preview or retry.", true);
        }
    }

    private void display(int height, int bottom, String summary, boolean calibrating) {
        LinearLayout content = preview.content;
        ui.add(content, ui.label(summary, 21, Ui.TEXT), 0);
        rowLabel = ui.label("", 15, Ui.MINT);
        gapLabel = ui.label("", 15, Ui.MINT);
        row = slider(rowLabel, Profile.MIN_ROW, Profile.MAX_ROW, height);
        gap = slider(gapLabel, 0, Profile.MAX_GAP, bottom);
        LinearLayout actions = ui.line();
        ui.equal(actions, ui.button(calibrating ? "Retry grip" : "Cancel", false, () -> {
            if (calibrating) new Anchors(activity, profile, back).start();
            else back.run();
        }));
        ui.equal(actions, ui.button(calibrating ? "Practise" : "Save layout", true, () -> {
            if (calibrating) new Guided(activity, profile, back, row.getProgress(), gap.getProgress()).start();
            else save();
        }));
        ui.add(content, actions, 12);
        if (calibrating) ui.add(content, ui.label("Practice opens the Android keyboard. Select Kbd to record taps at its real position.", 14, Ui.MUTED), 10);
        resize();
        activity.show(preview.page);
        activity.onPageBack(back);
    }

    private void save() {
        profile.save(row.getProgress(), gap.getProgress(), profile.model(), profile.comparisonModel());
        back.run();
    }

    private SeekBar slider(TextView title, int min, int max, int value) {
        SeekBar bar = new SeekBar(activity);
        bar.setMin(min);
        bar.setMax(max);
        bar.setProgress(value);
        bar.setMinimumHeight(ui.dp(40));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int p, boolean fromUser) {
                if (fromUser) resize();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        ui.add(preview.content, title, 10);
        ui.add(preview.content, bar, 0);
        return bar;
    }

    private void resize() {
        rowLabel.setText("Row height   " + row.getProgress() + " dp");
        gapLabel.setText("Bottom gap   " + gap.getProgress() + " dp");
        preview.resize(row.getProgress(), gap.getProgress());
    }
}
