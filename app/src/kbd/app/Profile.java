package kbd.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Predicate;
import kbd.keys.ClassicMelodies;
import kbd.keys.HoldDelay;
import kbd.keys.ToneVolume;
import kbd.keys.SoundSettings;
import kbd.keys.SoundSettings.Mode;
import kbd.spatial.SpatialModel;
import kbd.words.Predictor;
import static kbd.app.BackupData.*;

/** Each revision keeps the touch map that belongs to that particular geometry. */
public final class Profile {
    public static final int DEFAULT_ROW = BackupData.DEFAULT_ROW, MIN_ROW = BackupData.MIN_ROW,
        MAX_ROW = BackupData.MAX_ROW, MAX_GAP = BackupData.MAX_GAP;
    private static final String LAYOUT_VISITED = "layout-visited";
    private static final String GRIP_COMPLETE = "grip-calibration-complete";
    private static final String PRACTICE_COMPLETE = "guided-practice-complete";
    private static final String REFINE_COMPLETE = "refinement-complete";
    static final String RESTORED = "restore-generation";
    static final ReentrantLock LANGUAGE_WRITE = new ReentrantLock();
    final SharedPreferences store;
    private final Context context;

    public Profile(Context context) {
        this.context = context.getApplicationContext();
        store = context.getSharedPreferences("layouts", Context.MODE_PRIVATE);
    }

    // Older installations used separate stores. The first write or restore supersedes them.
    public String language() { return history("language", MODEL); }
    public String emoji() { return history("emoji", EMOJI); }
    public void saveEmoji(String encoded) { store.edit().putString(EMOJI, encoded).apply(); }
    public long generation() { return store.getLong(RESTORED, 0); }

    public boolean saveLanguage(String encoded, long expectedGeneration) {
        // A backup can be flushing to disk. Let the IME continue while it finishes.
        if (!LANGUAGE_WRITE.tryLock()) return false;
        try {
            if (expectedGeneration != generation()) return false;
            store.edit().putString(MODEL, encoded).apply();
            return true;
        } finally {
            LANGUAGE_WRITE.unlock();
        }
    }

    Predictor editDictionary(Predicate<Predictor> edit) {
        while (true) {
            long expectedGeneration = generation();
            String source = language();
            Predictor latest = Predictor.decode(source);
            if (!edit.test(latest)) return null;
            String encoded = latest.encode();
            LANGUAGE_WRITE.lock();
            try {
                // The IME could have saved more observations while the model was being edited.
                if (expectedGeneration != generation() || !source.equals(language())) continue;
                store.edit().putString(MODEL, encoded).putLong(RESTORED, expectedGeneration + 1).apply();
                return latest;
            } finally {
                LANGUAGE_WRITE.unlock();
            }
        }
    }

    private String history(String legacy, String key) {
        String value = store.getString(key, null);
        return value != null ? value : context.getSharedPreferences(legacy, Context.MODE_PRIVATE).getString(key, "");
    }

    public int current() { return store.getInt(CURRENT, 0); }
    public int count() { return store.getInt(COUNT, 0); }
    public int row() { return store.getInt("row" + current(), DEFAULT_ROW); }
    public int gap() { return store.getInt("gap" + current(), 0); }
    public long date() { return store.getLong("date" + current(), 0); }

    // Upgrades with saved layouts have already completed setup without the visit flag.
    boolean needsLayoutSetup() { return count() == 0 && !store.getBoolean(LAYOUT_VISITED, false); }
    void markLayoutVisited() { store.edit().putBoolean(LAYOUT_VISITED, true).apply(); }

    boolean gripComplete() { return store.getBoolean(GRIP_COMPLETE, false); }
    void finishGrip() { store.edit().putBoolean(GRIP_COMPLETE, true).apply(); }

    boolean practiceComplete(boolean refining) {
        if (store.getBoolean(refining ? REFINE_COMPLETE : PRACTICE_COMPLETE, false)) return true;
        // Earlier installs and restored layouts can show completion from their fitted maps.
        for (int index = count(); index > 0; index--) {
            boolean hasComparison = !store.getString("comparison" + index, "").isEmpty();
            if (refining == hasComparison && model(index).samples() > 0) return true;
        }
        return false;
    }

    void finishPractice(boolean refining) {
        store.edit().putBoolean(refining ? REFINE_COMPLETE : PRACTICE_COMPLETE, true).apply();
    }

    public boolean diagnostic() { return store.getBoolean(DIAGNOSTIC, false); }
    public boolean commaLeftOfSpace() { return store.getBoolean(COMMA_LEFT_OF_SPACE, false); }
    public boolean keyHaptics() { return store.getBoolean(KEY_HAPTICS, false); }
    public void setKeyHaptics(boolean value) { store.edit().putBoolean(KEY_HAPTICS, value).apply(); }
    public int holdDelayMs() {
        int ms = store.getInt(HOLD_DELAY, HoldDelay.DEVICE_DEFAULT_MS);
        return HoldDelay.valid(ms) ? ms : HoldDelay.DEVICE_DEFAULT_MS;
    }
    void setHoldDelayMs(int ms) {
        if (!HoldDelay.valid(ms)) throw new IllegalArgumentException("Invalid hold delay");
        store.edit().putInt(HOLD_DELAY, ms).apply();
    }
    public boolean keySounds() { return store.getBoolean(KEY_SOUNDS, false); }
    public void setKeySounds(boolean value) { store.edit().putBoolean(KEY_SOUNDS, value).apply(); }
    public SoundSettings soundSettings() {
        if (!keySounds()) return SoundSettings.OFF;
        Mode mode = !melody() ? Mode.CHROMATIC : classics() ? Mode.CLASSICS : Mode.TRAILER;
        return new SoundSettings(mode, softPiano(), toneVolume(), classicSelection());
    }
    public int toneVolume() { return store.getInt(TONE_VOLUME, ToneVolume.DEFAULT_PERCENT); }
    void setToneVolume(int percent) {
        if (!ToneVolume.valid(percent)) throw new IllegalArgumentException("Invalid tone volume");
        store.edit().putInt(TONE_VOLUME, percent).apply();
    }
    public boolean softPiano() { return store.getBoolean(SOFT_PIANO, true); }
    void setSoftPiano(boolean value) { store.edit().putBoolean(SOFT_PIANO, value).apply(); }
    public boolean melody() { return store.getBoolean(MELODY, true); }
    public boolean classics() { return store.getBoolean(CLASSICS, true); }
    public int classicSelection() {
        return store.getInt(CLASSIC_SELECTION, ClassicMelodies.DEFAULT_SELECTION);
    }
    void setClassicSelection(int selection) {
        if (!ClassicMelodies.validSelection(selection)) throw new IllegalArgumentException("Invalid classic playlist");
        store.edit().putInt(CLASSIC_SELECTION, selection).apply();
    }
    void selectSound(boolean melody, boolean classics) {
        store.edit().putBoolean(MELODY, melody).putBoolean(CLASSICS, classics).apply();
    }
    public boolean rememberAddresses() { return store.getBoolean(REMEMBER_ADDRESSES, true); }
    public void setRememberAddresses(boolean value) { store.edit().putBoolean(REMEMBER_ADDRESSES, value).apply(); }
    public String addressHistory() { return store.getString(ADDRESS_HISTORY, ""); }
    public void saveAddressHistory(String data) { store.edit().putString(ADDRESS_HISTORY, data).apply(); }
    public boolean autoCorrect() { return store.getBoolean(AUTO, true); }
    public boolean adaptivePace() { return store.getBoolean(ADAPTIVE_PACE, true); }
    public boolean learnLines() { return store.getBoolean(LEARN_LINES, false); }
    public boolean learnTypos() { return store.getBoolean(LEARN_TYPOS, false); }
    public boolean incognito() { return store.getBoolean(INCOGNITO, false); }

    public void setDiagnostic(boolean enabled) { store.edit().putBoolean(DIAGNOSTIC, enabled).apply(); }
    public void setCommaLeftOfSpace(boolean enabled) {
        store.edit().putBoolean(COMMA_LEFT_OF_SPACE, enabled).apply();
    }
    public void setAutoCorrect(boolean enabled) { store.edit().putBoolean(AUTO, enabled).apply(); }
    void setAdaptivePace(boolean enabled) { store.edit().putBoolean(ADAPTIVE_PACE, enabled).apply(); }
    void setLearnLines(boolean enabled) { store.edit().putBoolean(LEARN_LINES, enabled).apply(); }
    void setLearnTypos(boolean enabled) { store.edit().putBoolean(LEARN_TYPOS, enabled).apply(); }
    public void setIncognito(boolean enabled) { store.edit().putBoolean(INCOGNITO, enabled).apply(); }

    public SpatialModel model() {
        String adjusted = store.getString("adjusted" + current(), "");
        return adjusted.isEmpty() ? model(current()) : SpatialModel.decode(adjusted);
    }

    public void rememberRepairs(int index, SpatialModel adjusted) {
        // Preserve revision zero as a fixed baseline and keep the original fitted map in history.
        if (index > 0 && index == current()) {
            store.edit().putString("adjusted" + index, adjusted.encode()).apply();
        }
    }

    SpatialModel comparisonModel() {
        String saved = store.getString("comparison" + current(), "");
        return saved.isEmpty() ? null : SpatialModel.decode(saved);
    }

    private SpatialModel model(int index) {
        String saved = store.getString("map" + index, "");
        return saved.isEmpty() ? new SpatialModel() : SpatialModel.decode(saved);
    }

    public void select(int index) {
        if (index >= 0 && index <= count()) store.edit().putInt(CURRENT, index).apply();
    }

    void save(int row, int gap, SpatialModel model, SpatialModel comparison) {
        int index = count() + 1;
        // A previous layout can keep learning, so freeze the map used for this comparison.
        store.edit().putInt(CURRENT, index).putInt(COUNT, index)
            .putLong("date" + index, System.currentTimeMillis())
            .putInt("row" + index, row).putInt("gap" + index, gap)
            .putString("comparison" + index, comparison == null ? "" : comparison.encode())
            .putString("map" + index, model.encode()).apply();
    }
}
