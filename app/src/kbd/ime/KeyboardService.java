package kbd.ime;

import android.inputmethodservice.InputMethodService;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.view.inputmethod.InlineSuggestionsResponse;
import android.widget.LinearLayout;
import kbd.app.Profile;
import kbd.app.Ui;
import kbd.keys.KeyboardView;
import kbd.words.Predictor;
import kbd.spatial.SpatialModel;
import kbd.spatial.RepairTracker;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

public final class KeyboardService extends InputMethodService implements KeyboardView.Listener {
    private static final String LANGUAGE = "language", MODEL = "model";
    private Profile profile;
    private Predictor predictor;
    private Typing typing;
    private KeyboardView board;
    private View gap;
    private SuggestionRow strip;
    private AutofillStrip autofill;
    private InlineSuggestionsResponse pendingAutofill;
    private final RepairTracker repairs = new RepairTracker();
    private SpatialModel nextMap;
    private int layoutIndex;
    private boolean dirty;

    @Override public void onCreate() {
        super.onCreate();
        profile = new Profile(this);
        String data = getSharedPreferences(LANGUAGE, MODE_PRIVATE).getString(MODEL, "");
        predictor = data.isEmpty() ? new Predictor() : Predictor.decode(data);
    }

    @Override public View onCreateInputView() {
        Ui ui = new Ui(this);
        LinearLayout root = ui.stack();
        root.setBackgroundColor(Ui.INK);
        strip = new SuggestionRow(this, this::accept);
        autofill = new AutofillStrip(this, strip);
        if (pendingAutofill != null) {
            autofill.show(pendingAutofill);
            pendingAutofill = null;
        }
        root.addView(autofill, MATCH_PARENT, ui.dp(Ui.STRIP_DP));
        board = new KeyboardView(this);
        board.setListener(this);
        gap = new View(this);
        root.addView(board);
        root.addView(gap);
        loadLayout();
        return root;
    }

    private void loadLayout() {
        layoutIndex = profile.current();
        nextMap = profile.model();
        repairs.reset();
        new Ui(this).sizeBoard(board, gap, profile.row(), profile.gap());
        board.setModel(profile.model());
        board.setDiagnostic(profile.diagnostic());
        render();
    }

    @Override public void onStartInput(EditorInfo info, boolean restarting) {
        super.onStartInput(info, restarting);
        pendingAutofill = null;
        repairs.reset();
        if (autofill != null) autofill.clear();
        if (board != null) board.reset();
        typing = new Typing(getCurrentInputConnection(), info, predictor, profile.incognito(), false);
        render();
    }

    @Override public void onUpdateSelection(int oldStart, int oldEnd, int start, int end,
                                            int candidatesStart, int candidatesEnd) {
        super.onUpdateSelection(oldStart, oldEnd, start, end, candidatesStart, candidatesEnd);
        if (typing == null) return;
        typing.selectionChanged(oldStart, oldEnd, start, end);
        if (isInputViewShown()) render();
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (board != null) loadLayout();
    }

    @Override public void onFinishInput() {
        pendingAutofill = null;
        repairs.reset();
        if (autofill != null) autofill.clear();
        if (board != null) board.reset();
        typing = null;
        persist();
        super.onFinishInput();
    }

    @Override public void onWindowHidden() {
        persist();
        super.onWindowHidden();
    }

    private void persist() {
        if (!dirty) return;
        getSharedPreferences(LANGUAGE, MODE_PRIVATE).edit().putString(MODEL, predictor.encode()).apply();
        dirty = false;
    }

    @Override public boolean onEvaluateFullscreenMode() { return false; }

    private void render() {
        if (board == null || typing == null) return;
        board.setShifted(typing.shifted());
        strip.render(typing.suggestions(), typing.canRedo());
    }

    private void accept(int index) {
        if (typing == null) return;
        repairs.reset();
        if (index == 0 && typing.canRedo()) typing.redo();
        else typing.accept(index);
        changed();
    }

    private void changed() {
        if (!typing.sensitive() && !profile.incognito()) dirty = true;
        render();
    }

    @Override public void key(String key, float x, float y) {
        if (typing == null) return;
        if (!typing.canLearnTouches() || typing.willUndoCompletion() || profile.incognito()) {
            repairs.reset();
        } else if (repairs.tap(nextMap, key, x, y, android.os.SystemClock.uptimeMillis())) {
            profile.rememberRepairs(layoutIndex, nextMap);
        }
        typing.key(key);
        changed();
    }

    @Override public void moveCursor(int steps) {
        if (typing == null) return;
        repairs.reset();
        typing.moveCursor(steps);
        render();
    }

    @Override public void deleteWord() {
        if (typing == null) return;
        repairs.reset();
        typing.deleteWord();
        render();
    }

    @Override public void finishDelete() {
        if (typing != null) typing.finishDelete();
        render();
    }

    @Override public InlineSuggestionsRequest onCreateInlineSuggestionsRequest(Bundle extras) {
        return AutofillStrip.request(this);
    }

    @Override public boolean onInlineSuggestionsResponse(InlineSuggestionsResponse response) {
        if (typing == null) return false;
        if (autofill != null) return autofill.show(response);
        pendingAutofill = response;
        return !response.getInlineSuggestions().isEmpty();
    }
}
