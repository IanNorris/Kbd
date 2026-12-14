package kbd.app;

import android.app.AlertDialog;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;
import kbd.words.TypingStats;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

final class LiveTyping {
    private static final int PAGE_PADDING_DP = 12;
    private static final int CONTROLS_DP = 48;
    private static final int EDITOR_PADDING_DP = 12;
    private static final int SECTION_MARGIN_DP = 8;
    private static final int LANDSCAPE_PANEL_DP = 246;
    private static final int WARNING = 0xffffbf91;

    private final Setup activity;
    private final Ui ui;
    private FrameLayout screen;
    private AlertDialog confirmation;

    LiveTyping(Setup activity) {
        this.activity = activity;
        ui = new Ui(activity);
    }

    void start() {
        activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        screen = new FrameLayout(activity);
        screen.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        screen.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
        // One container owns the editor, review and player for the lifetime of Try keyboard.
        screen.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}

            @Override public void onViewDetachedFromWindow(View view) {
                view.removeOnAttachStateChangeListener(this);
                screen = null;
                activity.onPageBack(null);
                if (confirmation != null) confirmation.dismiss();
                activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
            }
        });

        activity.show(screen);
        startAttempt("");
    }

    private void startAttempt(String prompt) {
        boolean landscape = activity.getResources().getConfiguration().orientation
            == Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout page = panel(landscape);
        LinearLayout overview = landscape ? ui.stack() : page;
        EditText editor = editor();
        TextView status = ui.label("", 14, Ui.MUTED);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        DiagnosticRecording recording = new DiagnosticRecording(SystemClock::uptimeMillis, () -> {
            status.setText("Recording limit reached · review when ready");
            status.setTextColor(WARNING);
        });
        Profile profile = new Profile(activity);
        TypingCounts counts = new TypingCounts(ui, profile, activity.appVersion());
        counts.recordSettings(recording);
        recording.event("map", profile.model().encode());
        if (!prompt.isEmpty()) recording.event("prompt", prompt);

        TypingSession session = new TypingSession(editor, recording);
        addLiveControls(overview, () -> {
            session.close();
            review(recording, counts, session.stats());
        });
        ui.add(overview, status, SECTION_MARGIN_DP);
        ui.add(overview, ui.label("Learning paused · recording cleared when you leave", 13, Ui.MUTED), 2);
        TextView score = ui.label("", 13, Ui.MUTED);
        ui.add(overview, score, 4);
        if (!prompt.isEmpty()) ui.add(overview, ui.label("Try typing “" + prompt + "”", 16, Ui.MINT), 6);

        if (landscape) {
            ScrollView sidebar = new ScrollView(activity);
            sidebar.addView(overview);
            page.addView(sidebar, ui.dp(LANDSCAPE_PANEL_DP), MATCH_PARENT);
        }
        addEditor(page, editor, landscape);

        session.attach(() -> {
            if (!recording.trace().full()) {
                String message = session.connected() ? "● Recording in memory" : "Recording paused · use Kbd";
                // Count updates can come on every word. Announce only a change in recording status.
                if (!message.contentEquals(status.getText())) {
                    status.setText(message);
                    status.setTextColor(session.connected() ? Ui.MINT : Ui.MUTED);
                }
            }
            score.setText(counts.summary(session.stats()));
        });
        hideKeyboardWhenRemoved(editor);
        show(page, activity::home);
        editor.requestFocus();
        editor.post(() -> showKeyboard(editor));
    }

    private void addLiveControls(LinearLayout overview, Runnable review) {
        LinearLayout actions = ui.line();
        ui.equal(actions, ui.button("Back", false, activity::home));
        Button keyboard = ui.button("Keyboard", false, activity::chooseKeyboard);
        keyboard.setContentDescription("Choose keyboard");
        ui.equal(actions, keyboard);
        ui.equal(actions, ui.button("Review", true, review));
        overview.addView(actions, MATCH_PARENT, ui.dp(CONTROLS_DP));
    }

    private void review(DiagnosticRecording recording, TypingCounts counts, TypingStats stats) {
        LinearLayout body = panel(false);
        LinearLayout controls = ui.line();
        ui.equal(controls, ui.button("Back", false, activity::home));
        ui.equal(controls, ui.button("Try again", false, () -> startAttempt("")));
        body.addView(controls, MATCH_PARENT, ui.dp(CONTROLS_DP));

        TextView heading = ui.label("Review recording", 26, Ui.TEXT);
        heading.setAccessibilityHeading(true);
        ui.add(body, heading, 12);
        String length = recording.trace().size() + " events";
        if (recording.trace().full()) length += " · recording limit reached";
        ui.add(body, ui.label(length, 14, Ui.MUTED), 4);
        ui.add(body, ui.button("Replay timeline", true, () -> {
            Runnable back = () -> review(recording, counts, stats);
            show(new DiagnosticPlayer(activity, recording.trace()).page(back), back);
        }), 12);
        ui.add(body, ui.button("Export diagnostic file", false, () -> confirmExport(recording)), 6);
        counts.addResults(body, stats, () -> activity.exportTypingCounts(counts.export(stats)));
        addRetries(body, recording.examples());
        counts.addDefinitions(body, stats);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        show(scroll, activity::home);
    }

    private void addRetries(LinearLayout body, List<String> examples) {
        if (examples.isEmpty()) return;
        TextView heading = ui.label("Words to try again", 19, Ui.TEXT);
        heading.setAccessibilityHeading(true);
        ui.add(body, heading, 14);
        for (String word : examples) {
            ui.add(body, ui.button("Retry “" + word + "”", false, () -> startAttempt(word)), 4);
        }
    }

    private void confirmExport(DiagnosticRecording recording) {
        if (confirmation != null) return;
        confirmation = new AlertDialog.Builder(activity)
            .setTitle("Export diagnostic file?")
            .setMessage("The unencrypted file can reveal what you typed or dictated, including deleted "
                + "text, personal suggestions, touch positions, timing and your keyboard’s touch map. "
                + "Only share it with people you trust.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Export", (dialog, which) -> {
                if (screen != null) activity.exportDiagnostic(recording.trace().export());
            })
            .create();
        confirmation.setOnDismissListener(dialog -> confirmation = null);
        confirmation.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        confirmation.show();
    }

    private LinearLayout panel(boolean landscape) {
        LinearLayout page = landscape ? ui.line() : ui.stack();
        int padding = ui.dp(PAGE_PADDING_DP);
        page.setPadding(padding, padding, padding, padding);
        return page;
    }

    private void show(View page, Runnable back) {
        if (screen == null) return;
        screen.removeAllViews();
        screen.addView(page, MATCH_PARENT, MATCH_PARENT);
        activity.onPageBack(back);
    }

    private void addEditor(LinearLayout page, EditText editor, boolean landscape) {
        LinearLayout.LayoutParams space = new LinearLayout.LayoutParams(
            landscape ? 0 : MATCH_PARENT, landscape ? MATCH_PARENT : 0, 1);
        if (landscape) space.setMarginStart(ui.dp(SECTION_MARGIN_DP));
        else space.topMargin = ui.dp(SECTION_MARGIN_DP);
        page.addView(editor, space);
    }

    private EditText editor() {
        EditText editor = new EditText(activity);
        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        editor.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            | EditorInfo.IME_FLAG_NO_ENTER_ACTION | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        editor.setSaveEnabled(false);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setTextColor(Ui.TEXT);
        editor.setHintTextColor(Ui.MUTED);
        editor.setHint("Type here");
        editor.setTextSize(20);
        int inset = ui.dp(EDITOR_PADDING_DP);
        editor.setPadding(inset, inset, inset, inset);
        GradientDrawable face = new GradientDrawable();
        face.setColor(Ui.PAPER);
        face.setCornerRadius(inset);
        editor.setBackground(face);
        return editor;
    }

    private void showKeyboard(EditText editor) {
        if (!editor.isAttachedToWindow() || !editor.hasFocus()) return;
        WindowInsetsController controller = editor.getWindowInsetsController();
        if (controller != null) controller.show(WindowInsets.Type.ime());
    }

    private void hideKeyboardWhenRemoved(View editor) {
        editor.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}

            @Override public void onViewDetachedFromWindow(View view) {
                view.removeOnAttachStateChangeListener(this);
                WindowInsetsController controller = activity.getWindow().getInsetsController();
                if (controller != null) controller.hide(WindowInsets.Type.ime());
            }
        });
    }
}
