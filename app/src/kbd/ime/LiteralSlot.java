package kbd.ime;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.TextView;
import kbd.keys.HoldDelay;
import kbd.keys.TouchHold;

final class LiteralSlot extends TextView {
    private final int slop;
    private int holdDelayMs;
    private TouchHold hold;
    private boolean customGesture;
    private boolean held;

    LiteralSlot(Context context) {
        super(context);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    void setHoldDelayMs(int millis) {
        holdDelayMs = millis;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            stopHold();
            customGesture = holdDelayMs != HoldDelay.DEVICE_DEFAULT_MS && isEnabled() && isLongClickable();
            held = false;
        }
        if (!customGesture) return super.onTouchEvent(event);
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                hold = new TouchHold(getHandler(), event.getEventTime(), holdDelayMs, this::performHold);
                break;
            case MotionEvent.ACTION_MOVE:
                for (int sample = 0; sample < event.getHistorySize(); sample++) {
                    if (outside(event.getHistoricalX(sample), event.getHistoricalY(sample))) stopHold();
                }
                if (outside(event.getX(), event.getY())) stopHold();
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                stopHold();
                break;
            case MotionEvent.ACTION_UP:
                boolean canceled = (event.getFlags() & MotionEvent.FLAG_CANCELED) != 0;
                if (!canceled && hold != null && !outside(event.getX(), event.getY())) {
                    hold.advanceTo(event.getEventTime());
                }
                stopHold();
                customGesture = false;
                if (held || canceled) return cancelNativeTap(event);
                break;
            default:
                break;
        }
        boolean handled = super.onTouchEvent(event);
        // Keep TextView's click and accessibility behavior while supplying the touch timer.
        super.cancelLongPress();
        return handled;
    }

    @Override protected void onDetachedFromWindow() {
        stopHold();
        customGesture = false;
        super.onDetachedFromWindow();
    }

    private void performHold() {
        if (isEnabled() && isLongClickable()) held = performLongClick();
    }

    private void stopHold() {
        if (hold != null) hold.cancel();
        hold = null;
    }

    private boolean outside(float x, float y) {
        return x < -slop || x >= getWidth() + slop || y < -slop || y >= getHeight() + slop;
    }

    private boolean cancelNativeTap(MotionEvent event) {
        MotionEvent cancel = MotionEvent.obtain(event);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        boolean handled = super.onTouchEvent(cancel);
        cancel.recycle();
        return handled;
    }
}
