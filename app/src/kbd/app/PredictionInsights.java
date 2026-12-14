package kbd.app;

import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.text.Collator;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kbd.words.PredictionTotals;

import static android.view.WindowManager.LayoutParams.FLAG_SECURE;

/** Settings for collecting prediction counts and reviewing them by app. */
final class PredictionInsights {
    private static final int PAGE_INSET_DP = 22;
    private static final int CONTROL_HEIGHT_DP = 48;
    private static final float DISABLED_ALPHA = 0.45f;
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
    private TextView appSavings;
    private AlertDialog dialog;

    PredictionInsights(Setup activity, Profile profile) {
        this.activity = activity;
        this.profile = profile;
        store = new InsightStore(activity);
        ui = new Ui(activity);
        results = new PredictionInsightResults(ui);
    }

    void show() {
        activity.getWindow().addFlags(FLAG_SECURE);
        LinearLayout body = ui.stack();
        int inset = ui.dp(PAGE_INSET_DP);
        body.setPadding(inset, inset, inset, inset);
        body.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
        ui.add(body, ui.button("Back to settings", false, activity::home), 0);
        TextView title = ui.label("Prediction insights", 28, Ui.TEXT);
        title.setAccessibilityHeading(true);
        ui.add(body, title, 18);

        TextView savingsTitle = ui.label("Estimated net keystrokes saved", 20, Ui.TEXT);
        savingsTitle.setAccessibilityHeading(true);
        ui.add(body, savingsTitle, 14);
        globalSavings = ui.label("", 25, Ui.MINT);
        globalSavings.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(body, globalSavings, 2);
        ui.add(body, ui.label("Completions and automatic spaces can save taps. Undo cancels the saving and costs two taps. Fixing the last word by hand costs the discarded taps and deletion gestures.",
            14, Ui.MUTED), 4);
        ui.add(body, ui.label("Kbd keeps this total on this device without typed text or app IDs. Incognito pauses counting.",
            14, Ui.MUTED), 4);

        record = new Switch(activity);
        record.setText("Record prediction counts");
        record.setTextSize(16);
        record.setMinHeight(ui.dp(CONTROL_HEIGHT_DP));
        record.setChecked(store.enabled());
        record.setOnCheckedChangeListener((button, enabled) -> {
            store.setEnabled(enabled);
            refresh();
        });
        ui.add(body, record, 14);
        ui.add(body, ui.label("Compare early suggestions for words you type by hand and finish with Space. This also records net savings by app. Kbd saves app IDs and counts on this device and excludes these stats from backups.",
            14, Ui.MUTED), 2);
        paused = ui.label("Counting is paused while Incognito is on.", 14, Ui.MINT);
        ui.add(body, paused, 6);

        TextView filterLabel = ui.label("Results for", 17, Ui.TEXT);
        ui.add(body, filterLabel, 16);
        choose = ui.button(ALL_APPS.label, false, this::chooseApp);
        choose.setId(View.generateViewId());
        choose.setMaxLines(2);
        choose.setEllipsize(TextUtils.TruncateAt.END);
        filterLabel.setLabelFor(choose.getId());
        ui.add(body, choose, 4);
        appSavings = ui.label("", 16, Ui.MINT);
        ui.add(body, appSavings, 8);
        empty = ui.label("", 15, Ui.MUTED);
        ui.add(body, empty, 8);
        ui.add(body, results.view(), 8);
        clear = ui.button("Clear typing counts", false, this::confirmClear);
        ui.add(body, clear, 16);

        ScrollView page = new ScrollView(activity) {
            @Override public void onWindowFocusChanged(boolean focused) {
                super.onWindowFocusChanged(focused);
                if (focused && isAttachedToWindow()) refresh();
            }
        };
        page.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) {
                if (dialog != null) dialog.dismiss();
            }
        });
        page.addView(body);
        refresh();
        activity.show(page);
    }

    private void refresh() {
        Map<String, PredictionTotals> saved = store.snapshot();
        Map<String, Long> savings = store.savingsByApp();
        long lifetime = store.savedKeystrokes();
        globalSavings.setText(results.savings(lifetime) + " · All apps");
        boolean incognito = profile.incognito();
        paused.setVisibility(incognito ? View.VISIBLE : View.GONE);
        apps = appChoices(saved, savings);
        AppChoice selected = ALL_APPS;
        for (AppChoice app : apps) {
            if (app.id.equals(selectedId)) selected = app;
        }
        selectedId = selected.id;
        choose.setText(selected.label);
        enabled(choose, apps.size() > 1);
        enabled(clear, !saved.isEmpty() || store.hasSavings());

        Long appSaved = savings.get(selected.id);
        appSavings.setVisibility(appSaved == null ? View.GONE : View.VISIBLE);
        if (appSaved != null) appSavings.setText(results.savings(appSaved) + " estimated net keystrokes saved while recording");

        PredictionTotals counts;
        if (selected == ALL_APPS) {
            counts = NO_PREDICTIONS;
            for (PredictionTotals app : saved.values()) counts = counts.plus(app);
        } else {
            counts = saved.getOrDefault(selected.id, NO_PREDICTIONS);
        }
        boolean hasResults = counts.words > 0;
        empty.setVisibility(hasResults ? View.GONE : View.VISIBLE);
        if (!hasResults) empty.setText(emptyMessage(incognito));
        results.show(counts);
    }

    private String emptyMessage(boolean incognito) {
        if (!record.isChecked()) return "Turn on recording, then type normally in an app to build up a sample.";
        if (incognito) return "Results will appear here after you type with recording active.";
        return "Type normally in an app, then return here to see your results.";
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

    private static void enabled(Button button, boolean enabled) {
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1 : DISABLED_ALPHA);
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
