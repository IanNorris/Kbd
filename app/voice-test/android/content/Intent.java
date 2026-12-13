package android.content;

import java.util.HashMap;
import java.util.Map;

public class Intent {
    public static final int FLAG_ACTIVITY_NEW_TASK = 0x10000000;
    public final Class<?> target;
    public final String action;
    public final Map<String, Object> extras = new HashMap<>();
    public int flags;

    public Intent(String action) {
        this.action = action;
        target = null;
    }

    public Intent(Context context, Class<?> target) {
        this.target = target;
        action = null;
    }

    public Intent addFlags(int flags) {
        this.flags |= flags;
        return this;
    }

    public Intent putExtra(String name, Object value) {
        extras.put(name, value);
        return this;
    }
}
