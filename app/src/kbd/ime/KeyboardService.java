package kbd.ime;

import android.inputmethodservice.InputMethodService;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.view.inputmethod.InlineSuggestionsResponse;
import kbd.app.DiagnosticRecording;
import kbd.app.InsightStore;
import kbd.app.PracticeSession;
import kbd.app.TypingSession;
import kbd.app.Profile;
import kbd.app.Ui;
import kbd.keys.KeyboardView;
import kbd.keys.MelodySession;
import kbd.words.AddressBook;
import kbd.words.Editor;
import kbd.words.Predictor;
import kbd.spatial.SpatialModel;
import kbd.spatial.RepairTracker;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

public final class KeyboardService extends InputMethodService implements KeyboardView.Listener {
    private long generation;
    private static final String[] PRACTICE_STRIP = {"", "Practice", ""};
    private static final String[] EMPTY_STRIP = {"", "", ""};
    // The IME may rebuild its service and view while this process is still running.
    private static final MelodySession MUSIC = new MelodySession();
    private Profile profile;
    private InsightSampler insights;
    private InsightStore savings;
    private Predictor predictor;
    private Typing typing;
    private VoiceInput voice;
    private AddressBook addresses;
    private String loadedAddresses;
    private PracticeSession practice;
    private TypingSession test;
    private boolean practiceConnected;
    private KeyboardView board;
    private View gap;
    private SuggestionRow strip;
    private AutofillStrip autofill;
    private InlineSuggestionsResponse pendingAutofill;
    private final RepairTracker repairs = new RepairTracker();
    private SpatialModel visibleMap;
    private SpatialModel nextMap;
    private int layoutIndex;
    private boolean dirty;

    @Override public void onCreate() {
        super.onCreate();
        profile = new Profile(this);
        insights = new InsightSampler(this, profile);
        savings = new InsightStore(this);
        voice = new VoiceInput(this, this::render, this::dictate);
        loadHistory();
    }

    private void loadHistory() {
        generation = profile.generation();
        dirty = false;
        addresses = null;
        String data = profile.language();
        predictor = data.isEmpty() ? new Predictor() : Predictor.decode(data);
        LanguageAssets.install(this, predictor, this::render);
    }

    @Override public View onCreateInputView() {
        voice.cancel();
        if (board != null) board.disableKeySounds();
        Ui ui = new Ui(this);
        InputView root = new InputView(this, getWindow().getWindow().getWindowManager());
        root.setBackgroundColor(Ui.INK);
        strip = new SuggestionRow(this, this::accept, this::toggleLiteral);
        strip.setVoiceAction(this::toggleVoice);
        autofill = new AutofillStrip(this, strip);
        if (pendingAutofill != null) {
            autofill.show(pendingAutofill);
            pendingAutofill = null;
        }
        root.addView(autofill, MATCH_PARENT, ui.dp(Ui.STRIP_DP));
        board = new KeyboardView(this, MUSIC);
        board.setListener(this);
        board.setPanelListener(voice::cancel);
        bindDiagnosticTouches();
        gap = new View(this);
        root.addView(board);
        root.addView(gap);
        loadLayout();
        return root;
    }

    private void loadLayout() {
        board.setTraining(practice != null);
        board.setKeyHaptics(profile.keyHaptics());
        int holdDelayMs = profile.holdDelayMs();
        board.setHoldDelayMs(holdDelayMs);
        strip.setHoldDelayMs(holdDelayMs);
        updateKeySounds();
        board.setEmojiLearning(typing != null && typing.allowsPersonalHistory() && !profile.incognito());
        Ui ui = new Ui(this);
        if (practice != null) {
            ui.sizeBoard(board, gap, practice.row(), practice.gap());
            visibleMap = null;
            board.setModel(null);
            board.setDiagnostic(false);
            render();
            return;
        }
        layoutIndex = profile.current();
        nextMap = profile.model();
        // Repair learning mutates nextMap. Active taps use the same fixed map as the board.
        visibleMap = profile.model();
        repairs.reset();
        ui.sizeBoard(board, gap, profile.row(), profile.gap());
        board.setModel(visibleMap);
        board.setDiagnostic(profile.diagnostic());
        board.setCommaLeftOfSpace(profile.commaLeftOfSpace());
        updateTypingSettings();
        render();
    }

    private void endMeasurements() {
        if (typing == null) return;
        typing.endInsights();
        typing.endSavings();
    }

    @Override public void onStartInput(EditorInfo info, boolean restarting) {
        endMeasurements();
        voice.cancel();
        if (generation != profile.generation()) {
            // A restore or a dictionary edit supersedes this editor's cached vocabulary.
            typing = null;
            loadHistory();
        }
        if (typing != null && !restarting) finishHistory();
        saveAddresses();
        super.onStartInput(info, restarting);
        if (test != null) test.connected(false);
        test = TypingSession.match(this, info);
        bindDiagnosticTouches();
        PracticeSession nextPractice = info == null ? null : PracticeSession.match(this, info);
        if (nextPractice != practice) {
            connectSession(false);
            practice = nextPractice;
        }
        pendingAutofill = null;
        repairs.reset();
        if (autofill != null) autofill.clear();
        if (board != null) {
            if (!restarting) board.disableKeySounds();
            board.reset();
        }
        typing = practice == null && info != null
            ? new Typing(getCurrentInputConnection(), info, predictor, profile.incognito(), false, test,
                TypingSession.scratchpad(this, info)) : null;
        updateKeySounds();
        refreshAddressBook();
        if (board != null) board.setEmojiLearning(typing != null && typing.allowsPersonalHistory());
        updateTypingSettings();
        if (test != null && isInputViewShown()) test.connected(true);
        render();
    }

    private void updateKeySounds() {
        if (board == null) return;
        if (typing == null || typing.sensitive()) board.disableKeySounds();
        else board.setKeySounds(profile.soundSettings());
    }

    private void updateTypingSettings() {
        if (typing == null) return;
        boolean typos = profile.learnTypos() && !profile.incognito() && typing.allowsTypoSuggestions();
        predictor.setPersonalTypos(typos);
        typing.setLearnTypos(typos);
        typing.setAutoCorrect(profile.autoCorrect());
        typing.setLearnLines(profile.learnLines() && !profile.incognito());
        typing.setAdaptivePace(profile.adaptivePace() && !profile.incognito());
    }

    private void refreshAddressBook() {
        if (typing != null && typing.allowsPersonalHistory() && profile.rememberAddresses() && !profile.incognito()) {
            loadedAddresses = profile.addressHistory();
            addresses = AddressBook.decode(loadedAddresses);
            typing.setAddressBook(addresses);
        } else {
            addresses = null;
            loadedAddresses = null;
            if (typing != null) typing.setAddressBook(null);
        }
    }

    @Override public void onUpdateSelection(int oldStart, int oldEnd, int start, int end,
                                            int candidatesStart, int candidatesEnd) {
        super.onUpdateSelection(oldStart, oldEnd, start, end, candidatesStart, candidatesEnd);
        if (typing == null) return;
        if (start != oldStart || end != oldEnd) voice.cancel();
        DiagnosticRecording live = recording();
        if (live != null && (start != oldStart || end != oldEnd)) {
            live.event("selection", Integer.toString(start), Integer.toString(end));
        }
        typing.selectionChanged(oldStart, oldEnd, start, end);
        if (isInputViewShown()) render();
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        voice.cancel();
        interruptPace();
        super.onStartInputView(info, restarting);
        if (typing != null) {
            typing.beginInsights(insights);
            typing.beginSavings(savings);
        }
        if (addresses == null || profile.incognito() || !profile.rememberAddresses()
                || !profile.addressHistory().equals(loadedAddresses)) refreshAddressBook();
        connectSession(true);
        if (board != null) loadLayout();
    }

    @Override public void onFinishInputView(boolean finishingInput) {
        endMeasurements();
        voice.cancel();
        interruptPace();
        connectSession(false);
        if (board != null) {
            board.disableKeySounds();
            if (practice != null) board.reset();
        }
        super.onFinishInputView(finishingInput);
    }

    @Override public void onFinishInput() {
        endMeasurements();
        voice.cancel();
        finishHistory();
        connectSession(false);
        practice = null;
        test = null;
        bindDiagnosticTouches();
        pendingAutofill = null;
        repairs.reset();
        if (autofill != null) autofill.clear();
        if (board != null) board.reset();
        typing = null;
        updateKeySounds();
        render();
        persist();
        addresses = null;
        loadedAddresses = null;
        super.onFinishInput();
    }

    @Override public void onWindowShown() {
        super.onWindowShown();
        if (isInputViewShown()) {
            updateKeySounds();
            connectSession(true);
            if (recording() != null) render();
        }
    }

    @Override public void onWindowHidden() {
        voice.cancel();
        finishHistory();
        connectSession(false);
        if (board != null) {
            board.disableKeySounds();
            board.reset();
        }
        persist();
        super.onWindowHidden();
    }

    @Override public void onDestroy() {
        endMeasurements();
        voice.cancel();
        if (board != null) board.disableKeySounds();
        finishHistory();
        persist();
        insights.close();
        super.onDestroy();
    }

    private boolean canDictate() {
        return practice == null && test == null && typing != null && typing.canDictate();
    }

    private void toggleVoice() {
        if (isInputViewShown() && canDictate()) voice.toggle();
    }

    private void dictate(String transcript) {
        if (!isInputViewShown() || !canDictate()) return;
        repairs.reset();
        typing.dictate(transcript);
        render();
    }

    private void finishHistory() {
        if (typing != null) typing.finishHistory();
    }

    private void saveAddresses() {
        if (generation != profile.generation() || addresses == null || !profile.rememberAddresses() || profile.incognito()) return;
        // A settings change may have cleared the stored history while this editor was hidden.
        if (!profile.addressHistory().equals(loadedAddresses)) return;
        String updated = addresses.encode();
        if (!updated.equals(loadedAddresses)) {
            profile.saveAddressHistory(updated);
            loadedAddresses = updated;
        }
    }

    private void persist() {
        saveAddresses();
        if (!dirty || generation != profile.generation()) return;
        if (profile.saveLanguage(predictor.encode(), generation)) dirty = false;
    }

    @Override public boolean onEvaluateFullscreenMode() { return false; }

    private DiagnosticRecording recording() {
        return test == null ? null : test.recording();
    }

    private void bindDiagnosticTouches() {
        if (board == null) return;
        KeyboardView.DiagnosticListener listener = test != null && test.diagnostic() ? test::pointer : null;
        board.setDiagnosticListener(listener);
        strip.setDiagnosticListener(listener);
    }

    private void connectSession(boolean connected) {
        if (test != null) test.connected(connected);
        if (practice == null) return;
        boolean next = connected && practice.active();
        if (practiceConnected == next) return;
        practiceConnected = next;
        practice.connected(next);
    }

    private void render() {
        if (board == null) return;
        strip.voiceState(canDictate(), voice.active(), voice.finishing());
        if (practice != null || typing == null) {
            board.setShifted(false);
            strip.inactive(practice == null ? EMPTY_STRIP : PRACTICE_STRIP);
            return;
        }
        board.setShifted(typing.shifted());
        String[] offers = strip.render(typing);
        DiagnosticRecording live = recording();
        if (live != null) live.slots(offers, typing.canRedo());
    }

    private void toggleLiteral() {
        if (typing == null || voice.active()) return;
        repairs.reset();
        typing.toggleLiteral();
        render();
    }

    private void accept(int index) {
        if (typing == null) return;
        voice.cancel();
        repairs.reset();
        DiagnosticRecording live = recording();
        if (index == 0 && typing.canRedo()) {
            if (live != null) live.event("redo");
            typing.redo();
        } else {
            if (live != null) live.event("choose", Integer.toString(index));
            board.soundCompletion(typing.accept(index));
        }
        changed();
    }

    private void changed() {
        if (typing.allowsPersonalHistory() && !profile.incognito()) dirty = true;
        render();
    }

    @Override public void key(String key, float x, float y) {
        handleKey(key, x, y, Editor.UNTIMED);
    }

    @Override public void letterTap(String key, float x, float y, long tapTimeMs) {
        handleKey(key, x, y, tapTimeMs);
    }

    private void handleKey(String key, float x, float y, long tapTimeMs) {
        voice.cancel();
        if (practice != null) {
            if (practiceConnected && practice.active()) practice.tap(key, x, y);
            return;
        }
        if (typing == null) return;
        if (!typing.canLearnTouches() || typing.willUndoCompletion() || profile.incognito()) {
            repairs.reset();
        } else if (repairs.tap(nextMap, key, x, y, android.os.SystemClock.uptimeMillis())) {
            if (generation == profile.generation()) profile.rememberRepairs(layoutIndex, nextMap);
        }
        DiagnosticRecording live = recording();
        if (live != null) live.event("key", key, Float.toString(x), Float.toString(y),
            Boolean.toString(typing.shifted()));
        typing.key(key, visibleMap, x, y, tapTimeMs);
        changed();
    }

    @Override public void interruptPace() {
        if (typing != null) typing.interruptPace();
    }

    @Override public void moveCursor(int steps) {
        if (typing == null) return;
        voice.cancel();
        repairs.reset();
        DiagnosticRecording live = recording();
        if (live != null) live.event("move", Integer.toString(steps));
        typing.moveCursor(steps);
        render();
    }

    @Override public void deleteWord() {
        if (typing == null) return;
        voice.cancel();
        repairs.reset();
        DiagnosticRecording live = recording();
        if (live != null) live.event("deleteWord");
        typing.deleteWord();
        render();
    }

    @Override public void finishDelete() {
        DiagnosticRecording live = recording();
        if (live != null) live.event("finishDelete");
        if (typing != null) typing.finishDelete();
        render();
    }

    @Override public InlineSuggestionsRequest onCreateInlineSuggestionsRequest(Bundle extras) {
        return practice == null && test == null ? AutofillStrip.request(this) : null;
    }

    @Override public boolean onInlineSuggestionsResponse(InlineSuggestionsResponse response) {
        if (typing == null || test != null) return false;
        if (!response.getInlineSuggestions().isEmpty()) voice.cancel();
        if (autofill != null) return autofill.show(response);
        pendingAutofill = response;
        return !response.getInlineSuggestions().isEmpty();
    }
}
