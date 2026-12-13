package kbd.app;

import android.content.Context;
import android.content.SharedPreferences;
import kbd.spatial.SpatialModel;
import kbd.spatial.ReplayFile;

/** Each revision keeps the touch map that belongs to that particular geometry. */
public final class Profile {
    public static final int DEFAULT_ROW = 54, MIN_ROW = 36, MAX_ROW = 76, MAX_GAP = 144;
    private static final String CURRENT = "current", COUNT = "count";
    private static final String COMMA_LEFT_OF_SPACE = "comma-left-of-space";
    private static final String KEY_HAPTICS = "key-haptics";
    private static final String KEY_SOUNDS = "key-sounds";
    private static final String TRAILER_MELODY = "trailer-melody";
    private static final String ADDRESS_HISTORY = "address-history";
    private static final String REMEMBER_ADDRESSES = "remember-addresses";
    private final SharedPreferences store;

    public Profile(Context context) {
        store = context.getSharedPreferences("layouts", Context.MODE_PRIVATE);
    }

    public int current() { return store.getInt(CURRENT, 0); }
    public int count() { return store.getInt(COUNT, 0); }
    public int row() { return store.getInt("row" + current(), DEFAULT_ROW); }
    public int gap() { return store.getInt("gap" + current(), 0); }
    public long date() { return store.getLong("date" + current(), 0); }
    public String replay() { return store.getString("test" + current(), ""); }
    public boolean diagnostic() { return store.getBoolean("diagnostic", false); }
    public boolean commaLeftOfSpace() { return store.getBoolean(COMMA_LEFT_OF_SPACE, false); }
    public boolean keyHaptics() { return store.getBoolean(KEY_HAPTICS, false); }
    public void setKeyHaptics(boolean value) { store.edit().putBoolean(KEY_HAPTICS, value).apply(); }
    public boolean keySounds() { return store.getBoolean(KEY_SOUNDS, false); }
    public void setKeySounds(boolean value) { store.edit().putBoolean(KEY_SOUNDS, value).apply(); }
    public boolean trailerMelody() { return store.getBoolean(TRAILER_MELODY, true); }
    public void setTrailerMelody(boolean value) { store.edit().putBoolean(TRAILER_MELODY, value).apply(); }
    public boolean rememberAddresses() { return store.getBoolean(REMEMBER_ADDRESSES, true); }
    public void setRememberAddresses(boolean value) { store.edit().putBoolean(REMEMBER_ADDRESSES, value).apply(); }
    public String addressHistory() { return store.getString(ADDRESS_HISTORY, ""); }
    public void saveAddressHistory(String data) { store.edit().putString(ADDRESS_HISTORY, data).apply(); }
    public boolean autoCorrect() { return store.getBoolean("auto-correct", true); }
    public boolean incognito() { return store.getBoolean("incognito", false); }

    public void setDiagnostic(boolean enabled) { store.edit().putBoolean("diagnostic", enabled).apply(); }
    public void setCommaLeftOfSpace(boolean enabled) {
        store.edit().putBoolean(COMMA_LEFT_OF_SPACE, enabled).apply();
    }
    public void setAutoCorrect(boolean enabled) { store.edit().putBoolean("auto-correct", enabled).apply(); }
    public void setIncognito(boolean enabled) { store.edit().putBoolean("incognito", enabled).apply(); }

    public SpatialModel model() {
        String adjusted = store.getString("adjusted" + current(), "");
        return adjusted.isEmpty() ? model(current()) : SpatialModel.decode(adjusted);
    }

    public void rememberRepairs(int index, SpatialModel adjusted) {
        // Preserve revision zero as a fixed baseline and the original validation map for replay.
        if (index > 0 && index == current()) {
            store.edit().putString("adjusted" + index, adjusted.encode()).apply();
        }
    }

    SpatialModel validationModel() { return model(current()); }

    SpatialModel comparisonModel() { return comparisonModel(current()); }

    private SpatialModel comparisonModel(int index) {
        String saved = store.getString("comparison" + index, "");
        return saved.isEmpty() ? null : SpatialModel.decode(saved);
    }

    private SpatialModel model(int index) {
        String saved = store.getString("map" + index, "");
        return saved.isEmpty() ? new SpatialModel() : SpatialModel.decode(saved);
    }

    public String export(int index) {
        return ReplayFile.encode(model(index), store.getString("test" + index, ""), comparisonModel(index));
    }

    public void select(int index) {
        if (index >= 0 && index <= count()) store.edit().putInt(CURRENT, index).apply();
    }

    public void save(int row, int gap, SpatialModel model, String replay, SpatialModel comparison) {
        int index = count() + 1;
        // A previous layout can keep learning, so freeze the map used for this comparison.
        store.edit().putInt(CURRENT, index).putInt(COUNT, index)
            .putLong("date" + index, System.currentTimeMillis())
            .putInt("row" + index, row).putInt("gap" + index, gap)
            .putString("comparison" + index, comparison == null ? "" : comparison.encode())
            .putString("map" + index, model.encode()).putString("test" + index, replay).apply();
    }
}
