package kbd.keys;

import android.app.NotificationManager;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.Log;
import android.util.SparseBooleanArray;
import android.util.SparseIntArray;
import java.io.IOException;
import kbd.keys.SoundSettings.Mode;

/** A visible board owns one pool. Loading and playing samples stay off the touch thread. */
final class KeySounds {
    private static final int MAX_STREAMS = 6;
    private static final int PRIORITY = 1;
    private static final int NO_LOOP = 0;
    private static final float ORIGINAL_PITCH = 1f;

    private final Context context;
    private final MelodySession session;
    private Player player;

    KeySounds(Context context, MelodySession session) {
        this.context = context.getApplicationContext();
        this.session = session;
    }

    void configure(SoundSettings settings) {
        if (player != null) {
            if (player.settings.matches(settings)) return;
            player.close();
            player = null;
        }
        if (!settings.audible()) return;
        if (settings.mode == Mode.CLASSICS) session.classics.select(settings.selection);
        MelodySequence sequence = settings.mode == Mode.CLASSICS ? session.classics : session.trailer;
        player = new Player(context, settings, sequence);
    }

    void play(int note, boolean letter) {
        if (player != null) player.play(note, letter, SystemClock.uptimeMillis());
    }

    void complete(int count) {
        if (player != null) player.complete(count, SystemClock.uptimeMillis());
    }

    private static final class Player {
        private final HandlerThread thread = new HandlerThread("Kbd key sounds");
        private final Handler worker;
        private final Context context;
        private final SoundSettings settings;
        private final MelodySequence melody;
        private final MelodyTiming timing;
        private final Runnable drain = this::playNext;
        private final SparseIntArray samples = new SparseIntArray();
        private final SparseBooleanArray ready = new SparseBooleanArray();
        private volatile boolean closed;
        private SoundPool pool;
        private AudioManager audio;
        private NotificationManager notifications;

        Player(Context context, SoundSettings settings, MelodySequence sequence) {
            this.context = context;
            this.settings = settings;
            melody = settings.mode == Mode.CHROMATIC ? null : sequence;
            timing = melody == null ? null : new MelodyTiming();
            thread.start();
            worker = new Handler(thread.getLooper());
            worker.post(this::load);
        }

        private void load() {
            if (closed) return;
            audio = context.getSystemService(AudioManager.class);
            notifications = context.getSystemService(NotificationManager.class);
            AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
            pool = new SoundPool.Builder().setMaxStreams(MAX_STREAMS).setAudioAttributes(attributes).build();
            pool.setOnLoadCompleteListener((source, sample, status) -> {
                if (!closed && status == 0) ready.put(sample, true);
            });
            switch (settings.mode) {
                case CHROMATIC:
                    for (int note = KeyNotes.LOWEST; !closed && note <= KeyNotes.HIGHEST; note++) {
                        loadNote(note);
                    }
                    break;
                case TRAILER:
                    for (int index = 0; !closed && index < TrailerMelody.length(); index++) {
                        loadNote(TrailerMelody.noteAt(index));
                    }
                    break;
                case CLASSICS:
                    for (int score = 0; !closed && score < ClassicMelodies.count(); score++) {
                        if ((settings.selection & ClassicMelodies.bit(score)) == 0) continue;
                        for (int index = 0; !closed && index < ClassicMelodies.length(score); index++) {
                            loadNote(ClassicMelodies.noteAt(score, index));
                        }
                    }
                    break;
            }
        }

        private void loadNote(int note) {
            if (samples.indexOfKey(note) >= 0) return;
            String directory = settings.samples;
            try (AssetFileDescriptor file = context.getAssets().openFd(directory + note + ".wav")) {
                samples.put(note, pool.load(file, PRIORITY));
            } catch (IOException exception) {
                samples.put(note, 0);
                Log.w("Kbd", "Could not load " + directory + note + ".wav", exception);
            }
        }

        void play(int note, boolean letter, long time) {
            if (melody == null && (note < KeyNotes.LOWEST || note > KeyNotes.HIGHEST)) return;
            worker.post(() -> {
                if (!checkAudible()) return;
                if (melody == null) {
                    playSample(note);
                    return;
                }
                timing.tap(time, letter);
                schedule();
            });
        }

        void complete(int count, long time) {
            if (melody == null || count <= 0) return;
            worker.post(() -> {
                if (!checkAudible()) return;
                timing.complete(time, count);
                schedule();
            });
        }

        private void schedule() {
            worker.removeCallbacks(drain);
            long due = timing.nextAt(melody.lastUnits());
            if (due != MelodyTiming.NO_NOTE) worker.postAtTime(drain, due);
        }

        private void playNext() {
            if (!checkAudible()) return;
            boolean played = melody.play(this::playSample);
            timing.consumed(SystemClock.uptimeMillis(), played);
            schedule();
        }

        private boolean checkAudible() {
            // DND can leave the ringer in normal mode. Recheck even for queued completion notes.
            if (!closed && audio != null && notifications != null
                    && audio.getRingerMode() == AudioManager.RINGER_MODE_NORMAL
                    && notifications.getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_ALL
                    && !audio.isStreamMute(AudioManager.STREAM_SYSTEM)
                    && audio.getStreamVolume(AudioManager.STREAM_SYSTEM) > 0) return true;
            if (timing != null) timing.clear();
            worker.removeCallbacks(drain);
            return false;
        }

        private boolean playSample(int note) {
            int sample = samples.get(note);
            // A queued tap can outlive its editor when switching to a private field.
            return ready.get(sample) && !closed
                    && pool.play(sample, settings.gain, settings.gain, PRIORITY, NO_LOOP, ORIGINAL_PITCH) != 0;
        }

        void close() {
            closed = true;
            worker.post(() -> {
                worker.removeCallbacks(drain);
                if (pool != null) pool.release();
                thread.quitSafely();
            });
        }
    }
}
