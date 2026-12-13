package kbd.ime;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.IntConsumer;
import kbd.app.Ui;
import kbd.keys.KeyboardView;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

public final class SuggestionRow extends LinearLayout {
    private static final int CENTER = 1, RIGHT = 2, COUNT = 3;
    private final TextView[] slots = new TextView[COUNT];
    private final LiteralSlot centre;
    private final MicrophoneButton microphone;
    private MicrophoneButton.State voice = MicrophoneButton.State.READY;
    private boolean canToggleLiteral;
    private boolean literal;

    public SuggestionRow(Context context, IntConsumer accept, Runnable toggleLiteral) {
        super(context);
        Ui ui = new Ui(context);
        setBackgroundColor(Ui.PAPER);
        microphone = new MicrophoneButton(context);
        centre = new LiteralSlot(context);
        centre.setTextSize(16);
        centre.setTextColor(Ui.BLUE);
        microphone.setVisibility(GONE);
        for (int index = 0; index < COUNT; index++) {
            final int slot = index;
            TextView text = slot == CENTER ? centre : ui.label("", 16, Ui.TEXT);
            text.setGravity(Gravity.CENTER);
            text.setSingleLine(true);
            text.setEllipsize(TextUtils.TruncateAt.END);
            text.setOnClickListener(v -> {
                if (slot == CENTER && literal) toggleLiteral.run();
                else if (text.length() != 0) accept.accept(slot);
            });
            if (slot == CENTER) {
                text.setOnLongClickListener(v -> {
                    if (!canToggleLiteral) return false;
                    toggleLiteral.run();
                    return true;
                });
            }
            slots[slot] = text;
            if (slot == RIGHT) {
                // Keep the outer thirds equal so showing the mic never moves the center slot.
                LinearLayout right = ui.line();
                right.addView(text, new LayoutParams(0, MATCH_PARENT, 1));
                right.addView(microphone, new LayoutParams(ui.dp(Ui.STRIP_DP), MATCH_PARENT));
                ui.equal(this, right);
            } else {
                ui.equal(this, text);
            }
        }
    }

    public void setHoldDelayMs(int millis) {
        centre.setHoldDelayMs(millis);
    }

    void setVoiceAction(Runnable toggle) {
        microphone.setOnClickListener(v -> toggle.run());
    }

    void voiceState(boolean visible, boolean active, boolean finishing) {
        voice = finishing ? MicrophoneButton.State.FINISHING
            : active ? MicrophoneButton.State.LISTENING : MicrophoneButton.State.READY;
        microphone.setState(voice);
        microphone.setVisibility(visible ? VISIBLE : GONE);
        slots[CENTER].setAccessibilityLiveRegion(voice == MicrophoneButton.State.READY
            ? View.ACCESSIBILITY_LIVE_REGION_NONE : View.ACCESSIBILITY_LIVE_REGION_POLITE);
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

    public String[] render(Typing typing) {
        literal = typing.literalWord();
        canToggleLiteral = typing.canToggleLiteral() && voice == MicrophoneButton.State.READY;
        String[] items = literal ? new String[] {"", "Literal", ""} : typing.suggestions();
        renderSlots(items, typing.canRedo());
        return items;
    }

    void inactive(String[] items) {
        literal = false;
        canToggleLiteral = false;
        renderSlots(items, false);
    }

    private void renderSlots(String[] items, boolean redo) {
        TextView centre = slots[CENTER];
        centre.setTextColor(literal ? Ui.MINT : Ui.BLUE);
        centre.setBackgroundColor(literal ? Ui.PANEL : Ui.PAPER);
        centre.setContentDescription(literal ? "Literal word. Tap to resume suggestions" : null);
        centre.setLongClickable(canToggleLiteral);
        for (int index = 0; index < COUNT; index++) {
            String value = slotText(items, redo, index);
            slots[index].setText(value);
            // A fresh field can have no predictions yet. A hold must still work there.
            slots[index].setEnabled(voice == MicrophoneButton.State.READY
                && (!value.isEmpty() || (index == CENTER && canToggleLiteral)));
        }
    }

    private String slotText(String[] items, boolean redo, int index) {
        if (voice != MicrophoneButton.State.READY) return index == CENTER ? voice.status : "";
        if (redo && index == 0) return "↻ Redo";
        return items[index].replace("\n", "↵ ");
    }
}
