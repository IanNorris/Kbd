package android.os;

import java.util.LinkedHashMap;
import java.util.Map;

public class Handler {
    private static final Map<Runnable, Long> tasks = new LinkedHashMap<>();
    private static long now;

    public Handler(Looper mainLooper) {}

    public void postDelayed(Runnable task, long delay) {
        tasks.put(task, now + delay);
    }

    public void removeCallbacks(Runnable task) {
        tasks.remove(task);
    }

    public static int pendingTasks() {
        return tasks.size();
    }

    public static void reset() {
        tasks.clear();
        now = 0;
    }

    public static void advanceBy(long delay) {
        long target = now + delay;
        while (true) {
            Runnable next = null;
            long due = Long.MAX_VALUE;
            for (Map.Entry<Runnable, Long> task : tasks.entrySet()) {
                if (task.getValue() < due) {
                    due = task.getValue();
                    next = task.getKey();
                }
            }
            if (due > target) {
                break;
            }
            tasks.remove(next);
            now = due;
            next.run();
        }
        now = target;
    }
}
