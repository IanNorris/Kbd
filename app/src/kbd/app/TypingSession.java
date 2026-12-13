package kbd.app;

import android.content.Context;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import java.lang.ref.WeakReference;
import java.util.UUID;
import kbd.words.Edit;
import kbd.words.TypingStats;

/** The Setup activity and Kbd IME share a process. The editor token scopes counts to one field. */
public final class TypingSession {
    static final String SCRATCHPAD = "kbd.scratchpad";
    private static WeakReference<TypingSession> current = new WeakReference<>(null);
    private final String token = "kbd.typing-test." + UUID.randomUUID();
    private final TypingStats stats = new TypingStats();
    private DiagnosticRecording recording;
    private EditText editor;
    private Runnable update;
    private boolean connected;

    TypingSession(EditText editor) {
        this(editor, null);
    }

    TypingSession(EditText editor, DiagnosticRecording recording) {
        this.recording = recording;
        this.editor = editor;
        editor.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {}

            @Override public void onViewDetachedFromWindow(View view) {
                view.removeOnAttachStateChangeListener(this);
                close();
            }
        });
    }

    void attach(Runnable update) {
        TypingSession previous = current.get();
        if (previous != null && previous != this) previous.close();
        this.update = update;
        editor.setPrivateImeOptions(token);
        current = new WeakReference<>(this);
        update.run();
    }

    private void close() {
        if (current.get() == this) current.clear();
        if (recording != null) recording.finish();
        recording = null;
        editor = null;
        update = null;
        connected = false;
    }

    public static boolean scratchpad(Context context, EditorInfo info) {
        return info != null && context.getPackageName().equals(info.packageName)
            && SCRATCHPAD.equals(info.privateImeOptions);
    }

    public static TypingSession match(Context context, EditorInfo info) {
        TypingSession session = current.get();
        if (session == null || info == null || !session.active()) return null;
        if (!context.getPackageName().equals(info.packageName)) return null;
        return session.token.equals(info.privateImeOptions) ? session : null;
    }

    public boolean active() {
        return current.get() == this && editor != null && editor.isAttachedToWindow() && editor.isFocused();
    }

    public void connected(boolean connected) {
        boolean visible = connected && active();
        if (this.connected == visible) return;
        this.connected = visible;
        if (recording != null) recording.connected(visible);
        if (update != null) update.run();
    }

    public boolean diagnostic() { return recording != null; }

    public void pointer(long time, String action, String... fields) {
        DiagnosticRecording live = recording();
        if (live != null) live.pointer(time, action, fields);
    }

    public DiagnosticRecording recording() {
        return recording != null && connected && active() && editor.hasWindowFocus() ? recording : null;
    }

    public void record(String before, Edit edit) {
        if (!active() || !editor.hasWindowFocus()) return;
        DiagnosticRecording currentRecording = recording();
        if (currentRecording != null) currentRecording.edit(before, edit);
        int words = stats.words();
        int overrides = stats.overrides();
        stats.record(edit);
        // Background counts are shown on review. Avoid relaying character edits to the live UI.
        if (stats.words() != words || stats.overrides() != overrides) update.run();
    }

    TypingStats stats() { return stats; }
    boolean connected() { return connected; }
}
