package kbd.keys;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Handler;
import android.os.HandlerThread;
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
    private final Context context;
    private Player player;

    KeySounds(Context context) {
        this.context = context.getApplicationContext();
    }

    void setMode(boolean enabled, boolean trailerMelody) {
        if (player != null && (!enabled || trailerMelody != (player.melody != null))) {
            player.close();
            player = null;
        }
        if (enabled && player == null) player = new Player(context, trailerMelody);
    }

    void play(int note) {
        if (player != null) player.play(note);
    }

    private static final class Player {
        private final HandlerThread thread = new HandlerThread("Kbd key sounds");
        private final Handler worker;
        private final Context context;
        private final MelodySequence melody;
        private final SparseIntArray samples = new SparseIntArray();
        private final SparseBooleanArray ready = new SparseBooleanArray();
        private volatile boolean closed;
        private SoundPool pool;
        private AudioManager audio;

        Player(Context context, boolean trailerMelody) {
            this.context = context;
            melody = trailerMelody ? new MelodySequence() : null;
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
            if (melody == null) {
                for (int note = KeyNotes.LOWEST; !closed && note <= KeyNotes.HIGHEST; note++) {
                    loadSample(KEY_SOUND_ASSETS, note);
                }
            } else {
                for (int index = 0; !closed && index < TrailerMelody.length(); index++) {
                    int note = TrailerMelody.noteAt(index);
                    if (samples.indexOfKey(note) < 0) loadSample(TRAILER_ASSETS, note);
                }
            }
        }

        private void loadSample(String directory, int note) {
            try (AssetFileDescriptor file = context.getAssets().openFd(directory + note + ".wav")) {
                samples.put(note, pool.load(file, PRIORITY));
            } catch (IOException exception) {
                samples.put(note, 0);
                Log.w("Kbd", "Could not load " + directory + note + ".wav", exception);
            }
        }

        void play(int note) {
            if (melody == null && (note < KeyNotes.LOWEST || note > KeyNotes.HIGHEST)) return;
            worker.post(() -> {
                if (melody == null) playSample(note);
                else melody.play(this::playSample);
            });
        }

        private boolean playSample(int note) {
            int sample = samples.get(note);
            if (closed || !ready.get(sample) || audio == null
                    || audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL
                    || audio.isStreamMute(AudioManager.STREAM_SYSTEM)
                    || audio.getStreamVolume(AudioManager.STREAM_SYSTEM) == 0) return false;
            // A queued tap can outlive its editor when switching to a private field.
            return !closed && pool.play(sample, VOLUME, VOLUME, PRIORITY, NO_LOOP, ORIGINAL_PITCH) != 0;
        }

        void close() {
            closed = true;
            worker.post(() -> {
                if (pool != null) pool.release();
                thread.quitSafely();
            });
        }
    }
}
