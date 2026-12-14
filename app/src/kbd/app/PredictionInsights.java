package kbd.app;

import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import java.text.Collator;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kbd.words.PredictionTotals;

import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static android.view.WindowManager.LayoutParams.FLAG_SECURE;

/** Settings for collecting prediction counts and reviewing them by app. */
final class PredictionInsights {
    private static final int CARD_INSET_DP = 16;
    private static final AppChoice ALL_APPS = new AppChoice("", "All apps");
    private static final PredictionTotals NO_PREDICTIONS = new PredictionTotals(0, 0, 0, 0, 0, 0, 0);

    private final Setup activity;
    private final Profile profile;
    private final InsightStore store;
    private final Ui ui;
    private final PredictionInsightResults results;
    private List<AppChoice> apps;
    private String selectedId = "";
    private Switch record;
    private TextView paused;
    private Button choose;
    private Button clear;
    private TextView empty;
    private TextView globalSavings;
    private TextView savingsLabel;
    private AlertDialog dialog;

    PredictionInsights(Setup activity, Profile profile) {
        this.activity = activity;
        this.profile = profile;
        store = new InsightStore(activity);
        ui = new Ui(activity);
        results = new PredictionInsightResults(ui);
    }

    void addSummary(LinearLayout body) {
        LinearLayout card = ui.panel(CARD_INSET_DP);
        LinearLayout header = ui.line();
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = ui.label("Prediction insights", 18, Ui.BLUE);
        title.setAccessibilityHeading(true);
        header.addView(title, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        choose = ui.button("", false, this::chooseApp);
        choose.setMaxLines(1);
        choose.setMaxWidth(ui.dp(136));
        choose.setEllipsize(TextUtils.TruncateAt.END);
        header.addView(choose);
        ui.add(card, header, 0);
        globalSavings = ui.label("", 34, Ui.MINT);
        globalSavings.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(card, globalSavings, 6);
        savingsLabel = ui.label("", 15, Ui.TEXT);
        ui.add(card, savingsLabel, 0);
        paused = ui.label("Incognito is on · counting paused", 14, Ui.MINT);
        ui.add(card, paused, 8);
        empty = ui.label("", 14, Ui.MUTED);
        ui.add(card, empty, 10);
        ui.add(card, results.view(), 10);
        ui.add(body, card, 16);
        card.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) {
                if (dialog != null) dialog.dismiss();
            }
        });
    }

    void addControls(LinearLayout body) {
        record = activity.setting("Record prediction counts", store.enabled(), enabled -> {
            store.setEnabled(enabled);
            refresh();
        });
        ui.add(body, record, 0);
        ui.add(body, ui.label("Save app identifiers and counts on this device to compare predictions by app. These stats contain no typed text.", 14, Ui.MUTED), 0);
        LinearLayout actions = ui.line();
        ui.equal(actions, ui.button("How it works", false, this::explain));
        clear = ui.button("Clear typing counts", false, this::confirmClear);
        ui.equal(actions, clear);
        ui.add(body, actions, 12);
        refresh();
    }

    private void explain() {
        showPrivate(new AlertDialog.Builder(activity)
            .setTitle("Prediction insights")
            .setMessage("The total estimates the taps saved by completions and automatic spaces. Undo cancels a saving and costs two taps. Retyping costs the discarded taps and deletion gestures.\n\n"
                + "The overall total runs without app IDs. Incognito pauses counting. Kbd excludes protected fields and Try keyboard.\n\n"
                + "With recording on, Kbd samples words you type by hand and finish with Space. It checks whether the built-in and personalised predictions offered the word before you finished, using up to three letters. It skips corrections and accepted suggestions. Per-app counts cover only recording periods. All counts stay out of backups.")
            .setPositiveButton("Done", null));
    }

    void refresh() {
        Map<String, PredictionTotals> saved = store.snapshot();
        Map<String, Long> savings = store.savingsByApp();
        boolean incognito = profile.incognito();
        paused.setVisibility(incognito ? View.VISIBLE : View.GONE);
        apps = appChoices(saved, savings);
        AppChoice selected = ALL_APPS;
        for (AppChoice app : apps) {
            if (app.id.equals(selectedId)) selected = app;
        }
        selectedId = selected.id;
        choose.setText(selected.label + "  ▾");
        choose.setContentDescription("Results for " + selected.label);
        choose.setVisibility(apps.size() > 1 ? View.VISIBLE : View.GONE);
        clear.setVisibility(!saved.isEmpty() || store.hasSavings() ? View.VISIBLE : View.GONE);
        boolean all = selected == ALL_APPS;
        if (!all) activity.getWindow().addFlags(FLAG_SECURE);
        else activity.getWindow().clearFlags(FLAG_SECURE);
        long net = all ? store.savedKeystrokes() : savings.getOrDefault(selected.id, 0L);
        globalSavings.setText(results.savings(net));
        savingsLabel.setText(all ? "Estimated net keystrokes saved" : "Estimated keystrokes saved while recording");
        PredictionTotals counts = saved.getOrDefault(selected.id, NO_PREDICTIONS);
        if (all) {
            for (PredictionTotals app : saved.values()) counts = counts.plus(app);
        }
        empty.setVisibility(counts.words == 0 && !incognito ? View.VISIBLE : View.GONE);
        empty.setText(record.isChecked() ? "Type a few words by hand and press Space to start the comparison."
            : "Turn on prediction counts below to compare personal and built-in suggestions.");
        results.show(counts);
    }

    private List<AppChoice> appChoices(Map<String, PredictionTotals> saved, Map<String, Long> savings) {
        PackageManager packages = activity.getPackageManager();
        List<AppChoice> choices = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>(saved.keySet());
        ids.addAll(savings.keySet());
        for (String id : ids) {
            String label = id;
            try {
                String installed = packages.getApplicationLabel(packages.getApplicationInfo(id, 0)).toString().trim();
                if (!installed.isEmpty()) label = installed;
            } catch (PackageManager.NameNotFoundException | SecurityException unavailable) {
                // Android may hide package details even when the app is installed.
            }
            choices.add(new AppChoice(id, label));
        }
        Collator names = Collator.getInstance();
        choices.sort((first, second) -> names.compare(first.label, second.label));
        choices.add(0, ALL_APPS);
        return choices;
    }

    private void chooseApp() {
        List<AppChoice> available = apps;
        String[] labels = new String[available.size()];
        int selected = 0;
        for (int i = 0; i < available.size(); i++) {
            AppChoice app = available.get(i);
            labels[i] = app.id.isEmpty() || app.id.equals(app.label) ? app.label : app.label + "\n" + app.id;
            if (app.id.equals(selectedId)) selected = i;
        }
        showPrivate(new AlertDialog.Builder(activity)
            .setTitle("Results for")
            .setSingleChoiceItems(labels, selected, (picker, index) -> {
                selectedId = available.get(index).id;
                picker.dismiss();
                refresh();
            })
            .setNegativeButton("Cancel", null));
    }

    private void confirmClear() {
        showPrivate(new AlertDialog.Builder(activity)
            .setTitle("Clear typing counts?")
            .setMessage("This clears the device’s keystroke savings and prediction counts for every app.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear counts", (confirmation, which) -> {
                store.clear();
                selectedId = "";
                refresh();
            }));
    }

    private void showPrivate(AlertDialog.Builder builder) {
        dialog = builder.create();
        dialog.getWindow().addFlags(FLAG_SECURE);
        dialog.setOnDismissListener(dismissed -> dialog = null);
        dialog.show();
    }

    private static final class AppChoice {
        final String id;
        final String label;

        AppChoice(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }
}
