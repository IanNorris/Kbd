package kbd.app;

import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import kbd.words.TypingStats;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

final class FreeTypingTest {
    private static final int PAGE_INSET_DP = 12;
    private static final int CONTROLS_DP = 48;
    private static final int LANDSCAPE_PANEL_DP = 214;
    private static final String EXPORT_FILENAME = "kbd-typing-stats.kbd";
    private final Setup activity;
    private final Ui ui;
    private final LiveTyping live;

    FreeTypingTest(Setup activity) {
        this.activity = activity;
        ui = new Ui(activity);
        live = new LiveTyping(activity);
    }

    void start() {
        Profile profile = new Profile(activity);
        boolean autoCorrect = profile.autoCorrect();
        boolean incognito = profile.incognito();
        EditText editor = live.editor();
        editor.setHint("Type anything");
        TypingSession session = new TypingSession(editor);
        boolean landscape = activity.getResources().getConfiguration().orientation
            == Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout page = page(landscape);
        LinearLayout overview = landscape ? ui.stack() : page;
        addLiveControls(overview, landscape, () -> review(session.stats(), autoCorrect, incognito));
        TextView status = ui.label("", 14, Ui.MUTED);
        ui.add(overview, status, 8);
        Score score = new Score(landscape);
        ui.add(overview, score.panel, 6);
        if (landscape) {
            // In a shallow window the sidebar can scroll while the editor uses the full height.
            ScrollView scroll = new ScrollView(activity);
            scroll.addView(overview);
            page.addView(scroll, ui.dp(LANDSCAPE_PANEL_DP), MATCH_PARENT);
        }
        addEditor(page, editor, landscape);

        session.attach(() -> {
            status.setText(session.connected() ? "Kbd connected · counts only · learning paused" : "Kbd disconnected · choose Kbd to count edits");
            status.setTextColor(session.connected() ? Ui.MINT : Ui.MUTED);
            score.update(session.stats());
        });
        live.hideKeyboardWhenRemoved(page);
        activity.show(page);
        live.focus(editor);
    }

    private void addLiveControls(LinearLayout body, boolean stacked, Runnable finish) {
        LinearLayout first = ui.line();
        LinearLayout last = stacked ? ui.line() : first;
        addAction(first, "Back", false, activity::home);
        Button keyboard = addAction(first, "Keyboard", false, activity::chooseKeyboard);
        keyboard.setContentDescription("Choose keyboard");
        addAction(last, "Reset", false, this::start);
        addAction(last, "Finish", true, finish);
        body.addView(first, MATCH_PARENT, ui.dp(CONTROLS_DP));
        if (stacked) {
            LinearLayout.LayoutParams row = new LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(CONTROLS_DP));
            row.topMargin = ui.dp(6);
            body.addView(last, row);
        }
    }

    private void addEditor(LinearLayout body, EditText editor, boolean landscape) {
        LinearLayout.LayoutParams space = new LinearLayout.LayoutParams(
            landscape ? 0 : MATCH_PARENT, landscape ? MATCH_PARENT : 0, 1);
        space.topMargin = landscape ? 0 : ui.dp(8);
        space.setMarginStart(landscape ? ui.dp(10) : 0);
        body.addView(editor, space);
    }

    private LinearLayout page(boolean landscape) {
        LinearLayout page = landscape ? ui.line() : ui.stack();
        int inset = ui.dp(PAGE_INSET_DP);
        page.setPadding(inset, inset, inset, inset);
        return page;
    }

    private Button addAction(LinearLayout actions, String title, boolean primary, Runnable action) {
        Button button = ui.button(title, primary, action);
        ui.equal(actions, button);
        return button;
    }

    private void review(TypingStats stats, boolean autoCorrect, boolean incognito) {
        LinearLayout body = page(false);
        LinearLayout actions = ui.line();
        addAction(actions, "Back", false, activity::home);
        addAction(actions, "New test", false, this::start);
        body.addView(actions, MATCH_PARENT, ui.dp(CONTROLS_DP));
        TextView title = ui.label("Typing test results", 28, Ui.TEXT);
        title.setAccessibilityHeading(true);
        ui.add(body, title, 16);
        ui.add(body, ui.label("Auto-correct " + onOff(autoCorrect) + "  ·  Incognito " + onOff(incognito),
            14, Ui.MUTED), 4);
        Score score = new Score(false);
        score.update(stats);
        ui.add(body, score.panel, 12);
        ui.add(body, ui.button("Export counts", true, () -> activity.exportReplay(EXPORT_FILENAME,
            stats.export() + "appVersion=" + appVersion() + "\nautoCorrect=" + autoCorrect
                + "\nincognito=" + incognito + "\n")), 12);
        String history = incognito ? "Incognito excludes saved language history."
            : "Saved language history can influence suggestions.";
        ui.add(body, ui.label("The export contains counts and test settings. Typed text is discarded on finish. "
            + "Kbd skips learning during the test. " + history, 14, Ui.MUTED), 6);

        TextView details = ui.label("What the test counted", 21, Ui.TEXT);
        details.setAccessibilityHeading(true);
        ui.add(body, details, 18);
        definition(body, "Words", stats.words(), "Word commits with Space or a suggestion tap.");
        definition(body, "Corrections", stats.corrections(),
            "Words changed automatically with Space. The correction rate is the share of committed words.");
        definition(body, "Overrides", stats.overrides(),
            "Automatic changes immediately undone with Backspace. The override rate is the share of corrections.");
        definition(body, "Suggestion taps", stats.suggestions(),
            "Words committed by tapping the suggestion strip, including taps that keep the current spelling.");
        definition(body, "Tapped corrections", stats.tappedRepairs(),
            "Suggestion taps that accepted a spelling fix. These are separate from automatic changes.");
        definition(body, "Suggestion undos", stats.suggestionUndos(),
            "Suggestion taps immediately undone with Backspace.");
        definition(body, "Kept spellings", stats.keptSpellings(),
            "Taps on the typed spelling while a correction was offered.");
        definition(body, "Centre taps", stats.centreTaps(), "Taps that committed the centre suggestion.");
        definition(body, "Backspaces", stats.backspaces(), "Single-character deletions with Backspace.");

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        activity.show(scroll);
    }

    private void definition(LinearLayout body, String name, int count, String meaning) {
        ui.add(body, ui.label(name + "   " + count, 17, Ui.TEXT), 12);
        ui.add(body, ui.label(meaning, 14, Ui.MUTED), 2);
    }

    private String appVersion() {
        try {
            return activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException unavailable) {
            return "unknown";
        }
    }

    private static String onOff(boolean enabled) { return enabled ? "on" : "off"; }

    private final class Score {
        final LinearLayout panel;
        private final TextView words;
        private final TextView corrections;
        private final TextView overrides;

        Score(boolean stacked) {
            panel = stacked ? ui.stack() : ui.line();
            GradientDrawable background = new GradientDrawable();
            background.setColor(Ui.PANEL);
            background.setCornerRadius(ui.dp(12));
            panel.setBackground(background);
            panel.setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6));
            words = metric("Words", stacked);
            corrections = metric("Correction rate", stacked);
            overrides = metric("Override rate", stacked);
        }

        private TextView metric(String name, boolean stacked) {
            LinearLayout metric = ui.stack();
            TextView title = ui.label(name, 12, Ui.MUTED);
            title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            TextView value = ui.label("", 16, Ui.TEXT);
            value.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            ui.add(metric, title, 0);
            ui.add(metric, value, 0);
            if (stacked) ui.add(panel, metric, panel.getChildCount() == 0 ? 0 : 6);
            else panel.addView(metric, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
            return value;
        }

        void update(TypingStats stats) {
            words.setText(Integer.toString(stats.words()));
            words.setContentDescription(stats.words() + " words committed");
            rate(corrections, "Correction rate", stats.correctionRate(), stats.corrections(), stats.words());
            rate(overrides, "Override rate", stats.overrideRate(), stats.overrides(), stats.corrections());
        }

        private void rate(TextView value, String name, String rate, int count, int total) {
            value.setText(rate + "\n" + count + " / " + total);
            String rateText = total == 0 ? "unavailable" : rate;
            value.setContentDescription(name + ", " + rateText + ", " + count + " of " + total);
        }
    }
}
