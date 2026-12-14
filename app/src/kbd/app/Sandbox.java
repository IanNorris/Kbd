package kbd.app;

import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import kbd.ime.LanguageAssets;
import kbd.ime.SuggestionRow;
import kbd.ime.Typing;
import kbd.keys.KeyboardView;
import kbd.spatial.SpatialModel;
import kbd.words.Predictor;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

final class Sandbox implements KeyboardView.Listener {
    private static final int HEADER_DP = 48;
    private static final int EDITOR_MIN_DP = 48;
    private static final int EDITOR_MARGIN_DP = 12;

    private final Setup activity;
    private final Ui ui;
    private final Profile profile;
    private final Runnable back;
    private final KeyboardView keyboard;
    private final SuggestionRow strip;
    private final View gap;
    private final Scratchpad scratchpad;
    private SpatialModel visibleMap;
    private Typing typing;
    private int previousStart;
    private int previousEnd;

    Sandbox(Setup activity, Profile profile, Runnable back) {
        this.activity = activity;
        this.profile = profile;
        this.back = back;
        ui = new Ui(activity);
        keyboard = new KeyboardView(activity);
        strip = new SuggestionRow(activity, this::accept, this::toggleLiteral);
        gap = new View(activity);
        scratchpad = new Scratchpad(activity);
    }

    void start() {
        visibleMap = profile.model();
        keyboard.setModel(visibleMap);
        keyboard.setDiagnostic(profile.diagnostic());
        keyboard.setCommaLeftOfSpace(profile.commaLeftOfSpace());
        keyboard.setKeyHaptics(profile.keyHaptics());
        int holdDelayMs = profile.holdDelayMs();
        keyboard.setHoldDelayMs(holdDelayMs);
        strip.setHoldDelayMs(holdDelayMs);
        keyboard.setKeySounds(profile.soundSettings());
        keyboard.setEmojiLearning(false);
        keyboard.setListener(this);
        LinearLayout page = buildPage();
        activity.show(page);
        activity.onPageBack(back);
        scratchpad.requestFocus();

        EditorInfo info = new EditorInfo();
        Predictor predictor = new Predictor();
        typing = new Typing(scratchpad.onCreateInputConnection(info), info,
            predictor, profile.incognito(), false);
        typing.setAutoCorrect(profile.autoCorrect());
        typing.setAdaptivePace(profile.adaptivePace() && !profile.incognito());
        previousStart = scratchpad.getSelectionStart();
        previousEnd = scratchpad.getSelectionEnd();
        scratchpad.selectionChanged = this::selectionChanged;
        render();
        LanguageAssets.install(activity, predictor, () -> {
            if (keyboard.isAttachedToWindow()) render();
        });
    }

    private LinearLayout buildPage() {
        LinearLayout page = ui.stack();
        page.setBackgroundColor(Ui.INK);
        page.addView(header(), MATCH_PARENT, ui.dp(HEADER_DP));
        LinearLayout.LayoutParams editor = new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1);
        int margin = ui.dp(EDITOR_MARGIN_DP);
        editor.setMargins(margin, margin, margin, margin);
        page.addView(scratchpad, editor);
        page.addView(strip, MATCH_PARENT, ui.dp(Ui.STRIP_DP));
        page.addView(keyboard, MATCH_PARENT, 0);
        page.addView(gap, MATCH_PARENT, 0);
        ui.sizeBoard(keyboard, gap, profile.row(), profile.gap());
        page.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop,
            oldRight, oldBottom) -> {
                int height = bottom - top;
                if (height != oldBottom - oldTop) sizeBoard(height);
            });
        return page;
    }

    private LinearLayout header() {
        LinearLayout header = ui.line();
        header.setGravity(Gravity.CENTER_VERTICAL);
        int inset = ui.dp(EDITOR_MARGIN_DP);
        header.setPadding(inset, 0, inset, 0);
        header.addView(ui.button("Back", false, back), WRAP_CONTENT, MATCH_PARENT);
        LinearLayout.LayoutParams title = new LinearLayout.LayoutParams(0, MATCH_PARENT, 1);
        title.leftMargin = inset;
        header.addView(ui.label("In-app preview", 21, Ui.TEXT), title);
        return header;
    }

    private void sizeBoard(int height) {
        ui.sizeBoard(keyboard, gap, profile.row(), profile.gap());
        int available = Math.max(0, height - ui.dp(HEADER_DP + Ui.STRIP_DP
            + EDITOR_MIN_DP + 2 * EDITOR_MARGIN_DP));
        int keyboardHeight = capHeight(keyboard, available);
        capHeight(gap, available - keyboardHeight);
    }

    private int capHeight(View view, int available) {
        int height = view.getLayoutParams().height;
        if (height > available) {
            view.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, available));
        }
        return Math.min(height, available);
    }

    private void render() {
        keyboard.setShifted(typing.shifted());
        strip.render(typing);
    }

    private void toggleLiteral() {
        typing.toggleLiteral();
        render();
    }

    private void selectionChanged() {
        int start = scratchpad.getSelectionStart();
        int end = scratchpad.getSelectionEnd();
        typing.selectionChanged(previousStart, previousEnd, start, end);
        previousStart = start;
        previousEnd = end;
        render();
    }

    private void accept(int index) {
        if (index == 0 && typing.canRedo()) typing.redo();
        else keyboard.soundCompletion(typing.accept(index));
        render();
    }

    @Override public void key(String key, float x, float y) {
        typing.key(key, visibleMap, x, y);
        render();
    }

    @Override public void letterTap(String key, float x, float y, long tapTimeMs) {
        typing.key(key, visibleMap, x, y, tapTimeMs);
        render();
    }

    @Override public void interruptPace() {
        if (typing != null) typing.interruptPace();
    }

    @Override public void moveCursor(int steps) {
        typing.moveCursor(steps);
        render();
    }

    @Override public void deleteWord() {
        typing.deleteWord();
        render();
    }

    @Override public void finishDelete() {
        typing.finishDelete();
        render();
    }

    private static final class Scratchpad extends EditText {
        private Runnable selectionChanged;

        Scratchpad(Setup activity) {
            super(activity);
            Ui ui = new Ui(activity);
            setShowSoftInputOnFocus(false);
            setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            setImeOptions(EditorInfo.IME_FLAG_NO_ENTER_ACTION);
            setGravity(Gravity.TOP | Gravity.START);
            setTextColor(Ui.TEXT);
            setHintTextColor(Ui.MUTED);
            setHint("Try the dot key. Tap for a full stop, flick down for a comma or up for an apostrophe.");
            setTextSize(20);
            setSaveEnabled(false);
            int inset = ui.dp(EDITOR_MARGIN_DP);
            setPadding(inset, inset, inset, inset);
            GradientDrawable face = new GradientDrawable();
            face.setColor(Ui.PAPER);
            face.setCornerRadius(inset);
            setBackground(face);
        }

        @Override
        protected void onSelectionChanged(int start, int end) {
            super.onSelectionChanged(start, end);
            if (selectionChanged == null) return;
            // Local editor callbacks can arrive before the edit transaction finishes.
            removeCallbacks(selectionChanged);
            post(selectionChanged);
        }
    }
}
