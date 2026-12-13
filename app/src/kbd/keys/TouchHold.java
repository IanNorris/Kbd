package kbd.keys;

import android.os.Handler;
import android.os.SystemClock;

public final class TouchHold {
    private final Handler handler;
    private final Runnable action;
    private final long deadline;
    private boolean pending = true;

    public TouchHold(Handler handler, long downTime, int delayMs, Runnable action) {
        this.handler = handler;
        this.action = action;
        deadline = downTime + delayMs;
        handler.postAtTime(this::queueHold, this, deadline);
    }

    public long deadline() {
        return deadline;
    }

    public void advanceTo(long eventTime) {
        if (eventTime >= deadline) fire();
    }

    public void cancel() {
        if (!pending) return;
        pending = false;
        handler.removeCallbacksAndMessages(this);
    }

    private void queueHold() {
        // Input already queued at the deadline gets a turn before the clock commits the hold.
        if (pending) handler.postAtTime(this::fire, this, SystemClock.uptimeMillis());
    }

    private void fire() {
        if (!pending) return;
        cancel();
        action.run();
    }
}
