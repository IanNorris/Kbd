package kbd.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.util.Map;
import kbd.words.AppSavings;
import kbd.words.InsightCounts;
import kbd.words.PredictionTotals;

/** Device-local savings and opt-in prediction comparisons. */
public final class InsightStore {
    private static final String PREFERENCES = "prediction-insights";
    private static final String ENABLED = "enabled";
    private static final String GENERATION = "generation";
    private static final String COUNTS = "counts";
    private static final String SAVINGS = "savings";
    private static final String SAVINGS_APPS = "savings-apps";
    private static final String SAVINGS_GENERATION = "savings-generation";
    private static final long FIRST_GENERATION = 1;
    private static final long INACTIVE = 0;
    private static final long SAVINGS_WRITE_DELAY_MS = 2_000;

    // Settings and the IME can hold separate instances. Keep validation and updates in one transaction.
    private static final Object LOCK = new Object();
    private static Handler writer;
    private static Runnable pendingWrite;
    private static long pendingSavings;
    private static AppSavings pendingApps;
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
            flushSavings();
            changeGeneration().putBoolean(ENABLED, enabled).apply();
        }
    }

    public void clear() {
        synchronized (LOCK) {
            discardPendingSavings();
            changeGeneration().remove(COUNTS).remove(SAVINGS).remove(SAVINGS_APPS)
                .putLong(SAVINGS_GENERATION, nextGeneration(savingsGeneration())).apply();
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

    public SavingsSession beginSavings(String appId) {
        synchronized (LOCK) {
            if (profile.incognito()) return null;
            long attribution = activeGeneration();
            return new SavingsSession(savingsGeneration(), attribution, attribution == INACTIVE ? null : appId);
        }
    }

    long savedKeystrokes() {
        synchronized (LOCK) {
            flushSavings();
            return store.getLong(SAVINGS, 0);
        }
    }

    boolean hasSavings() {
        synchronized (LOCK) {
            return pendingWrite != null || store.contains(SAVINGS);
        }
    }

    Map<String, Long> savingsByApp() {
        synchronized (LOCK) {
            flushSavings();
            return appSavings().snapshot();
        }
    }

    public final class SavingsSession {
        private final long epoch;
        private final long attribution;
        private final String app;
        private boolean ended;

        private SavingsSession(long epoch, long attribution, String app) {
            this.epoch = epoch;
            this.attribution = attribution;
            this.app = app;
        }

        public void record(int amount) {
            if (amount == 0) return;
            synchronized (LOCK) {
                if (ended || epoch != savingsGeneration() || profile.incognito()) return;
                pendingSavings += amount;
                if (app != null && attribution == activeGeneration()) {
                    if (pendingApps == null) pendingApps = new AppSavings();
                    pendingApps.add(app, amount);
                }
                if (pendingWrite == null) {
                    if (writer == null) writer = new Handler(Looper.getMainLooper());
                    pendingWrite = InsightStore.this::finishPendingSavings;
                    writer.postDelayed(pendingWrite, SAVINGS_WRITE_DELAY_MS);
                }
            }
        }

        public void end() {
            synchronized (LOCK) {
                ended = true;
                flushSavings();
            }
        }
    }

    private void finishPendingSavings() {
        synchronized (LOCK) { flushSavings(); }
    }

    private void flushSavings() {
        if (pendingWrite == null) return;
        SharedPreferences.Editor edit = store.edit().putLong(SAVINGS, store.getLong(SAVINGS, 0) + pendingSavings);
        if (pendingApps != null) {
            AppSavings saved = appSavings();
            pendingApps.snapshot().forEach(saved::add);
            edit.putString(SAVINGS_APPS, saved.encode());
        }
        edit.apply();
        discardPendingSavings();
    }

    private static void discardPendingSavings() {
        if (pendingWrite != null) writer.removeCallbacks(pendingWrite);
        pendingWrite = null;
        pendingSavings = 0;
        pendingApps = null;
    }

    private AppSavings appSavings() {
        return AppSavings.decode(store.getString(SAVINGS_APPS, ""));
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

    private long savingsGeneration() {
        return Math.max(FIRST_GENERATION, store.getLong(SAVINGS_GENERATION, FIRST_GENERATION));
    }

    private SharedPreferences.Editor changeGeneration() {
        return store.edit().putLong(GENERATION, nextGeneration(generation()));
    }

    private static long nextGeneration(long generation) {
        return generation == Long.MAX_VALUE ? FIRST_GENERATION : generation + 1;
    }
}
