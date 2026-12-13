package kbd.app;

import java.util.function.LongSupplier;
import java.util.Arrays;
import java.util.List;
import kbd.diagnostics.DiagnosticTrace;
import kbd.diagnostics.RetypeExamples;
import kbd.words.Edit;

/** Exists only between explicit start and review in the diagnostic test. */
public final class DiagnosticRecording {
    private static final int REDO_SLOT = 0;
    private final DiagnosticTrace trace;
    private final LongSupplier clock;
    private final RetypeExamples examples = new RetypeExamples();
    private String[] visible = {"", "", ""};
    private boolean showingOffers;
    private Runnable limit;
    private long lastRelease;
    private int fingers;
    private boolean finished;

    DiagnosticRecording(LongSupplier clock, Runnable limit) {
        this.clock = clock;
        this.limit = limit;
        trace = new DiagnosticTrace(clock.getAsLong());
    }

    public void event(String kind, String... fields) {
        append(clock.getAsLong(), kind, fields);
    }

    private void append(long time, String kind, String... fields) {
        if (finished || trace.full()) return;
        trace.add(time, kind, fields);
        if (trace.full() && limit != null) limit.run();
    }

    // Screen refreshes during a hesitation should not shorten the measured gap.
    public void pointer(long time, String action, String... fields) {
        if ("down".equals(action) || "slotDown".equals(action)) {
            if (lastRelease != 0 && time > lastRelease) {
                append(time, "idleMs", Long.toString(time - lastRelease));
            }
            lastRelease = 0;
            fingers++;
        } else if (!"flick".equals(action)) {
            fingers = "cancelAll".equals(action) ? 0 : Math.max(0, fingers - 1);
            if (fingers == 0) lastRelease = time;
        }
        append(time, action, fields);
    }

    void connected(boolean connected) {
        lastRelease = 0;
        fingers = 0;
        showingOffers = false;
        examples.resetContext();
        event(connected ? "resume" : "pause");
    }

    public void slots(String[] items, boolean redo) {
        if (finished || trace.full()) return;
        String[] shown = items.clone();
        if (redo) shown[REDO_SLOT] = "↻ Redo";
        if (showingOffers && Arrays.equals(visible, shown)) return;
        visible = shown;
        showingOffers = true;
        event("slots", shown);
    }

    void edit(String before, Edit edit) {
        if (finished || trace.full()) return;
        event("edit", edit.eventName(), Integer.toString(edit.remove), edit.insert);
        examples.observe(before, edit, visible);
    }

    public void resetContext() { examples.resetContext(); }

    void finish() {
        if (finished) return;
        examples.finish();
        event("finish");
        finished = true;
        limit = null;
    }

    DiagnosticTrace trace() { return trace; }
    List<String> examples() { return examples.words(); }
}
