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
import java.io.IOException;

/** A visible board owns one pool. Loading and playing samples stay off the touch thread. */
final class KeySounds {
    private static final int MAX_STREAMS = 6;
    private static final int PRIORITY = 1;
    private static final float VOLUME = 1f;
    private static final String ASSET_DIRECTORY = "key-sounds/";
    private final Context context;
    private Player player;

    KeySounds(Context context) {
        this.context = context.getApplicationContext();
    }

    void setEnabled(boolean enabled) {
        if (enabled && player == null) {
            player = new Player(context);
        } else if (!enabled && player != null) {
            player.close();
            player = null;
        }
    }

    void play(int note) {
        if (player != null && note >= KeyNotes.LOWEST && note <= KeyNotes.HIGHEST) {
            player.play(note);
        }
    }

    private static final class Player {
        private final HandlerThread thread = new HandlerThread("Kbd key sounds");
        private final Handler worker;
        private final Context context;
        private final int[] samples = new int[KeyNotes.HIGHEST - KeyNotes.LOWEST + 1];
        private final SparseBooleanArray ready = new SparseBooleanArray();
        private volatile boolean closed;
        private SoundPool pool;
        private AudioManager audio;

        Player(Context context) {
            this.context = context;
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
            for (int note = KeyNotes.LOWEST; !closed && note <= KeyNotes.HIGHEST; note++) {
                try (AssetFileDescriptor file = context.getAssets().openFd(ASSET_DIRECTORY + note + ".wav")) {
                    samples[note - KeyNotes.LOWEST] = pool.load(file, PRIORITY);
                } catch (IOException exception) {
                    Log.w("Kbd", "Could not load key sound " + note, exception);
                }
            }
        }

        void play(int note) {
            worker.post(() -> {
                int sample = samples[note - KeyNotes.LOWEST];
                // A queued tap can outlive its editor when switching to a private field.
                if (closed || !ready.get(sample) || audio == null
                        || audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return;
                pool.play(sample, VOLUME, VOLUME, PRIORITY, 0, 1f);
            });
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
