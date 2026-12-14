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
import java.util.List;
import java.util.Map;
import kbd.words.PredictionTotals;

import static android.view.WindowManager.LayoutParams.FLAG_SECURE;

/** Settings for collecting prediction counts and reviewing them by app. */
final class PredictionInsights {
    private static final int PAGE_INSET_DP = 22;
    private static final int CONTROL_HEIGHT_DP = 48;
    private static final float DISABLED_ALPHA = 0.45f;
    private static final AppChoice ALL_APPS = new AppChoice("", "All apps");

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
        ui.add(body, ui.label("Compare early suggestions for words you type by hand and finish with Space.",
            15, Ui.MUTED), 6);

        record = new Switch(activity);
        record.setText("Record prediction counts");
        record.setTextSize(16);
        record.setMinHeight(ui.dp(CONTROL_HEIGHT_DP));
        record.setChecked(store.enabled());
        record.setOnCheckedChangeListener((button, enabled) -> {
            store.setEnabled(enabled);
            refresh();
        });
        ui.add(body, record, 10);
        ui.add(body, ui.label("This feature saves app IDs and counts on this device. It saves no typed text. Incognito pauses counting. Backups exclude these stats.",
            14, Ui.MUTED), 2);
        paused = ui.label("Recording is paused while Incognito is on.", 14, Ui.MINT);
        ui.add(body, paused, 6);

        TextView filterLabel = ui.label("Results for", 17, Ui.TEXT);
        ui.add(body, filterLabel, 16);
        choose = ui.button(ALL_APPS.label, false, this::chooseApp);
        choose.setId(View.generateViewId());
        choose.setMaxLines(2);
        choose.setEllipsize(TextUtils.TruncateAt.END);
        filterLabel.setLabelFor(choose.getId());
        ui.add(body, choose, 4);
        empty = ui.label("", 15, Ui.MUTED);
        ui.add(body, empty, 8);
        ui.add(body, results.view(), 8);
        clear = ui.button("Clear prediction counts", false, this::confirmClear);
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
        boolean incognito = profile.incognito();
        paused.setVisibility(incognito && record.isChecked() ? View.VISIBLE : View.GONE);
        apps = appChoices(saved);
        AppChoice selected = ALL_APPS;
        for (AppChoice app : apps) {
            if (app.id.equals(selectedId)) selected = app;
        }
        selectedId = selected.id;
        choose.setText(selected.label);
        enabled(choose, apps.size() > 1);
        enabled(clear, !saved.isEmpty());

        PredictionTotals counts;
        if (selected == ALL_APPS) {
            counts = new PredictionTotals(0, 0, 0, 0, 0, 0, 0);
            for (PredictionTotals app : saved.values()) counts = counts.plus(app);
        } else {
            counts = saved.get(selected.id);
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

    private List<AppChoice> appChoices(Map<String, PredictionTotals> saved) {
        PackageManager packages = activity.getPackageManager();
        List<AppChoice> choices = new ArrayList<>();
        for (Map.Entry<String, PredictionTotals> entry : saved.entrySet()) {
            if (entry.getValue().words == 0) continue;
            String id = entry.getKey();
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
            .setTitle("Clear prediction counts?")
            .setMessage("This deletes the prediction counts for every app.")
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
