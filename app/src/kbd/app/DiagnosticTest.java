package kbd.app;

import android.os.SystemClock;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

/** The only entry point that allows recording of keys and suggestion contents. */
final class DiagnosticTest {
    private static final int INSET_DP = 16;
    private static final int CONTROLS_DP = 48;
    private static final int WARNING = 0xffffbf91;
    private final Setup activity;
    private final Ui ui;
    private final LiveTyping live;
    private final DiagnosticExamples examples;

    DiagnosticTest(Setup activity) {
        this.activity = activity;
        ui = new Ui(activity);
        live = new LiveTyping(activity);
        examples = new DiagnosticExamples(activity);
    }

    void intro() {
        activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout body = page();
        ui.add(body, ui.label("Diagnostic test", 28, Ui.TEXT), 8);
        ui.add(body, ui.label("Anyone with the file can see what you typed, including deleted text. "
            + "Only share it with people you trust.", 18, WARNING), 16);
        ui.add(body, ui.label("Kbd records keys, touch positions, pauses, gestures, corrections and suggestions "
            + "in this test field only. The unencrypted export includes your touch map and can reveal "
            + "personal suggestions. Avoid secrets and use made-up examples.", 16, Ui.TEXT), 12);
        ui.add(body, ui.label("Learning is paused. You can review the recording before exporting it. "
            + "Leaving the test discards the recording.", 15, Ui.MUTED), 10);
        ui.add(body, ui.button("Start recording", true, () -> start("")), 18);
        ui.add(body, ui.button("Cancel", false, activity::home), 6);
        examples.prompts(body, this::start, this::intro);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        activity.show(scroll);
    }

    private LinearLayout page() {
        LinearLayout body = ui.stack();
        int inset = ui.dp(INSET_DP);
        body.setPadding(inset, inset, inset, inset);
        return body;
    }

    private void start(String prompt) {
        LinearLayout page = page();
        TextView status = ui.label("", 15, WARNING);
        EditText field = live.editor();
        field.setHint("Reproduce the problem here");
        DiagnosticRecording recording = new DiagnosticRecording(SystemClock::uptimeMillis,
            () -> status.setText("Recording full · finish to review"));
        Profile profile = new Profile(activity);
        recording.event("settings", activity.appVersion(), Integer.toString(profile.current()),
            Integer.toString(profile.row()), Integer.toString(profile.gap()),
            Boolean.toString(profile.autoCorrect()), Boolean.toString(profile.incognito()),
            Boolean.toString(profile.adaptivePace()));
        recording.event("map", profile.model().encode());
        if (!prompt.isEmpty()) recording.event("prompt", prompt);
        TypingSession session = new TypingSession(field, recording);
        LinearLayout actions = ui.line();
        ui.equal(actions, ui.button("Discard", false, activity::home));
        ui.equal(actions, ui.button("Keyboard", false, activity::chooseKeyboard));
        ui.equal(actions, ui.button("Finish", true, () -> {
            recording.finish();
            review(recording);
        }));
        page.addView(actions, MATCH_PARENT, ui.dp(CONTROLS_DP));
        ui.add(page, status, 8);
        if (!prompt.isEmpty()) ui.add(page, ui.label("Try typing  ·  " + prompt, 18, Ui.MINT), 8);
        LinearLayout.LayoutParams fill = new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1);
        fill.topMargin = ui.dp(8);
        page.addView(field, fill);
        session.attach(() -> {
            if (!recording.trace().full()) {
                status.setText(session.connected() ? "● Recording · text and taps are visible"
                    : "Paused · choose Kbd to record");
            }
        });
        live.hideKeyboardWhenRemoved(page);
        activity.show(page);
        live.focus(field);
    }

    private void review(DiagnosticRecording recording) {
        LinearLayout body = page();
        ui.add(body, ui.label("Review recording", 26, Ui.TEXT), 4);
        String length = recording.trace().size() + " events";
        if (recording.trace().full()) length += "  ·  limit reached, recording stopped early";
        ui.add(body, ui.label(length, 15, Ui.MINT), 6);
        ui.add(body, ui.label("This file reveals your typing, deleted text, suggestions and touch map. "
            + "Only share it with people you trust.", 16, WARNING), 12);
        ui.add(body, ui.button("View and replay timeline", true,
            () -> new DiagnosticPlayer(activity, recording.trace()).show(() -> review(recording))), 16);
        ui.add(body, ui.button("Export diagnostic file", false,
            () -> activity.exportDiagnostic(recording.trace().export())), 8);
        ui.add(body, ui.button("Discard recording", false, activity::home), 8);
        LinearLayout retry = ui.stack();
        examples.choices(retry, recording.examples());
        ui.add(body, retry, 8);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        activity.show(scroll);
    }
}
