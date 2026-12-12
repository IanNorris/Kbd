package kbd.app;

import android.os.SystemClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.widget.*;
import kbd.keys.KeyboardView;
import kbd.spatial.Practice;
import kbd.spatial.Trial;

final class Guided implements KeyboardView.Listener {
    private static final int MAX_TAPS = 160;
    private static final double MINIMUM_ATTEMPT = 0.7;
    private final Practice practice = new Practice();
    private final Setup activity;
    private final int row, gap;
    private final BoardPage screen;
    private final TextView counter, phrase;
    private final Button next;

    Guided(Setup activity, int row, int gap) {
        this.activity = activity;
        this.row = row;
        this.gap = gap;
        Ui ui = new Ui(activity);
        screen = new BoardPage(activity);
        screen.resize(row, gap);
        screen.board.setListener(this);
        counter = ui.label("", 15, Ui.BLUE);
        phrase = ui.label("", 25, Ui.TEXT);
        ui.add(screen.content, counter, 0);
        ui.add(screen.content, ui.label("Type by feel. Use Shift for capitals and tap Space between words. Mistakes stay hidden.", 15, Ui.MUTED), 8);
        ui.add(screen.content, phrase, 18);
        LinearLayout actions = ui.line();
        ui.equal(actions, ui.button("Retry", false, () -> { practice.retry(); update(); }));
        next = ui.button("Next", true, this::advance);
        ui.equal(actions, next);
        ui.add(screen.content, actions, 18);
    }

    void start() {
        update();
        activity.show(screen.page);
    }

    private void update() {
        Trial trial = practice.current();
        String stage = practice.evaluating() ? "Check" : "Practice";
        counter.setText(stage + "   ·   " + practice.number() + " / " + practice.total());
        SpannableString text = new SpannableString(trial.prompt());
        int progress = trial.progress();
        if (progress > 0) text.setSpan(new ForegroundColorSpan(Ui.MINT), 0, progress, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        phrase.setText(text);
        // A missing final tap must not leave a user stuck on a prompt.
        boolean ready = trial.tapCount() >= trial.prompt().length() * MINIMUM_ATTEMPT;
        next.setEnabled(ready);
        next.setAlpha(ready ? 1f : 0.4f);
        next.setText(practice.number() == practice.total() ? "Results" : "Next");
    }

    private void advance() {
        practice.next();
        if (practice.complete()) new Results(activity).review(row, gap, practice);
        else update();
    }

    @Override public void key(String key, float x, float y) {
        Trial trial = practice.current();
        if (trial == null || trial.tapCount() >= MAX_TAPS) return;
        trial.tap(key, x, y, SystemClock.uptimeMillis());
        update();
    }
    @Override public void moveCursor(int steps) {}
    @Override public void deleteWord() {}
    @Override public void finishDelete() {}
}
