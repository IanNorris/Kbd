package kbd.app;

import android.content.Context;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import java.lang.ref.WeakReference;
import java.util.UUID;
import java.util.function.Consumer;
import kbd.keys.KeyboardView;

/** Setup and the IME share one process. Only the current exercise field may receive raw taps. */
public final class PracticeSession {
    private static WeakReference<PracticeSession> current = new WeakReference<>(null);
    private final String token = "kbd.practice." + UUID.randomUUID();
    private final int row;
    private final int gap;
    private EditText editor;
    private KeyboardView.Listener listener;
    private Consumer<Boolean> status;

    PracticeSession(EditText editor, int row, int gap, KeyboardView.Listener listener,
                    Consumer<Boolean> status) {
        this.editor = editor;
        this.row = row;
        this.gap = gap;
        this.listener = listener;
        this.status = status;
    }

    void attach() {
        PracticeSession previous = current.get();
        if (previous != null && previous != this) previous.close();
        editor.setPrivateImeOptions(token);
        current = new WeakReference<>(this);
    }

    void close() {
        if (current.get() == this) current.clear();
        editor = null;
        listener = null;
        status = null;
    }

    public static PracticeSession match(Context context, EditorInfo info) {
        PracticeSession session = current.get();
        if (session == null || info == null || !session.active()) return null;
        if (!context.getPackageName().equals(info.packageName)) return null;
        return session.token.equals(info.privateImeOptions) ? session : null;
    }

    public boolean active() {
        return current.get() == this && editor != null && editor.isAttachedToWindow() && editor.isFocused();
    }

    public int row() { return row; }
    public int gap() { return gap; }

    public void connected(boolean connected) {
        if (status != null && current.get() == this) status.accept(connected && active());
    }

    public void tap(String key, float x, float y) {
        if (active() && editor.hasWindowFocus()) listener.key(key, x, y);
    }
}
