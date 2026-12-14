package kbd.ime;

import android.os.SystemClock;
import android.text.InputType;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import java.util.ArrayDeque;
import java.util.Locale;
import kbd.app.DiagnosticRecording;
import kbd.app.InsightStore;
import kbd.app.TypingSession;
import kbd.spatial.SpatialModel;
import kbd.words.AddressBook;
import kbd.words.AddressRecorder;
import kbd.words.Edit;
import kbd.words.Editor;
import kbd.words.KeystrokeSavings;
import kbd.words.Predictor;

public final class Typing {
    private static final String SHIFT = "Shift";
    private static final String BACKSPACE = "Backspace";
    private static final String SPACE = "Space";
    private static final String ENTER = "Enter";
    private static final String REDO = "Redo";
    private static final int DOUBLE_SHIFT_MS = 300;
    private static final int MAX_EXPECTED_SELECTIONS = 24;
    private static final int SEPARATOR_LOOKAHEAD = 1;
    private static final int UNKNOWN_POSITION = -1;
    private static final int CAPS_FLAGS = InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            | InputType.TYPE_TEXT_FLAG_CAP_WORDS | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
    private static final int KEY_FLAGS = KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE;
    private final InputConnection connection;
    private final EditorInfo info;
    private final Editor editor;
    private final TypingSession test;
    private final boolean sensitive;
    private final boolean rawKeys;
    private final boolean literal;
    private final boolean address;
    private final boolean prose;
    private AddressRecorder addresses;
    private final boolean personalHistory;
    private InsightStore.SavingsSession savingsSession;
    private KeystrokeSavings savings;
    private final ArrayDeque<Integer> expectedSelections = new ArrayDeque<>();
    private boolean capsLock;
    private Boolean shiftOverride;
    private long lastShift;
    private int selectionStart;
    private int selectionEnd;

    public Typing(InputConnection connection, EditorInfo info, Predictor predictor, boolean incognito, boolean literal) {
        this(connection, info, predictor, incognito, literal, null, false);
    }

    Typing(InputConnection connection, EditorInfo info, Predictor predictor, boolean incognito,
           boolean literal, TypingSession test, boolean scratchpad) {
        this.connection = connection;
        this.info = info;
        int inputType = info == null ? InputType.TYPE_NULL : info.inputType;
        rawKeys = inputType == InputType.TYPE_NULL;
        sensitive = rawKeys || password(inputType);
        boolean text = (inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT;
        address = text && addressVariation(inputType);
        prose = text && !sensitive && !literal && !address && test == null;
        String appId = info == null ? null : info.packageName;
        boolean keepNote = KeepNotes.needsSuggestions(appId, inputType);
        boolean suppressSuggestions = (inputType & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0;
        this.literal = literal || sensitive || !text || (!address && suppressSuggestions && !keepNote);
        int options = info == null ? 0 : info.imeOptions;
        this.test = this.literal ? null : test;
        boolean allowHistory = !incognito && !this.literal
                && (options & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0;
        boolean learn = allowHistory && test == null && !scratchpad && !keepNote;
        personalHistory = learn && !this.literal;
        // Tests can read suggestions from the local profile without training on the exercise.
        boolean readOnly = ((this.test != null || scratchpad) && !this.literal && !incognito)
            || (keepNote && allowHistory);
        editor = readOnly ? Editor.withPersonalHistory(predictor, appId)
                : new Editor(predictor, appId, this.literal, learn);
        editor.setAddressMode(address);
        selectionStart = info == null ? UNKNOWN_POSITION : info.initialSelStart;
        selectionEnd = info == null ? UNKNOWN_POSITION : info.initialSelEnd;
    }

    public void key(String key) {
        key(key, null, Float.NaN, Float.NaN);
    }

    public void key(String key, SpatialModel map, float x, float y) {
        key(key, map, x, y, Editor.UNTIMED);
    }

    public void key(String key, SpatialModel map, float x, float y, long tapTimeMs) {
        if (connection == null || key == null || key.isEmpty()) {
            return;
        }
        if (SHIFT.equals(key)) {
            shift();
            return;
        }
        lastShift = 0;
        switch (key) {
            case BACKSPACE: backspace(); break;
            case SPACE: type(" ", map, x, y, Editor.UNTIMED); break;
            case ENTER: enter(); break;
            case REDO: redo(); break;
            default: type(keyText(key), map, x, y, tapTimeMs); break;
        }
    }

    public void setAutoCorrect(boolean enabled) {
        editor.setAutoCorrect(enabled);
    }

    void beginInsights(InsightSampler sampler) {
        if (personalHistory && prose && info != null) {
            editor.setPredictionObserver(sampler.observer(info.packageName));
        }
    }

    void endInsights() {
        editor.setPredictionObserver(null);
    }

    void beginSavings(InsightStore store) {
        endSavings();
        if (personalHistory && prose && info != null) {
            savingsSession = store.beginSavings(info.packageName);
            if (savingsSession != null) savings = new KeystrokeSavings();
        }
    }

    void endSavings() {
        if (savingsSession != null) savingsSession.end();
        savingsSession = null;
        savings = null;
    }

    void setLearnLines(boolean enabled) {
        boolean multiline = info != null && (info.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
        editor.setLearnLines(enabled && personalHistory && prose && multiline);
    }

    // Read-only trials can show the rules. The Editor still gates access to personal history.
    boolean allowsTypoSuggestions() { return !address && !literal; }

    void setLearnTypos(boolean enabled) {
        editor.setLearnTypos(enabled && personalHistory && prose);
    }

    public void setAdaptivePace(boolean enabled) {
        editor.setAdaptivePace(enabled);
    }

    public void interruptPace() {
        editor.interruptPace();
    }

    boolean canToggleLiteral() {
        return connection != null && !literal && !address && !selected();
    }

    boolean literalWord() { return editor.literalWord(); }

    public void toggleLiteral() {
        if (!canToggleLiteral()) return;
        if (addresses != null) addresses.reset();
        resetSavingsContext();
        editor.setLiteralWord(!literalWord());
        shiftOverride = null;
        lastShift = 0;
        DiagnosticRecording recording = test == null ? null : test.recording();
        if (recording != null) recording.event("literal", Boolean.toString(literalWord()));
    }

    void setAddressBook(AddressBook book) {
        if (!personalHistory) book = null;
        if (book != null) {
            int variation = info.inputType & InputType.TYPE_MASK_VARIATION;
            book.setOfferMailboxes(address && variation != InputType.TYPE_TEXT_VARIATION_URI);
        }
        editor.setAddressBook(book);
        addresses = book == null ? null : new AddressRecorder(book);
    }

    void finishHistory() {
        if (addresses != null) addresses.finish();
        editor.finishLines();
    }

    boolean allowsPersonalHistory() { return personalHistory; }

    public void moveCursor(int steps) {
        if (connection == null || steps == 0) {
            return;
        }
        reset();
        selectionStart = UNKNOWN_POSITION;
        selectionEnd = UNKNOWN_POSITION;
        int key = steps < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT;
        for (long remaining = Math.abs((long) steps); remaining != 0; remaining--) {
            sendKey(key);
        }
    }

    public void deleteWord() {
        if (connection == null) {
            return;
        }
        if (sensitive || selected()) {
            directBackspace();
            return;
        }
        String before = textBeforeCursor();
        if (before == null) {
            directBackspace();
            return;
        }
        KeystrokeSavings meter = savingsFor(before);
        Edit edit = editor.deleteWord(before);
        if (apply(before, edit) && meter != null) meter.deleteWord(before, edit);
    }

    public void finishDelete() {
        editor.finishDelete();
        if (savings != null) savings.finishDelete();
    }

    public void redo() {
        if (!canRedo()) {
            return;
        }
        String before = textBeforeCursor();
        if (before == null) {
            reset();
            return;
        }
        resetSavingsContext();
        apply(before, editor.redo(before));
    }

    public boolean canRedo() {
        return connection != null && !sensitive && !selected() && editor.canRedo();
    }

    public boolean shifted() {
        if (capsLock) {
            return true;
        }
        if (shiftOverride != null) {
            return shiftOverride;
        }
        if (info == null || connection == null || literal || address || literalWord()) {
            return false;
        }
        int caps = info.inputType & CAPS_FLAGS;
        return caps != 0 && connection.getCursorCapsMode(caps) != 0;
    }

    public String[] suggestions() {
        if (literal || selected() || literalWord()) {
            return emptySuggestions();
        }
        String before = textBeforeCursor();
        return before == null ? emptySuggestions() : editor.suggestions(before);
    }

    /** Only the number of additional characters crosses into audio playback. */
    public int accept(int index) {
        if (literal || selected()) return 0;
        String before = textBeforeCursor();
        if (before == null) return 0;
        KeystrokeSavings meter = savingsFor(before);
        Edit edit = editor.accept(before, index);
        boolean committed = apply(before, edit);
        if (committed && meter != null) savingsSession.record(meter.accept(before, edit));
        shiftOverride = null;
        lastShift = 0;
        return committed ? edit.completionSteps(before) : 0;
    }

    public void reset() {
        editor.reset();
        resetSavingsContext();
        if (addresses != null) addresses.reset();
        expectedSelections.clear();
        DiagnosticRecording recording = test == null ? null : test.recording();
        if (recording != null) recording.resetContext();
    }

    public boolean sensitive() {
        return sensitive;
    }

    boolean canDictate() {
        return connection != null && prose && test == null && !selected() && !literalWord();
    }

    void dictate(String transcript) {
        if (!canDictate()) return;
        if (addresses != null) addresses.reset();
        resetSavingsContext();
        String before = textBeforeCursor();
        if (before == null || literal) {
            directCommit(transcript);
        } else {
            apply(before, editor.dictate(before, transcript));
        }
        shiftOverride = null;
        lastShift = 0;
    }

    public boolean canLearnTouches() {
        return connection != null && personalHistory && !selected() && !literalWord();
    }

    public boolean willUndoCompletion() {
        return connection != null && !sensitive && !selected() && editor.willUndoCompletion();
    }

    public void selectionChanged(int oldStart, int oldEnd, int newStart, int newEnd) {
        if (newStart == newEnd && expectedSelections.contains(newStart)) {
            // A batch can report an older selection after the next key has already been sent.
            while (expectedSelections.removeFirst() != newStart) {
                // Keep later predictions for later callbacks.
            }
            return;
        }
        if (newStart != selectionStart || newEnd != selectionEnd) {
            reset();
        }
        selectionStart = newStart;
        selectionEnd = newEnd;
    }

    private void type(String text) {
        type(text, null, Float.NaN, Float.NaN, Editor.UNTIMED);
    }

    private void type(String text, SpatialModel map, float x, float y, long tapTimeMs) {
        if (rawKeys) {
            sendRawText(text);
            return;
        }
        if (sensitive || selected()) {
            directCommit(text);
            return;
        }
        String before = textBeforeCursor();
        if (before == null) {
            directCommit(text);
            return;
        }
        // Avoid a second InputConnection round trip on ordinary letter taps.
        boolean protectedWord = literalWord();
        KeystrokeSavings meter = savingsFor(before);
        boolean separator = !protectedWord && !literal && !address
            && Editor.isSpacingPunctuation(text) && whitespaceAfterCursor();
        Edit edit = editor.type(before, text, map, x, y, separator, tapTimeMs);
        boolean committed = apply(before, edit, !protectedWord, !protectedWord && tapTimeMs != Editor.UNTIMED);
        // A Space tap can explicitly pay for an already-present gap without changing the field.
        if (meter != null && (committed || (edit.remove == 0 && edit.insert.isEmpty() && " ".equals(text)))) {
            savingsSession.record(meter.type(before, edit, text));
        }
    }

    private boolean whitespaceAfterCursor() {
        CharSequence after = connection.getTextAfterCursor(SEPARATOR_LOOKAHEAD, 0);
        if (after == null || after.length() == 0) return false;
        char next = after.charAt(0);
        return Character.isWhitespace(next) || Character.isSpaceChar(next);
    }

    private void backspace() {
        if (sensitive || selected()) {
            directBackspace();
            return;
        }
        String before = textBeforeCursor();
        if (before == null) {
            directBackspace();
            return;
        }
        KeystrokeSavings meter = savingsFor(before);
        Edit edit = editor.backspace(before);
        if (apply(before, edit) && meter != null) savingsSession.record(meter.backspace(before, edit));
    }

    private KeystrokeSavings savingsFor(String before) {
        if (savings == null || literalWord()) return null;
        if (!editor.followsEdit(before)) savings.resetContext();
        return savings;
    }

    private void resetSavingsContext() {
        if (savings != null) savings.resetContext();
    }

    private void directBackspace() {
        reset();
        if (rawKeys) {
            sendKey(KeyEvent.KEYCODE_DEL);
        } else if (selected()) {
            directCommit("");
        } else if (!connection.deleteSurroundingTextInCodePoints(1, 0)) {
            sendKey(KeyEvent.KEYCODE_DEL);
        }
    }

    private void directCommit(String text) {
        reset();
        if (connection.commitText(text, 1)) {
            DiagnosticRecording recording = test == null ? null : test.recording();
            if (recording != null) recording.event("replaceSelection", text);
            expectSelection(0, text.length());
        }
    }

    private void enter() {
        if (info != null && (info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0) {
            int action = info.imeOptions & EditorInfo.IME_MASK_ACTION;
            if (info.actionLabel != null && connection.performEditorAction(info.actionId)) {
                finishHistory();
                reset();
                return;
            }
            if (action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED
                    && connection.performEditorAction(action)) {
                finishHistory();
                reset();
                return;
            }
        }
        if (rawKeys) {
            sendKey(KeyEvent.KEYCODE_ENTER);
        } else {
            type("\n");
        }
    }

    private boolean apply(String before, Edit edit) {
        return apply(before, edit, !literalWord(), false);
    }

    private boolean apply(String before, Edit edit, boolean recordAddress, boolean physicalLetter) {
        if (edit.remove == 0 && edit.insert.isEmpty()) {
            return false;
        }
        connection.beginBatchEdit();
        try {
            if (edit.remove != 0 && !connection.deleteSurroundingText(edit.remove, 0)) {
                reset();
                return false;
            }
            if (!edit.insert.isEmpty() && !connection.commitText(edit.insert, 1)) {
                if (edit.remove != 0) {
                    connection.commitText(before.substring(before.length() - edit.remove), 1);
                }
                reset();
                return false;
            }
            expectSelection(edit.remove, edit.insert.length());
            // Android can reject either half of a replacement. Only completed edits count.
            editor.confirmEdit(edit, physicalLetter);
            if (test != null) test.record(before, edit);
            if (recordAddress && addresses != null) addresses.record(before, edit);
            return true;
        } finally {
            connection.endBatchEdit();
        }
    }

    private void expectSelection(int removed, int inserted) {
        if (selectionStart < 0 || selectionEnd < 0) {
            return;
        }
        int position = Math.max(0, Math.min(selectionStart, selectionEnd) - removed + inserted);
        selectionStart = position;
        selectionEnd = position;
        if (expectedSelections.size() >= MAX_EXPECTED_SELECTIONS) {
            expectedSelections.removeFirst();
        }
        expectedSelections.addLast(position);
    }

    private String textBeforeCursor() {
        if (connection == null || sensitive) {
            return null;
        }
        CharSequence before = connection.getTextBeforeCursor(Editor.CONTEXT_LIMIT, 0);
        return before == null ? null : before.toString();
    }

    private boolean selected() {
        return selectionStart >= 0 && selectionEnd >= 0 && selectionStart != selectionEnd;
    }

    private void shift() {
        long now = SystemClock.uptimeMillis();
        if (capsLock) {
            capsLock = false;
            shiftOverride = false;
            lastShift = 0;
        } else if (lastShift != 0 && now - lastShift <= DOUBLE_SHIFT_MS) {
            capsLock = true;
            shiftOverride = null;
            lastShift = 0;
        } else {
            shiftOverride = !shifted();
            if (shiftOverride && !literal && !literalWord() && !selected()) {
                String before = textBeforeCursor();
                if (before != null) {
                    savingsFor(before);
                    editor.shiftBoundary(before);
                }
            }
            lastShift = now;
        }
    }

    private String keyText(String key) {
        if (key.codePointCount(0, key.length()) != 1 || !Character.isLetter(key.codePointAt(0))) {
            return key;
        }
        String text = shifted() ? key.toUpperCase(Locale.ROOT) : key.toLowerCase(Locale.ROOT);
        shiftOverride = null;
        return text;
    }

    private void sendRawText(String text) {
        KeyEvent[] events = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD).getEvents(text.toCharArray());
        if (events == null) {
            connection.sendKeyEvent(new KeyEvent(SystemClock.uptimeMillis(), text, KeyCharacterMap.VIRTUAL_KEYBOARD, KEY_FLAGS));
            return;
        }
        for (KeyEvent event : events) {
            connection.sendKeyEvent(KeyEvent.changeFlags(event, event.getFlags() | KEY_FLAGS));
        }
    }

    private void sendKey(int key) {
        long now = SystemClock.uptimeMillis();
        connection.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, key, 0,
                0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KEY_FLAGS));
        connection.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, key, 0,
                0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KEY_FLAGS));
    }

    private static boolean password(int type) {
        int variation = type & InputType.TYPE_MASK_VARIATION;
        int inputClass = type & InputType.TYPE_MASK_CLASS;
        return (inputClass == InputType.TYPE_CLASS_TEXT && (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD))
                || (inputClass == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD);
    }

    private static boolean addressVariation(int type) {
        int variation = type & InputType.TYPE_MASK_VARIATION;
        return variation == InputType.TYPE_TEXT_VARIATION_URI
                || variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS;
    }

    private static String[] emptySuggestions() {
        return new String[] {"", "", ""};
    }
}
