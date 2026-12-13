package kbd.app;

import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

final class LiveTyping {
    private static final int PAGE_PADDING_DP = 16;
    private static final int CONTROLS_DP = 48;
    private static final int EDITOR_MARGIN_DP = 12;

    private final Setup activity;
    private final Ui ui;

    LiveTyping(Setup activity) {
        this.activity = activity;
        ui = new Ui(activity);
    }

    void start() {
        LinearLayout page = ui.stack();
        int padding = ui.dp(PAGE_PADDING_DP);
        page.setPadding(padding, padding, padding, padding);
        page.addView(controls(), MATCH_PARENT, ui.dp(CONTROLS_DP));
        ui.add(page, ui.label("Flick the dot ↑ for an apostrophe, ↓ for a comma, → for ? or ← for !",
            15, Ui.MUTED), EDITOR_MARGIN_DP);

        EditText editor = editor();
        editor.setPrivateImeOptions(TypingSession.SCRATCHPAD);
        LinearLayout.LayoutParams space = new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1);
        space.topMargin = ui.dp(EDITOR_MARGIN_DP);
        page.addView(editor, space);
        hideKeyboardWhenRemoved(page);

        activity.show(page);
        focus(editor);
    }

    private LinearLayout controls() {
        LinearLayout controls = ui.line();
        ui.equal(controls, ui.button("Back", false, activity::home));
        ui.equal(controls, ui.button("Choose keyboard", false, activity::chooseKeyboard));
        return controls;
    }

    EditText editor() {
        EditText editor = new EditText(activity);
        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        editor.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            | EditorInfo.IME_FLAG_NO_ENTER_ACTION | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        editor.setSaveEnabled(false);
        editor.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        editor.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setTextColor(Ui.TEXT);
        editor.setHintTextColor(Ui.MUTED);
        editor.setHint("Type here");
        editor.setTextSize(20);
        int inset = ui.dp(EDITOR_MARGIN_DP);
        editor.setPadding(inset, inset, inset, inset);
        GradientDrawable face = new GradientDrawable();
        face.setColor(Ui.PAPER);
        face.setCornerRadius(inset);
        editor.setBackground(face);
        return editor;
    }

    void focus(EditText editor) {
        editor.requestFocus();
        editor.post(() -> showKeyboard(editor));
    }

    private void showKeyboard(EditText editor) {
        if (!editor.isAttachedToWindow() || !editor.hasFocus()) return;
        WindowInsetsController controller = editor.getWindowInsetsController();
        if (controller != null) controller.show(WindowInsets.Type.ime());
    }

    void hideKeyboardWhenRemoved(View page) {
        page.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}

            @Override public void onViewDetachedFromWindow(View view) {
                WindowInsetsController controller = activity.getWindow().getInsetsController();
                if (controller != null) controller.hide(WindowInsets.Type.ime());
            }
        });
    }
}
