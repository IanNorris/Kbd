package kbd.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Map;
import kbd.words.InsightCounts;
import kbd.words.PredictionTotals;

/** Opt-in comparison counters kept in a dedicated, private preferences store. */
public final class InsightStore {
    private static final String PREFERENCES = "prediction-insights";
    private static final String ENABLED = "enabled";
    private static final String GENERATION = "generation";
    private static final String COUNTS = "counts";
    private static final long FIRST_GENERATION = 1;
    private static final long INACTIVE = 0;

    // Settings and the IME can hold separate instances. Keep validation and updates in one transaction.
    private static final Object LOCK = new Object();
    private final SharedPreferences store;
    private final Profile profile;

    public InsightStore(Context context) {
        store = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        profile = new Profile(context);
    }

    public boolean enabled() {
        return store.getBoolean(ENABLED, false);
    }

    public void setEnabled(boolean enabled) {
        synchronized (LOCK) {
            if (enabled == enabled()) return;
            changeGeneration().putBoolean(ENABLED, enabled).apply();
        }
    }

    public void clear() {
        synchronized (LOCK) {
            changeGeneration().remove(COUNTS).apply();
        }
    }

    public Map<String, PredictionTotals> snapshot() {
        synchronized (LOCK) {
            return counts().snapshot();
        }
    }

    public long session() {
        synchronized (LOCK) {
            return activeGeneration();
        }
    }

    public boolean record(long token, String appId, PredictionTotals result) {
        synchronized (LOCK) {
            if (token <= INACTIVE || token != activeGeneration()) return false;
            InsightCounts counts = counts();
            if (!counts.record(appId, result)) return false;
            store.edit().putString(COUNTS, counts.encode()).apply();
            return true;
        }
    }

    private InsightCounts counts() {
        return InsightCounts.decode(store.getString(COUNTS, ""));
    }

    private long activeGeneration() {
        return enabled() && !profile.incognito() ? generation() : INACTIVE;
    }

    private long generation() {
        return Math.max(FIRST_GENERATION, store.getLong(GENERATION, FIRST_GENERATION));
    }

    private SharedPreferences.Editor changeGeneration() {
        long generation = generation();
        return store.edit().putLong(GENERATION, generation == Long.MAX_VALUE ? FIRST_GENERATION : generation + 1);
    }
}
