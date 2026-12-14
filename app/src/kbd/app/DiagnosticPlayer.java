package kbd.app;

import android.content.Context;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import kbd.diagnostics.DiagnosticTrace;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

/** Replays the original display decisions without applying edits to a live input connection. */
final class DiagnosticPlayer {
    private static final int INSET_DP = 12;
    private static final int CONTROLS_DP = 48;
    private static final int PROMINENT_GAP_MS = 500;
    private final Ui ui;
    private final DiagnosticTrace trace;
    private final ListView list;
    private final Timeline timeline = new Timeline();
    private final Button play;
    private final TextView offers;
    private final TextView current;
    private final Runnable tick = this::advance;
    private int index;
    private long origin;
    private boolean playing;

    DiagnosticPlayer(Context context, DiagnosticTrace trace) {
        this.trace = trace;
        ui = new Ui(context);
        list = new ListView(context);
        play = ui.button("Play", true, this::toggle);
        current = ui.label("", 16, Ui.MINT);
        offers = ui.label("", 16, Ui.BLUE);
    }

    View page(Runnable back) {
        LinearLayout page = ui.stack();
        int inset = ui.dp(INSET_DP);
        page.setPadding(inset, inset, inset, inset);
        LinearLayout controls = ui.line();
        ui.equal(controls, ui.button("Review", false, back));
        ui.equal(controls, play);
        ui.equal(controls, ui.button("Next pause", false, this::nextPause));
        page.addView(controls, MATCH_PARENT, ui.dp(CONTROLS_DP));
        ui.add(page, current, 10);
        ui.add(page, offers, 6);
        ui.add(page, ui.label("Tap an event to seek. Next pause finds gaps of "
            + PROMINENT_GAP_MS + " ms or more.", 13, Ui.MUTED), 6);
        list.setAdapter(timeline);
        list.setOnItemClickListener((parent, view, position, id) -> {
            stop();
            select(position, false);
        });
        page.addView(list, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        page.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) {
                view.removeOnAttachStateChangeListener(this);
                stop();
            }
        });
        select(0, true);
        return page;
    }

    private void nextPause() {
        stop();
        for (int offset = 1; offset <= trace.size(); offset++) {
            int i = (index + offset) % trace.size();
            if ("idleMs".equals(trace.kind(i)) && Long.parseLong(trace.field(i, 0)) >= PROMINENT_GAP_MS) {
                select(i, true);
                return;
            }
        }
        current.setText("No gaps of " + PROMINENT_GAP_MS + " ms or more");
    }

    private void toggle() {
        if (playing) {
            stop();
            return;
        }
        if (index == trace.size() - 1) select(0, true);
        playing = true;
        play.setText("Pause");
        origin = SystemClock.uptimeMillis() - trace.elapsed(index);
        advance();
    }

    private void advance() {
        if (!playing) return;
        long elapsed = SystemClock.uptimeMillis() - origin;
        int next = index;
        while (next + 1 < trace.size() && trace.elapsed(next + 1) <= elapsed) next++;
        select(next, true);
        if (index == trace.size() - 1) stop();
        else list.postDelayed(tick, trace.elapsed(index + 1) - elapsed);
    }

    private void stop() {
        list.removeCallbacks(tick);
        playing = false;
        play.setText(index == trace.size() - 1 ? "Replay" : "Play");
    }

    private void select(int position, boolean scroll) {
        index = position;
        current.setText(trace.elapsed(index) + " ms  ·  " + (index + 1) + " of " + trace.size());
        offers.setText("Suggestions  ·  " + lastOffers());
        timeline.notifyDataSetChanged();
        if (!playing) play.setText(index == trace.size() - 1 ? "Replay" : "Play");
        if (scroll) list.setSelectionFromTop(index, list.getHeight() / 3);
    }

    private String lastOffers() {
        for (int i = index; i >= 0; i--) {
            if ("pause".equals(trace.kind(i))) break;
            if ("slots".equals(trace.kind(i))) {
                return trace.field(i, 0) + "   |   " + trace.field(i, 1) + "   |   " + trace.field(i, 2);
            }
        }
        return "—";
    }

    private final class Timeline extends BaseAdapter {
        @Override public int getCount() { return trace.size(); }
        @Override public String getItem(int i) { return trace.describe(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View recycled, ViewGroup parent) {
            TextView row = recycled == null ? ui.label("", 14, Ui.TEXT) : (TextView) recycled;
            int padding = ui.dp(10);
            row.setPadding(padding, padding, padding, padding);
            row.setText(getItem(i));
            row.setTextColor("idleMs".equals(trace.kind(i)) ? Ui.MINT : Ui.TEXT);
            row.setBackgroundColor(i == index ? Ui.PANEL : Ui.INK);
            return row;
        }
    }
}
