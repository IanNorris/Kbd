package kbd.ime;

import android.content.Context;
import android.os.Process;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import kbd.app.InsightStore;
import kbd.app.Profile;
import kbd.words.PredictionComparison;
import kbd.words.PredictionTotals;
import kbd.words.Predictor;

/** A busy comparison skips the next word instead of queuing text or blocking typing. */
final class InsightSampler {
    private static final int IDLE_SECONDS = 15;
    private final Profile profile;
    private final InsightStore store;
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(0, 1, IDLE_SECONDS, TimeUnit.SECONDS,
            new SynchronousQueue<>(), task -> new Thread(() -> {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                task.run();
            }, "kbd-insights"), new ThreadPoolExecutor.DiscardPolicy());

    InsightSampler(Context context, Profile profile) {
        this.profile = profile;
        store = new InsightStore(context);
    }

    BiConsumer<String, String> observer(String app) {
        long session = store.session();
        if (session == 0 || app == null || app.isEmpty()) return null;
        // Freeze at field entry so the answer cannot train its own prediction.
        Comparison comparison = new Comparison(session, app, profile.language());
        return (context, target) -> {
            if (store.session() == session) worker.execute(() -> comparison.score(context, target));
        };
    }

    void close() {
        worker.shutdownNow();
    }

    private final class Comparison {
        private final long session;
        private final String app;
        private String history;
        private Predictor snapshot;

        Comparison(long session, String app, String history) {
            this.session = session;
            this.app = app;
            this.history = history;
        }

        void score(String context, String target) {
            if (store.session() != session) return;
            try {
                if (snapshot == null) {
                    snapshot = Predictor.decode(history);
                    snapshot.setPersonalTypos(profile.learnTypos());
                    history = null;
                }
                if (!LanguageAssets.installCached(snapshot)) return;
                PredictionTotals result = PredictionComparison.word(snapshot, app, context, target);
                if (result != null) store.record(session, app, result);
            } catch (RuntimeException unavailable) {
                // This optional measurement can be interrupted. Never log the input or an exception containing it.
            }
        }
    }
}
