package kbd.app;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.NumberFormat;
import kbd.words.PredictionTotals;

import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

final class PredictionInsightResults {
    private static final int SMALL_SAMPLE = 20;
    private static final int CARD_INSET_DP = 12;

    private final Ui ui;
    private final LinearLayout panel;
    private final NumberFormat percent = NumberFormat.getPercentInstance();
    private final NumberFormat number = NumberFormat.getIntegerInstance();

    PredictionInsightResults(Ui ui) {
        this.ui = ui;
        percent.setMaximumFractionDigits(1);
        panel = ui.stack();
        panel.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    }

    View view() { return panel; }

    String savings(long saved) {
        return (saved > 0 ? "+" : "") + number.format(saved);
    }

    void show(PredictionTotals counts) {
        panel.removeAllViews();
        panel.setVisibility(counts.words == 0 ? View.GONE : View.VISIBLE);
        if (counts.words == 0) return;

        String sample = counts.words == 1 ? "1 word sampled" : number.format(counts.words) + " words sampled";
        ui.add(panel, ui.label(sample, 16, Ui.TEXT), 0);
        if (counts.words < SMALL_SAMPLE) {
            ui.add(panel, ui.label("Small sample. A few words can swing these percentages.", 14, Ui.MUTED), 2);
        }

        LinearLayout centre = card("Centre suggestion", true);
        metric(centre, "Stock", rate(counts.stockCentre, counts.words), true);
        metric(centre, "Personalised", rate(counts.personalCentre, counts.words), true);
        ui.add(centre, ui.label("With personalisation · " + number.format(counts.centreGains)
            + " gained, " + number.format(counts.centreLosses) + " lost", 14, Ui.MUTED), 6);

        LinearLayout anywhere = card("Any suggestion slot", false);
        metric(anywhere, "Stock", rate(counts.stockAny, counts.words), false);
        metric(anywhere, "Personalised", rate(counts.personalAny, counts.words), false);

        ui.add(panel, ui.label("Stock uses Kbd’s built-in suggestions. Personalised adds the learning saved when you started typing.",
            14, Ui.MUTED), 10);
        ui.add(panel, ui.label("Kbd checks both models on the same words using up to three letters. A match counts only before you finish the word. Accepted suggestions and automatic corrections are skipped.",
            14, Ui.MUTED), 6);
    }

    private LinearLayout card(String title, boolean primary) {
        LinearLayout card = ui.stack();
        GradientDrawable face = new GradientDrawable();
        face.setColor(Ui.PANEL);
        face.setCornerRadius(ui.dp(CARD_INSET_DP));
        card.setBackground(face);
        int inset = ui.dp(CARD_INSET_DP);
        card.setPadding(inset, inset, inset, inset);
        TextView heading = ui.label(title, primary ? 21 : 17, primary ? Ui.MINT : Ui.TEXT);
        heading.setAccessibilityHeading(true);
        ui.add(card, heading, 0);
        ui.add(panel, card, 8);
        return card;
    }

    private void metric(LinearLayout card, String label, String value, boolean primary) {
        LinearLayout line = ui.line();
        line.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = ui.label(label, 15, Ui.TEXT);
        line.addView(name, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        TextView score = ui.label(value, primary ? 18 : 15, Ui.TEXT);
        score.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        if (primary) score.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        line.addView(score, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.5f));
        ui.add(card, line, 4);
    }

    private String rate(int count, int total) {
        return percent.format((double) count / total) + "  (" + number.format(count) + " of " + number.format(total) + ")";
    }
}
