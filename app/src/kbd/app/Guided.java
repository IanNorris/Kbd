package kbd.app;

import android.graphics.Color;
import android.os.IBinder;
import android.os.SystemClock;
import android.text.InputFilter;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import kbd.keys.KeyboardView;
import kbd.spatial.Practice;
import kbd.spatial.Trial;

final class Guided implements KeyboardView.Listener {
    private static final int MAX_TAPS = 160;
    private static final double MINIMUM_ATTEMPT = 0.7;
    private final Practice practice;
    private final boolean refining;
    private final Setup activity;
    private final Profile profile;
    private final Runnable back;
    private final int row, gap;
    private final ScrollView screen;
    private final EditText editor;
    private final PracticeSession session;
    private final TextView counter, phrase, punctuation;
    private final LinearLayout keyboardSetup;
    private final Button next, showKeyboard;
    private boolean open, connected, imeVisible;

    Guided(Setup activity, Profile profile, Runnable back, int row, int gap) {
        this(activity, profile, back, row, gap, new Practice());
    }

    static Guided refine(Setup activity, Profile profile, Runnable back) {
        return new Guided(activity, profile, back, profile.row(), profile.gap(), Practice.refine(profile.model()));
    }

    private Guided(Setup activity, Profile profile, Runnable back, int row, int gap, Practice practice) {
        this.practice = practice;
        refining = practice.previousModel() != null;
        this.activity = activity;
        this.profile = profile;
        this.back = back;
        this.row = row;
        this.gap = gap;
        Ui ui = new Ui(activity);
        screen = new ScrollView(activity);
        screen.setFillViewport(true);
        LinearLayout content = ui.stack();
        int inset = ui.dp(16);
        content.setPadding(inset, ui.dp(10), inset, inset);
        screen.addView(content);

        editor = practiceEditor(activity);
        content.addView(editor, 1, 1);
        session = new PracticeSession(editor, row, gap, this, this::onConnection);
        counter = ui.label("", 15, Ui.BLUE);
        phrase = ui.label("", 25, Ui.TEXT);
        ui.add(content, counter, 0);
        String instructions = refining
            ? "Type at your usual pace. Use Shift for every capital. Your current layout stays saved."
            : "Use Shift for capitals and tap Space between words. Mistakes stay hidden.";
        ui.add(content, ui.label(instructions, 15, Ui.MUTED), 6);
        punctuation = ui.label("Hold the dot and choose ? for the question mark.", 15, Ui.MINT);
        ui.add(content, punctuation, 6);
        ui.add(content, phrase, 10);
        LinearLayout actions = ui.line();
        ui.equal(actions, ui.button("Retry", false, this::retry));
        next = ui.button("Next", true, this::advance);
        ui.equal(actions, next);
        ui.add(content, actions, 12);

        keyboardSetup = keyboardSetup(ui);
        ui.add(content, keyboardSetup, 12);
        showKeyboard = ui.button("Show keyboard", false, this::focusKeyboard);
        ui.add(content, showKeyboard, 8);

        screen.setOnApplyWindowInsetsListener((view, insets) -> {
            imeVisible = insets.isVisible(WindowInsets.Type.ime());
            updateKeyboardControls();
            return insets;
        });
        screen.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}
            @Override public void onViewDetachedFromWindow(View view) { close(); }
        });
    }

    private static EditText practiceEditor(Setup activity) {
        EditText target = new EditText(activity);
        target.setSingleLine(true);
        target.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        target.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        target.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        target.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        target.setTextColor(Color.TRANSPARENT);
        target.setBackground(null);
        target.setCursorVisible(false);
        // The session receives physical keys directly. Other IMEs may commit text here.
        target.setFilters(new InputFilter[]{(source, start, end, destination, from, to) ->
            start == end ? null : ""});
        return target;
    }

    private LinearLayout keyboardSetup(Ui ui) {
        LinearLayout setup = ui.stack();
        ui.add(setup, ui.label("Enable and choose Kbd to record practice taps.", 15, Ui.MUTED), 0);
        LinearLayout actions = ui.line();
        ui.equal(actions, ui.button("Enable Kbd", false, activity::enableKeyboard));
        ui.equal(actions, ui.button("Choose keyboard", false, activity::chooseKeyboard));
        ui.add(setup, actions, 6);
        return setup;
    }

    void start() {
        open = true;
        session.attach();
        update();
        activity.show(screen);
        activity.onPageBack(back);
        focusKeyboard();
    }

    private void onConnection(boolean value) {
        if (!open) return;
        connected = value;
        updateKeyboardControls();
        update();
    }

    private void updateKeyboardControls() {
        keyboardSetup.setVisibility(connected ? View.GONE : View.VISIBLE);
        showKeyboard.setVisibility(imeVisible ? View.GONE : View.VISIBLE);
    }

    private void focusKeyboard() {
        if (!open) return;
        editor.requestFocus();
        editor.post(() -> {
            if (!open || !editor.hasFocus()) return;
            WindowInsetsController controller = editor.getWindowInsetsController();
            if (controller != null) {
                controller.show(WindowInsets.Type.ime());
            } else {
                activity.getSystemService(InputMethodManager.class).showSoftInput(
                    editor, InputMethodManager.SHOW_IMPLICIT);
            }
        });
    }

    private void close() {
        if (!open) return;
        open = false;
        session.close();
        IBinder token = activity.getWindow().getDecorView().getWindowToken();
        if (token != null) {
            activity.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(token, 0);
        }
    }

    private void retry() {
        if (!open) return;
        practice.retry();
        update();
        focusKeyboard();
    }

    private void update() {
        Trial trial = practice.current();
        if (trial == null) return;
        String stage = practice.evaluating() ? "Check" : refining ? "Shift and inner keys" : "Practice";
        punctuation.setVisibility(trial.prompt().contains("?") ? View.VISIBLE : View.GONE);
        counter.setText(stage + "   ·   " + practice.number() + " / " + practice.total());
        SpannableString text = new SpannableString(trial.prompt());
        int progress = trial.progress();
        if (progress > 0) {
            text.setSpan(new ForegroundColorSpan(Ui.MINT), 0, progress, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        phrase.setText(text);
        // Leave room to advance when some key presses are missing.
        boolean ready = connected && trial.tapCount() >= trial.prompt().length() * MINIMUM_ATTEMPT;
        next.setEnabled(ready);
        next.setAlpha(ready ? 1f : 0.4f);
        next.setText(practice.number() == practice.total() ? "Results" : "Next");
    }

    private void advance() {
        if (!open || !connected) return;
        practice.next();
        if (practice.complete()) {
            close();
            profile.finishPractice(refining);
            new Results(activity, profile, back).review(row, gap, practice);
        } else {
            update();
            focusKeyboard();
        }
    }

    @Override public void key(String key, float x, float y) {
        if (!open || !connected || !Float.isFinite(x) || !Float.isFinite(y)) return;
        Trial trial = practice.current();
        if (trial == null || trial.tapCount() >= MAX_TAPS) return;
        trial.tap(key, x, y, SystemClock.uptimeMillis());
        update();
    }

    @Override public void moveCursor(int steps) {}
    @Override public void deleteWord() {}
    @Override public void finishDelete() {}
}
