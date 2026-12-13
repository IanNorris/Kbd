package android.os;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class Handler {
    private final List<Message> queue = new ArrayList<>();

    private static final class Message {
        final Runnable action;
        final Object token;
        final long time;

        Message(Runnable action, Object token, long time) {
            this.action = action;
            this.token = token;
            this.time = time;
        }
    }

    public boolean postAtTime(Runnable action, Object token, long time) {
        queue.add(new Message(action, token, time));
        queue.sort(Comparator.comparingLong(message -> message.time));
        return true;
    }

    public void removeCallbacksAndMessages(Object token) {
        queue.removeIf(message -> message.token == token);
    }

    public void removeCallbacks(Runnable action) {
        queue.removeIf(message -> message.action == action);
    }

    public void advanceTo(long time) {
        SystemClock.time = time;
        while (!queue.isEmpty() && queue.get(0).time <= time) queue.remove(0).action.run();
    }
}
