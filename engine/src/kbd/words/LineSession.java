package kbd.words;

/** Only complete lines confirmed by the host in this editing session are eligible. */
final class LineSession {
    private static final char BREAK = '\n';
    private final Predictor predictor;
    private final String app;
    private Edit staged;
    private int undoSpan;
    private String confirmed = "";
    private String lastRecorded;

    LineSession(Predictor predictor, String app) {
        this.predictor = predictor;
        this.app = app;
    }

    void reset() {
        staged = null;
        undoSpan = 0;
        confirmed = "";
        lastRecorded = null;
    }

    void stage(Edit edit) {
        if (staged != null) reset();
        staged = edit;
    }

    void confirm(Edit edit, String tail, int owned) {
        if (edit == null || staged != edit) return;
        staged = null;
        // The general word model may own text from before opt-in or from a previous field visit.
        int span = Math.max(0, confirmed.length() - edit.remove) + edit.insert.length();
        if (edit.event == Edit.Event.SUGGESTION_UNDO || edit.event == Edit.Event.AUTO_OVERRIDE) {
            span = undoSpan;
        }
        undoSpan = confirmed.length();
        int start = tail.length() - Math.min(owned, span);
        // A field may already contain a partial line, or the host may have truncated the context.
        if (start > 0 || tail.length() == Editor.CONTEXT_LIMIT) {
            int boundary = tail.indexOf(BREAK, Math.max(0, start - 1));
            start = boundary < 0 ? tail.length() : boundary + 1;
        }
        confirmed = tail.substring(start);
        if ("\n".equals(edit.insert) && confirmed.endsWith("\n")) {
            record(confirmed.substring(0, confirmed.length() - 1));
        }
    }

    void finish() {
        if (staged == null) record(confirmed);
        reset();
    }

    private void record(String text) {
        int split = text.lastIndexOf(BREAK);
        if (split < 0 || text.equals(lastRecorded)) return;
        int start = text.lastIndexOf(BREAK, split - 1) + 1;
        if (predictor.observeLines(app, text.substring(start, split), text.substring(split + 1))) {
            // Backspacing and retyping Enter must not manufacture repeated observations.
            lastRecorded = text;
        }
    }

    Offer offer(String before, boolean generatedSpace) {
        if (staged != null || confirmed.isEmpty() || !before.endsWith(confirmed)) return null;
        int split = confirmed.lastIndexOf(BREAK);
        String line = confirmed.substring(split + 1);
        if (split >= 0) {
            int start = confirmed.lastIndexOf(BREAK, split - 1) + 1;
            String following = predictor.lineContinuation(app, confirmed.substring(start, split));
            if (following.length() > line.length() && following.startsWith(line)) {
                return new Offer(line, following);
            }
        }
        String next = predictor.lineContinuation(app, line);
        if (next.isEmpty()) return null;
        return new Offer(generatedSpace ? " " : "", BREAK + next);
    }

    static final class Offer {
        final String replaced;
        final String text;

        Offer(String replaced, String text) {
            this.replaced = replaced;
            this.text = text;
        }
    }
}
