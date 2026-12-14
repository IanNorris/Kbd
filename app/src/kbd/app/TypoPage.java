package kbd.app;

import android.app.AlertDialog;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.function.Predicate;
import kbd.words.Predictor;
import kbd.words.TypoReport;
import static android.view.WindowManager.LayoutParams.FLAG_SECURE;

final class TypoPage {
    private static final int PAGE_SIZE = 16;
    private static final float DISABLED_ALPHA = 0.45f;
    private final Setup activity;
    private final Profile profile;
    private final Ui ui;
    private LinearLayout pairs;
    private TextView status;
    private Button export, clear, more;
    private TypoReport report;
    private int visible;

    TypoPage(Setup activity, Profile profile) {
        this.activity = activity;
        this.profile = profile;
        ui = new Ui(activity);
    }

    void show() {
        activity.getWindow().addFlags(FLAG_SECURE);
        LinearLayout body = ui.stack();
        int inset = ui.dp(22);
        body.setPadding(inset, inset, inset, inset);
        body.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
        ui.add(body, ui.button("Back to dictionary", false, activity::dictionary), 0);
        TextView title = ui.label("Personal typos", 28, Ui.TEXT);
        title.setAccessibilityHeading(true);
        ui.add(body, title, 18);
        ui.add(body, activity.setting("Learn personal typos", profile.learnTypos(), profile::setLearnTypos), 8);
        ui.add(body, ui.label("Fix a spelling by hand and press Space. After three consistent fixes, Kbd can offer the replacement in the centre. Tap to accept it.", 15, Ui.TEXT), 6);
        ui.add(body, ui.label("Kbd saves both spellings and a count from the first fix. Changes of mind can appear here too. Training backups include these pairs. Switching this off pauses collection and suggestions but keeps existing pairs.", 15, Ui.MUTED), 8);
        if (profile.incognito()) ui.add(body, ui.label("Incognito has paused learning.", 15, Ui.MINT), 8);
        status = ui.label("", 15, Ui.MINT);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(body, status, 14);
        export = ui.button("Export typo pairs", true, this::confirmExport);
        clear = ui.button("Clear all pairs", false, this::confirmClear);
        ui.add(body, export, 10);
        ui.add(body, clear, 8);
        pairs = ui.stack();
        ui.add(body, pairs, 8);
        more = ui.button("Show more", false, this::appendPage);
        ui.add(body, more, 8);
        ScrollView scroll = new ScrollView(activity) {
            @Override public void onWindowFocusChanged(boolean focused) {
                super.onWindowFocusChanged(focused);
                // Typing in another app can change the review while this activity is paused.
                if (focused && report != null && isAttachedToWindow()) refresh(null);
            }
        };
        scroll.addView(body);
        activity.show(scroll);
        activity.onPageBack(activity::dictionary);
        refresh(null);
    }

    private void refresh(Predicate<Predictor> edit) {
        display(null);
        new Thread(() -> {
            try {
                Predictor model = edit == null ? null : profile.editDictionary(edit);
                if (model == null) model = Predictor.decode(profile.language());
                TypoReport updated = model.typoReport();
                activity.runOnUiThread(() -> {
                    if (status.isAttachedToWindow()) display(updated);
                });
            } catch (RuntimeException failure) {
                activity.runOnUiThread(() -> status.setText("Could not load typo pairs. Reopen this page to try again."));
            }
        }, "kbd-typo-review").start();
    }

    private void display(TypoReport updated) {
        report = updated;
        pairs.removeAllViews();
        visible = 0;
        more.setVisibility(View.GONE);
        boolean available = updated != null && !updated.pairs.isEmpty();
        for (Button action : new Button[]{export, clear}) {
            action.setEnabled(available);
            action.setAlpha(available ? 1 : DISABLED_ALPHA);
        }
        if (updated == null) status.setText("Updating…");
        else if (!available) status.setText("No pairs saved yet.");
        else {
            int size = updated.pairs.size();
            status.setText(size == 1 ? "1 spelling pair" : size + " spelling pairs");
            appendPage();
        }
    }

    private void appendPage() {
        int end = Math.min(report.pairs.size(), visible + PAGE_SIZE);
        while (visible < end) {
            TypoReport.Pair pair = report.pairs.get(visible++);
            LinearLayout row = ui.line();
            String label = pair.original + " → " + pair.replacement + "  × " + pair.count;
            ui.equal(row, ui.label(label, 16, Ui.TEXT));
            Button forget = ui.button("Forget", false, () ->
                    refresh(model -> model.removeTypo(pair.original, pair.replacement)));
            forget.setContentDescription("Forget " + pair.original + " to " + pair.replacement);
            row.addView(forget);
            ui.add(pairs, row, 8);
        }
        more.setVisibility(visible == report.pairs.size() ? View.GONE : View.VISIBLE);
    }

    private void confirmClear() {
        new AlertDialog.Builder(activity).setTitle("Clear all typo pairs?")
            .setMessage("This removes every personal typo rule and its count. Your other training stays on the device.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear", (dialog, which) -> refresh(model -> {
                model.clearTypos();
                return true;
            })).show();
    }

    private void confirmExport() {
        TypoReport reviewed = report;
        new AlertDialog.Builder(activity).setTitle("Save all pairs as plain text?")
            .setMessage("Anyone with the file can read both spellings and how often you made each change. Forget private pairs first. Only share it with people you trust.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Choose file", (dialog, which) -> activity.exportTypos(reviewed.export())).show();
    }
}
