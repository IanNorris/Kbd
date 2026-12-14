package kbd.app;

import android.widget.LinearLayout;
import android.widget.TextView;
import kbd.words.TypingStats;

/** The typing counters and the settings captured at the start of their attempt. */
final class TypingCounts {
    private final Ui ui;
    private final String version;
    private final int layout;
    private final int row;
    private final int gap;
    private final boolean autoCorrect;
    private final boolean incognito;
    private final boolean adaptive;

    TypingCounts(Ui ui, Profile profile, String version) {
        this.ui = ui;
        this.version = version;
        layout = profile.current();
        row = profile.row();
        gap = profile.gap();
        autoCorrect = profile.autoCorrect();
        incognito = profile.incognito();
        adaptive = profile.adaptivePace();
    }

    void recordSettings(DiagnosticRecording recording) {
        recording.event("settings", version, Integer.toString(layout), Integer.toString(row),
            Integer.toString(gap), Boolean.toString(autoCorrect), Boolean.toString(incognito),
            Boolean.toString(adaptive));
    }

    String summary(TypingStats stats) {
        return "Words " + stats.words() + " · Corrections " + stats.corrections()
            + " · Overrides " + stats.overrides();
    }

    String export(TypingStats stats) {
        return stats.export() + "appVersion=" + version + "\nautoCorrect=" + autoCorrect
            + "\nadaptivePace=" + adaptive + "\nincognito=" + incognito + "\n";
    }

    void addResults(LinearLayout body, TypingStats stats, Runnable export) {
        TextView heading = ui.label("Typing counts", 19, Ui.TEXT);
        heading.setAccessibilityHeading(true);
        ui.add(body, heading, 16);
        ui.add(body, ui.label(summary(stats), 16, Ui.TEXT), 4);
        ui.add(body, ui.label("Correction rate " + stats.correctionRate()
            + " · Override rate " + stats.overrideRate(), 14, Ui.MUTED), 4);
        ui.add(body, ui.button("Export counts", false, export), 8);
        ui.add(body, ui.label("The counts export includes typing totals and test settings only.", 14, Ui.MUTED), 4);
    }

    void addDefinitions(LinearLayout body, TypingStats stats) {
        TextView heading = ui.label("What the counts measure", 19, Ui.TEXT);
        heading.setAccessibilityHeading(true);
        ui.add(body, heading, 16);
        definition(body, "Words", stats.words(), "Word commits with Space or a suggestion tap.");
        definition(body, "Corrections", stats.corrections(),
            "Words changed automatically with Space. The correction rate is the share of committed words.");
        definition(body, "Overrides", stats.overrides(),
            "Automatic changes immediately undone with Backspace. The override rate is the share of corrections.");
        definition(body, "Kept for slower typing", stats.paceProtected(),
            "Words left unchanged on Space because you typed them more slowly than usual.");
        definition(body, "Suggestion taps", stats.suggestions(),
            "Words committed by tapping the suggestion strip, including taps that keep the current spelling.");
        definition(body, "Tapped corrections", stats.tappedRepairs(), "Suggestion taps that accepted a spelling fix.");
        definition(body, "Suggestion undos", stats.suggestionUndos(),
            "Suggestion taps immediately undone with Backspace.");
        definition(body, "Kept spellings", stats.keptSpellings(),
            "Taps on the typed spelling while a correction was offered.");
        definition(body, "Centre taps", stats.centreTaps(), "Taps that committed the centre suggestion.");
        definition(body, "Backspaces", stats.backspaces(), "Single-character deletions with Backspace.");
    }

    private void definition(LinearLayout body, String name, int count, String meaning) {
        ui.add(body, ui.label(name + "   " + count, 17, Ui.TEXT), 12);
        ui.add(body, ui.label(meaning, 14, Ui.MUTED), 2);
    }
}
