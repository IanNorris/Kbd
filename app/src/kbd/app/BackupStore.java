package kbd.app;

import android.content.SharedPreferences;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import static kbd.app.BackupData.*;

/** Keep restore in a single preference transaction, including pre-0.2.6 histories. */
final class BackupStore {
    private final Profile profile;

    BackupStore(Profile profile) { this.profile = profile; }

    Map<String, Object> snapshot(boolean settings, boolean training) {
        Map<String, Object> fields = new HashMap<>(profile.store.getAll());
        if (training) {
            fields.put(MODEL, profile.language());
            fields.put(EMOJI, profile.emoji());
        }
        return select(fields, settings, training);
    }

    void restore(Map<String, Object> data) throws IOException {
        Map<String, Object> restored = validate(data);
        Profile.LANGUAGE_WRITE.lock();
        try {
            replace(restored);
        } finally {
            Profile.LANGUAGE_WRITE.unlock();
        }
    }

    private void replace(Map<String, Object> restored) throws IOException {
        Map<String, ?> original = profile.store.getAll();
        SharedPreferences.Editor change = profile.store.edit();
        if (restored.containsKey(COUNT) && original.containsKey(COUNT)) {
            // Old validation taps belong to the replaced maps and cannot follow a new revision.
            removeRevisions(original, change::remove);
        }
        restored.forEach((key, value) -> put(change, key, value));
        change.putLong(Profile.RESTORED, profile.generation() + 1);
        if (!change.commit()) {
            // A failed disk write can still change the process's in-memory preferences.
            SharedPreferences.Editor undo = profile.store.edit().clear();
            original.forEach((key, value) -> put(undo, key, value));
            undo.commit();
            throw new IOException("Profile write failed");
        }
    }

    private static void put(SharedPreferences.Editor editor, String key, Object value) {
        if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
        else if (value instanceof Integer) editor.putInt(key, (Integer) value);
        else if (value instanceof Long) editor.putLong(key, (Long) value);
        else editor.putString(key, (String) value);
    }
}
