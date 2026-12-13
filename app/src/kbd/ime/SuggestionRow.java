package kbd.ime;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import kbd.keys.KeyboardView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.IntConsumer;
import kbd.app.Ui;

public final class SuggestionRow extends LinearLayout {
    private static final int CENTER = 1, COUNT = 3;
    private final TextView[] slots = new TextView[COUNT];

    public SuggestionRow(Context context, IntConsumer accept) {
        super(context);
        Ui ui = new Ui(context);
        setBackgroundColor(Ui.PAPER);
        for (int index = 0; index < COUNT; index++) {
            final int slot = index;
            TextView text = ui.label("", 16, slot == CENTER ? Ui.BLUE : Ui.TEXT);
            text.setGravity(Gravity.CENTER);
            text.setSingleLine(true);
            text.setEllipsize(TextUtils.TruncateAt.END);
            text.setOnClickListener(v -> accept.accept(slot));
            slots[slot] = text;
            ui.equal(this, text);
        }
    }

    public void setDiagnosticListener(KeyboardView.DiagnosticListener listener) {
        for (int index = 0; index < COUNT; index++) {
            final int slot = index;
            slots[index].setOnTouchListener(listener == null ? null : (view, event) -> {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_UP
                        || action == MotionEvent.ACTION_CANCEL) {
                    String kind = action == MotionEvent.ACTION_DOWN ? "slotDown"
                        : action == MotionEvent.ACTION_UP ? "slotUp" : "slotCancel";
                    listener.pointer(event.getEventTime(), kind, Integer.toString(slot),
                        slots[slot].getText().toString());
                }
                return false;
            });
        }
    }

    public void render(String[] items, boolean redo) {
        for (int index = 0; index < COUNT; index++) {
            String value = redo && index == 0 ? "↻ Redo" : items[index];
            slots[index].setText(value.replace("\n", "↵ "));
            slots[index].setEnabled(!value.isEmpty());
        }
    }
}
