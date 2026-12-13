package kbd.app;

import kbd.diagnostics.DiagnosticTrace;
import kbd.words.Editor;
import kbd.words.Predictor;

public final class DiagnosticRecordingTest {
    public static void main(String[] args) {
        punctuationHesitation();
        twoThumbsAndPauses();
        visibleSelectionAndUndo();
        literalMode();
        stopAtLimit();
    }

    private static void punctuationHesitation() {
        DiagnosticRecording recording = new DiagnosticRecording(() -> 100, () -> {});
        recording.connected(true);
        recording.pointer(200, "down", "0", "2.5", "2.5", "D", "F", "LETTERS");
        recording.pointer(250, "up", "0");
        recording.slots(new String[]{"one", "two", "three"}, false);
        recording.slots(new String[]{"one", "two", "three"}, false);
        recording.pointer(1830, "down", "0", "8.5", "4.5", ".", ".", "LETTERS");
        recording.pointer(1940, "up", "0");
        recording.pointer(1941, "flick", ",");
        recording.event("key", ",", "NaN", "NaN", "false");
        recording.finish();
        String data = recording.trace().export();
        recording.event("key", "ignored");
        assert data.equals(recording.trace().export());
        DiagnosticTrace trace = DiagnosticTrace.decode(data);
        assert trace.size() == 10;
        assert trace.field(1, 3).equals("D") && trace.field(1, 4).equals("F");
        assert trace.kind(4).equals("idleMs") && trace.field(4, 0).equals("1580");
        assert trace.elapsed(5) == 1730;
        assert trace.kind(7).equals("flick") && trace.field(7, 0).equals(",");
        assert trace.kind(9).equals("finish");
    }

    private static void twoThumbsAndPauses() {
        DiagnosticRecording recording = new DiagnosticRecording(() -> 0, () -> {});
        recording.pointer(100, "down", "0");
        recording.pointer(120, "down", "1");
        recording.pointer(180, "up", "0");
        recording.pointer(190, "down", "0");
        recording.pointer(200, "cancelAll");
        recording.pointer(220, "slotDown", "1", "hello");
        recording.pointer(265, "slotUp", "1", "hello");
        recording.connected(false);
        recording.connected(true);
        recording.pointer(4000, "down", "0");
        assert recording.trace().size() == 11;
        assert recording.trace().kind(5).equals("idleMs");
        assert recording.trace().field(5, 0).equals("20");
        assert recording.trace().kind(10).equals("down");
    }

    private static void visibleSelectionAndUndo() {
        Editor editor = new Editor(new Predictor(), "test", false, false);
        DiagnosticRecording recording = new DiagnosticRecording(() -> 0, () -> {});
        String[] shown = editor.suggestions("dont");
        recording.slots(shown, false);
        recording.event("choose", "1");
        recording.edit("dont", editor.accept("dont", 1));
        recording.edit("don't", editor.backspace("don't"));
        recording.slots(shown, true);
        assert recording.trace().field(0, 1).equals("don't");
        assert recording.trace().field(2, 0).equals("TAPPED_REPAIR");
        assert recording.trace().field(3, 0).equals("SUGGESTION_UNDO");
        assert recording.trace().field(3, 2).equals("dont");
        assert recording.trace().field(4, 0).equals("↻ Redo");
    }

    private static void literalMode() {
        DiagnosticRecording recording = new DiagnosticRecording(() -> 0, () -> {});
        recording.event("literal", "true");
        DiagnosticTrace trace = DiagnosticTrace.decode(recording.trace().export());
        assert trace.describe(0).contains("Literal word");
        assert trace.field(0, 0).equals("true");
    }

    private static void stopAtLimit() {
        int[] stops = {0};
        DiagnosticRecording recording = new DiagnosticRecording(() -> 0, () -> stops[0]++);
        for (int event = 0; event <= DiagnosticTrace.MAX_EVENTS; event++) recording.event("key", "e");
        recording.finish();
        assert recording.trace().full() && stops[0] == 1;
    }
}
