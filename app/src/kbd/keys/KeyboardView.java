package kbd.keys;

import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import java.util.List;
import kbd.app.Setup;
import kbd.spatial.SpatialModel;

public final class KeyboardView extends FrameLayout {
    public interface Listener {
        // Tap coordinates are in layout units. Synthetic literals carry NaN for both axes.
        void key(String key, float x, float y);
        default void letterTap(String key, float x, float y, long tapTimeMs) {
            key(key, x, y);
        }
        default void interruptPace() {}
        void moveCursor(int steps);
        void deleteWord();
        void finishDelete();
    }

    private final KeyboardTouches touches = new KeyboardTouches(this);
    private final KeyboardDrawing drawing = new KeyboardDrawing();
    private final KeySounds keySounds;
    public interface DiagnosticListener {
        void pointer(long time, String action, String... fields);
    }

    private DiagnosticListener diagnosticListener;
    private Listener listener;
    private Runnable panelListener;
    private SpatialModel model;
    private KeyboardLayout.Mode mode = KeyboardLayout.Mode.LETTERS;
    private EmojiPanel emojiPanel;
    private boolean training;
    private boolean commaLeftOfSpace;
    private boolean shifted;
    private boolean diagnostic;
    private boolean keyHaptics;
    private int holdDelayMs;
    private SoundSettings soundSettings = SoundSettings.OFF;
    private boolean visible;
    private boolean emojiLearning;

    public KeyboardView(Context context) {
        this(context, new MelodySession());
    }

    public KeyboardView(Context context, MelodySession melodySession) {
        super(context);
        keySounds = new KeySounds(context, melodySession);
        setWillNotDraw(false);
        // A second pointer in a board gesture must not enter the newly opened emoji panel.
        setMotionEventSplittingEnabled(false);
    }

    public void setListener(Listener listener) {
        if (this.listener != listener) {
            if (mode == KeyboardLayout.Mode.EMOJI) reset();
            else touches.cancel();
        }
        this.listener = listener;
    }

    public void setModel(SpatialModel model) {
        this.model = model;
        drawing.invalidateBoundaries();
        invalidate();
    }

    public void setTraining(boolean training) {
        if (this.training == training) return;
        this.training = training;
        reset();
    }

    public void setCommaLeftOfSpace(boolean enabled) {
        if (commaLeftOfSpace == enabled) return;
        commaLeftOfSpace = enabled;
        touches.cancel();
        drawing.invalidateBoundaries();
    }

    public void setShifted(boolean shifted) {
        this.shifted = shifted;
        invalidate();
    }

    public void setDiagnostic(boolean diagnostic) {
        this.diagnostic = diagnostic;
        drawing.invalidateBoundaries();
        invalidate();
    }

    public void setKeyHaptics(boolean enabled) {
        keyHaptics = enabled;
        updateEmojiPreferences();
    }

    public void setHoldDelayMs(int millis) {
        holdDelayMs = millis;
    }

    int holdDelayMs() {
        return HoldDelay.effectiveMs(holdDelayMs, ViewConfiguration.getLongPressTimeout());
    }

    public void setKeySounds(SoundSettings settings) {
        soundSettings = settings;
        updateKeySounds();
    }

    public void disableKeySounds() {
        setKeySounds(SoundSettings.OFF);
    }

    private void updateKeySounds() {
        keySounds.configure(visible ? soundSettings : SoundSettings.OFF);
    }

    @Override
    public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (this.visible != visible) interruptPace();
        this.visible = visible;
        updateKeySounds();
    }

    public void setEmojiLearning(boolean enabled) {
        emojiLearning = enabled;
        updateEmojiPreferences();
    }

    private void updateEmojiPreferences() {
        if (mode == KeyboardLayout.Mode.EMOJI) {
            emojiPanel.updatePreferences(emojiLearning, keyHaptics);
        }
    }

    public void reset() {
        showMode(KeyboardLayout.Mode.LETTERS);
        drawing.invalidateBoundaries();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        drawing.draw(canvas, this, touches);
    }

    public void setDiagnosticListener(DiagnosticListener listener) {
        diagnosticListener = listener;
    }

    public void setPanelListener(Runnable listener) {
        panelListener = listener;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (mode == KeyboardLayout.Mode.EMOJI) return true;
        if (diagnosticListener != null) reportPointer(event);
        return touches.handle(event);
    }

    private void reportPointer(MotionEvent event) {
        String action;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                action = "down";
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                action = (event.getFlags() & MotionEvent.FLAG_CANCELED) == 0 ? "up" : "cancel";
                break;
            case MotionEvent.ACTION_CANCEL:
                action = "cancelAll";
                break;
            default:
                return;
        }
        int index = event.getActionIndex();
        float x = logicalX(event.getX(index));
        float y = logicalY(event.getY(index));
        KeyboardLayout.Key printed = KeyboardLayout.hit(keys(), x, y);
        String resolved = resolvedKey(printed, x, y);
        diagnosticListener.pointer(event.getEventTime(), action, Integer.toString(event.getPointerId(index)),
            Float.toString(x), Float.toString(y), printed == null ? "" : printed.code,
            resolved == null ? "" : resolved, mode.name());
    }

    void flick(KeyPress press) {
        if (diagnosticListener != null) {
            diagnosticListener.pointer(android.os.SystemClock.uptimeMillis(), "flick",
                press.periodFlick(), Float.toString(press.lastX), Float.toString(press.lastY));
        }
        sound(press);
        syntheticKey(press.periodFlick());
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override
    protected void onDetachedFromWindow() {
        visible = false;
        updateKeySounds();
        reset();
        super.onDetachedFromWindow();
    }

    KeyboardLayout.Mode mode() {
        return mode;
    }

    List<KeyboardLayout.Key> keys() {
        return KeyboardLayout.keys(mode, commaLeftOfSpace && !training);
    }

    boolean training() {
        return training;
    }

    boolean shifted() {
        return shifted;
    }

    boolean diagnostic() {
        return diagnostic && !training && mode == KeyboardLayout.Mode.LETTERS;
    }

    float logicalX(float x) {
        return x * KeyboardLayout.WIDTH / Math.max(1, getWidth());
    }

    float logicalY(float y) {
        return y * KeyboardLayout.HEIGHT / Math.max(1, getHeight());
    }

    KeyPress pressAt(float x, float y) {
        if (x < 0 || y < 0 || x >= KeyboardLayout.WIDTH || y >= KeyboardLayout.HEIGHT) {
            return null;
        }
        KeyboardLayout.Key physical = KeyboardLayout.hit(keys(), x, y);
        String code = resolvedKey(physical, x, y);
        return code == null ? null : new KeyPress(physical, code, x, y);
    }

    String diagnosticKey(float x, float y) {
        return resolvedKey(KeyboardLayout.hit(keys(), x, y), x, y);
    }

    private String resolvedKey(KeyboardLayout.Key physical, float x, float y) {
        String drawnKey = physical == null ? null : physical.code;
        if (training) return drawnKey == null ? KeyboardLayout.GAP : drawnKey;
        if (mode != KeyboardLayout.Mode.LETTERS) return drawnKey;
        return KeyboardLayout.resolveLetterKey(drawnKey, model, x, y);
    }

    void tap(KeyPress press, long tapTimeMs) {
        sound(press);
        if (KeyboardLayout.MODE.equals(press.code)) {
            if (training) sendKey(press.code, press.x, press.y);
            else {
                gestureHaptic(HapticFeedbackConstants.KEYBOARD_TAP);
                showMode(mode.next());
            }
            return;
        }
        if (KeyboardLayout.SYMBOL_PAGE.equals(press.code)) {
            gestureHaptic(HapticFeedbackConstants.KEYBOARD_TAP);
            showMode(mode.otherSymbolPage());
            return;
        }
        if (KeyboardLayout.SETTINGS.equals(press.code)) {
            gestureHaptic(HapticFeedbackConstants.KEYBOARD_TAP);
            openSettings();
            return;
        }
        if (KeyboardLayout.BACKSPACE.equals(press.code)) backspaceHaptic();
        else gestureHaptic(HapticFeedbackConstants.KEYBOARD_TAP);
        performClick();
        if (!training && letterKey(press)) {
            if (listener != null) listener.letterTap(press.code, press.x, press.y, tapTimeMs);
        } else {
            sendKey(press.code, press.x, press.y);
        }
    }

    void gestureHaptic(int feedback) {
        if (keyHaptics && !training) performHapticFeedback(feedback);
    }

    void backspaceHaptic() {
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    void sound(KeyPress press) {
        if (training || !soundSettings.audible() || listener == null) return;
        // Keep pitches attached to the visible keys as personalized touch boundaries shift.
        KeyboardLayout.Key key = press.physical == null
            ? KeyboardLayout.named(keys(), press.code) : press.physical;
        keySounds.play(key == null ? KeyNotes.NONE : key.note, letterKey(press));
    }

    private boolean letterKey(KeyPress press) {
        return mode == KeyboardLayout.Mode.LETTERS && press.code.length() == 1
            && Character.isLetter(press.code.charAt(0));
    }

    public void soundCompletion(int count) {
        if (!training && soundSettings.audible() && count > 0) keySounds.complete(count);
    }

    void openSettings() {
        if (training) return;
        boolean alreadyLetters = mode == KeyboardLayout.Mode.LETTERS;
        reset();
        if (alreadyLetters) notifyPanelListener();
        getContext().startActivity(new Intent(getContext(), Setup.class)
            .setAction(Intent.ACTION_APPLICATION_PREFERENCES)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
    }

    private void showMode(KeyboardLayout.Mode next) {
        touches.cancel();
        boolean changed = mode != next;
        if (mode == KeyboardLayout.Mode.EMOJI) {
            emojiPanel.close();
            emojiPanel.setVisibility(GONE);
        }
        mode = next;
        if (mode == KeyboardLayout.Mode.EMOJI) {
            if (emojiPanel == null) {
                emojiPanel = new EmojiPanel(getContext(), this::emitEmoji,
                    () -> showMode(KeyboardLayout.Mode.LETTERS), this::openSettings);
                emojiPanel.setSearchListener(this::notifyPanelListener);
                addView(emojiPanel, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            }
            emojiPanel.open(emojiLearning, keyHaptics);
            emojiPanel.setVisibility(VISIBLE);
        }
        invalidate();
        if (changed) notifyPanelListener();
    }

    private void notifyPanelListener() {
        if (panelListener != null) panelListener.run();
    }

    private void emitEmoji(String key) {
        if (mode == KeyboardLayout.Mode.EMOJI) syntheticKey(key);
    }

    void syntheticKey(String key) {
        sendKey(key, Float.NaN, Float.NaN);
    }

    void pickerKey(String key, KeyPress owner) {
        sound(owner);
        if (training) sendKey(key, owner.x, owner.y);
        else syntheticKey(key);
    }

    private void sendKey(String key, float x, float y) {
        if (listener != null) listener.key(key, x, y);
    }

    void interruptPace() {
        if (listener != null) listener.interruptPace();
    }

    void moveCursor(int steps) {
        if (listener != null) listener.moveCursor(steps);
    }

    void deleteWord() {
        if (listener != null) listener.deleteWord();
    }

    void finishDelete() {
        if (listener != null) listener.finishDelete();
    }
}
