package kbd.app;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

final class SettingsHome {
    private static final int PAGE_INSET_DP = 20;
    private final Setup activity;
    private final Profile profile;
    private final Ui ui;
    private final PredictionInsights insights;

    SettingsHome(Setup activity, Profile profile) {
        this.activity = activity;
        this.profile = profile;
        ui = new Ui(activity);
        insights = new PredictionInsights(activity, profile);
    }

    void show() {
        LinearLayout body = ui.stack();
        int inset = ui.dp(PAGE_INSET_DP);
        body.setPadding(inset, inset, inset, inset);
        body.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
        ui.add(body, header(), 0);
        insights.addSummary(body);
        section(body, "Settings");
        LinearLayout pages = ui.panel(0);
        ui.add(body, pages, 8);
        link(pages, "Layout and setup", activity::layouts);
        link(pages, "Typing and prediction", () -> new TypingSettings(activity, profile).show());
        link(pages, "Personal dictionary", activity::dictionary);
        link(pages, "Musical keys", () -> new MusicalKeysPage(activity, profile).show());
        link(pages, "Voice typing", () -> new VoiceSettings(activity).show());
        link(pages, "Backup and restore", activity::backup);
        section(body, "Privacy");
        ui.add(body, activity.setting("Incognito · pause local training", profile.incognito(), value -> {
            profile.setIncognito(value);
            insights.refresh();
        }), 4);
        insights.addControls(body);
        ui.add(body, ui.label("Kbd " + activity.appVersion(), 13, Ui.MUTED), 18);
        ScrollView page = new ScrollView(activity) {
            @Override public void onWindowFocusChanged(boolean focused) {
                super.onWindowFocusChanged(focused);
                if (focused && isAttachedToWindow()) insights.refresh();
            }
        };
        page.addView(body);
        activity.show(page);
    }

    private LinearLayout header() {
        LinearLayout header = ui.line();
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = ui.label("Kbd", 32, Ui.TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setAccessibilityHeading(true);
        header.addView(title, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        Button test = ui.button("Try keyboard", true, () -> new LiveTyping(activity).start());
        test.setPaddingRelative(ui.dp(20), 0, ui.dp(20), 0);
        header.addView(test);
        return header;
    }

    private void section(LinearLayout body, String name) {
        TextView label = ui.label(name, 17, Ui.BLUE);
        label.setAccessibilityHeading(true);
        ui.add(body, label, 20);
    }

    private void link(LinearLayout group, String title, Runnable open) {
        if (group.getChildCount() > 0) ui.divider(group, 16);
        LinearLayout row = ui.line();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(ui.dp(52));
        int pad = ui.dp(16);
        row.setPadding(pad, ui.dp(4), pad, ui.dp(4));
        row.setBackgroundResource(android.R.drawable.list_selector_background);
        row.setFocusable(true);
        row.setContentDescription(title);
        row.setOnClickListener(v -> open.run());
        row.addView(ui.label(title, 17, Ui.TEXT), new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        TextView arrow = ui.label("›", 24, Ui.BLUE);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(arrow);
        ui.add(group, row, 0);
    }
}
