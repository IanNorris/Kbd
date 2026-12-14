package kbd.app;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.NumberFormat;
import kbd.words.PredictionTotals;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

final class PredictionInsightResults {
    private static final int SMALL_SAMPLE = 20;
    private final Ui ui;
    private final LinearLayout panel;
    private final NumberFormat percent = NumberFormat.getPercentInstance();
    private final NumberFormat number = NumberFormat.getIntegerInstance();

    PredictionInsightResults(Ui ui) {
        this.ui = ui;
        percent.setMaximumFractionDigits(1);
        panel = ui.stack();
    }

    View view() { return panel; }

    String savings(long saved) {
        return (saved > 0 ? "+" : "") + number.format(saved);
    }

    void show(PredictionTotals counts) {
        panel.removeAllViews();
        panel.setVisibility(counts.words == 0 ? View.GONE : View.VISIBLE);
        if (counts.words == 0) return;
        ui.divider(panel, 0);
        row("", "Centre", "Any slot", Ui.MUTED);
        row("Built-in", rate(counts.stockCentre, counts.words), rate(counts.stockAny, counts.words), Ui.TEXT);
        row("Personalised", rate(counts.personalCentre, counts.words), rate(counts.personalAny, counts.words), Ui.MINT);
        String sample = counts.words == 1 ? "1 word" : number.format(counts.words) + " words";
        ui.add(panel, ui.label(sample + (counts.words < SMALL_SAMPLE ? " · small sample" : " sampled")
            + "\nCentre · " + number.format(counts.centreGains) + " gained, "
            + number.format(counts.centreLosses) + " lost", 14, Ui.MUTED), 10);
    }

    private void row(String name, String centre, String any, int colour) {
        LinearLayout row = ui.line();
        row.addView(ui.label(name, 15, colour), new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.4f));
        for (String score : new String[]{centre, any}) {
            TextView value = ui.label(score, 15, colour);
            value.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            row.addView(value, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        }
        ui.add(panel, row, 6);
    }

    private String rate(int count, int total) {
        return percent.format((double) count / total);
    }
}
