package kbd.keys;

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

/** A visible board owns one pool. Loading and playing samples stay off the touch thread. */
final class KeySounds {
    private static final int MAX_STREAMS = 6;
    private static final int PRIORITY = 1;
    private static final int NO_LOOP = 0;
    private static final float VOLUME = 1f;
    private static final float ORIGINAL_PITCH = 1f;
    private static final String KEY_SOUND_ASSETS = "key-sounds/";
    private static final String TRAILER_ASSETS = "trailer/";
    private static final String CLASSICS_ASSETS = "classics/";
    private enum Mode { CHROMATIC, TRAILER, CLASSICS }

    private final Context context;
    private final MelodySession session;
    private Player player;

    KeySounds(Context context, MelodySession session) {
        this.context = context.getApplicationContext();
        this.session = session;
    }

    void setSelection(int selection) {
        if (player != null && player.mode == Mode.CLASSICS && player.selection != selection) closePlayer();
        session.classics.select(selection);
    }

    void setMode(boolean enabled, boolean melody, boolean classics) {
        Mode mode = melody ? (classics ? Mode.CLASSICS : Mode.TRAILER) : Mode.CHROMATIC;
        if (player != null && (!enabled || mode != player.mode)) closePlayer();
        if (enabled && player == null) {
            MelodySequence sequence = mode == Mode.CLASSICS ? session.classics : session.trailer;
            player = new Player(context, mode, sequence);
        }
    }

    private void closePlayer() {
        player.close();
        player = null;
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
        private final Mode mode;
        private final MelodySequence melody;
        private final MelodyTiming timing;
        private final int selection;
        private final Runnable drain = this::playNext;
        private final SparseIntArray samples = new SparseIntArray();
        private final SparseBooleanArray ready = new SparseBooleanArray();
        private volatile boolean closed;
        private SoundPool pool;
        private AudioManager audio;

        Player(Context context, Mode mode, MelodySequence sequence) {
            this.context = context;
            this.mode = mode;
            melody = mode == Mode.CHROMATIC ? null : sequence;
            timing = melody == null ? null : new MelodyTiming();
            selection = mode == Mode.CLASSICS ? sequence.selection() : 0;
            thread.start();
            worker = new Handler(thread.getLooper());
            worker.post(this::load);
        }

        private void load() {
            if (closed) return;
            audio = context.getSystemService(AudioManager.class);
            AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
            pool = new SoundPool.Builder().setMaxStreams(MAX_STREAMS).setAudioAttributes(attributes).build();
            pool.setOnLoadCompleteListener((source, sample, status) -> {
                if (!closed && status == 0) ready.put(sample, true);
            });
            switch (mode) {
                case CHROMATIC:
                    for (int note = KeyNotes.LOWEST; !closed && note <= KeyNotes.HIGHEST; note++) {
                        loadSample(KEY_SOUND_ASSETS, note);
                    }
                    break;
                case TRAILER:
                    for (int index = 0; !closed && index < TrailerMelody.length(); index++) {
                        loadNote(TRAILER_ASSETS, TrailerMelody.noteAt(index));
                    }
                    break;
                case CLASSICS:
                    for (int score = 0; !closed && score < ClassicMelodies.count(); score++) {
                        if ((selection & ClassicMelodies.bit(score)) == 0) continue;
                        for (int index = 0; !closed && index < ClassicMelodies.length(score); index++) {
                            loadNote(CLASSICS_ASSETS, ClassicMelodies.noteAt(score, index));
                        }
                    }
                    break;
            }
        }

        private void loadNote(String directory, int note) {
            if (samples.indexOfKey(note) < 0) loadSample(directory, note);
        }

        private void loadSample(String directory, int note) {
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
            if (!closed && audio != null
                    && audio.getRingerMode() == AudioManager.RINGER_MODE_NORMAL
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
                    && pool.play(sample, VOLUME, VOLUME, PRIORITY, NO_LOOP, ORIGINAL_PITCH) != 0;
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
