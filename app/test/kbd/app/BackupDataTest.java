package kbd.app;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import kbd.backup.BackupFile;
import kbd.keys.ClassicMelodies;
import kbd.keys.HoldDelay;
import kbd.keys.ToneVolume;
import kbd.spatial.SpatialModel;
import kbd.words.AddressBook;
import kbd.words.Editor;
import kbd.words.Predictor;
import kbd.words.TextTraining;
import static kbd.app.BackupData.*;

public final class BackupDataTest {
    public static void main(String[] args) throws Exception {
        Map<String, Object> source = example();
        Map<String, Object> settings = select(source, true, false);
        Map<String, Object> training = select(source, false, true);
        validate(settings);
        validate(training);
        assert settings.get(INCOGNITO).equals(true);
        assert settings.get(AUTO).equals(true);
        assert settings.get(ADAPTIVE_PACE).equals(false);
        assert settings.get(LEARN_LINES).equals(true);
        assert settings.get(LEARN_TYPOS).equals(true);
        assert settings.get(CLASSIC_SELECTION).equals(source.get(CLASSIC_SELECTION));
        assert settings.get(TONE_VOLUME).equals(source.get(TONE_VOLUME));
        assert settings.get(HOLD_DELAY).equals(source.get(HOLD_DELAY));
        assert settings.get(SOFT_PIANO).equals(false);
        assert !settings.containsKey(MODEL) && !settings.containsKey(COUNT);
        assert !training.containsKey(KEY_HAPTICS) && !training.containsKey(INCOGNITO);
        assert !training.containsKey(CLASSIC_SELECTION) && !training.containsKey(TONE_VOLUME);
        assert !training.containsKey(HOLD_DELAY);
        assert !training.containsKey(SOFT_PIANO);
        assert !training.containsKey(ADAPTIVE_PACE);
        assert !training.containsKey(LEARN_LINES);
        assert !training.containsKey(LEARN_TYPOS);
        assert !training.containsKey("test1") && !training.containsKey("unknown");
        assert !training.containsKey("restore-generation");
        assert training.get("adjusted1").equals(source.get("adjusted1"));
        assert training.get(MODEL).equals(source.get(MODEL));
        assert training.get(EMOJI).equals(source.get(EMOJI));
        assert training.get(ADDRESS_HISTORY).equals(source.get(ADDRESS_HISTORY));
        Map<String, Object> both = select(source, true, true);
        char[] password = "example-only".toCharArray();
        Map<String, Object> decoded = BackupFile.decode(BackupFile.encode(both, password), password);
        validate(decoded);
        assert select(decoded, true, false).equals(settings);
        assert select(decoded, false, true).equals(training);
        Predictor restored = Predictor.decode((String) decoded.get(MODEL));
        assert restored.hasTraining();
        assert restored.learnedWords().contains("moonbeam");
        assert restored.typoReport().export().contains("ambeint\tambient\t1");
        restored.clearTraining();
        assert !restored.learnedWords().contains("moonbeam");
        assert restored.typoCount() == 1;
        assert restored.encode().contains("!line\t");
        assert restored.savedWords().contains("GetWithIt");
        assert restored.rejectionCount() == 1;
        assert restored.learnedWords().contains("hello");
        assert restored.paceSamples() == Predictor.PACE_WARMUP_WORDS;
        assert restored.typicalGapMs() == 160;
        restored.resetPace();
        assert restored.paceSamples() == 0;
        assert restored.typicalGapMs() == 0;
        assert restored.savedWords().contains("GetWithIt");
        assert restored.rejectionCount() == 1;
        assert restored.learnedWords().contains("hello");
        Map<String, Object> legacy = new HashMap<>(both);
        legacy.remove(CLASSIC_SELECTION);
        Map<String, Object> migrated = validate(legacy);
        assert migrated.get(CLASSIC_SELECTION).equals(ClassicMelodies.DEFAULT_SELECTION);
        assert migrated.get(TONE_VOLUME).equals(source.get(TONE_VOLUME));
        assert migrated.get(SOFT_PIANO).equals(false);
        legacy.remove(TONE_VOLUME);
        legacy.remove(SOFT_PIANO);
        legacy.remove(ADAPTIVE_PACE);
        legacy.remove(LEARN_LINES);
        legacy.remove(LEARN_TYPOS);
        legacy.remove(HOLD_DELAY);
        migrated = validate(legacy);
        assert migrated.get(CLASSIC_SELECTION).equals(ClassicMelodies.DEFAULT_SELECTION);
        assert migrated.get(TONE_VOLUME).equals(ToneVolume.DEFAULT_PERCENT);
        assert migrated.get(SOFT_PIANO).equals(true);
        assert migrated.get(ADAPTIVE_PACE).equals(true);
        assert migrated.get(LEARN_LINES).equals(false);
        assert migrated.get(LEARN_TYPOS).equals(false);
        assert migrated.get(HOLD_DELAY).equals(HoldDelay.DEVICE_DEFAULT_MS);
        assert !legacy.containsKey(CLASSIC_SELECTION);
        assert !legacy.containsKey(TONE_VOLUME);
        assert !legacy.containsKey(SOFT_PIANO);
        assert !legacy.containsKey(ADAPTIVE_PACE);
        assert !legacy.containsKey(LEARN_LINES);
        assert !legacy.containsKey(LEARN_TYPOS);
        assert !legacy.containsKey(HOLD_DELAY);
        assert select(migrated, false, true).equals(training);
        Map<String, Object> beforeToneControls = new HashMap<>(settings);
        beforeToneControls.remove(TONE_VOLUME);
        beforeToneControls.remove(SOFT_PIANO);
        migrated = validate(beforeToneControls);
        assert migrated.get(TONE_VOLUME).equals(ToneVolume.DEFAULT_PERCENT);
        assert migrated.get(SOFT_PIANO).equals(true);
        assert migrated.get(CLASSIC_SELECTION).equals(source.get(CLASSIC_SELECTION));
        assert migrated.get(ADAPTIVE_PACE).equals(false);
        Map<String, Object> defaults = select(new HashMap<>(), true, false);
        assert defaults.get(CLASSIC_SELECTION).equals(ClassicMelodies.DEFAULT_SELECTION);
        assert defaults.get(TONE_VOLUME).equals(ToneVolume.DEFAULT_PERCENT);
        assert defaults.get(SOFT_PIANO).equals(true);
        assert defaults.get(ADAPTIVE_PACE).equals(true);
        assert defaults.get(LEARN_LINES).equals(false);
        assert defaults.get(LEARN_TYPOS).equals(false);
        assert defaults.get(HOLD_DELAY).equals(HoldDelay.DEVICE_DEFAULT_MS);
        for (int delay : new int[]{HoldDelay.DEVICE_DEFAULT_MS, HoldDelay.MIN_MS, HoldDelay.MAX_MS}) {
            Map<String, Object> timed = new HashMap<>(settings);
            timed.put(HOLD_DELAY, delay);
            assert validate(timed).equals(timed);
        }
        Map<String, Object> muted = new HashMap<>(settings);
        muted.put(TONE_VOLUME, 0);
        assert validate(muted).equals(muted);
        for (String history : new String[]{MODEL, EMOJI, ADDRESS_HISTORY}) {
            Map<String, Object> indented = new HashMap<>(source);
            indented.put(history, source.get(history) + "    ");
            assert select(indented, false, true).equals(training);
            reject(training, history, source.get(history) + "malformed");
        }
        reject(training, "test1", "replay");
        reject(training, "row1", MAX_ROW + 1);
        reject(training, "gap1", -1);
        reject(training, "date1", 0L);
        reject(training, "map1", "bad");
        reject(training, "comparison1", "bad");
        reject(training, "adjusted1", "bad");
        reject(training, CURRENT, 2);
        reject(training, COUNT, Integer.MAX_VALUE);
        reject(training, MODEL, "bad");
        reject(training, ADDRESS_HISTORY, "bad");
        reject(training, EMOJI, "bad");
        reject(training, CLASSIC_SELECTION, ClassicMelodies.DEFAULT_SELECTION);
        reject(training, TONE_VOLUME, ToneVolume.DEFAULT_PERCENT);
        reject(training, HOLD_DELAY, HoldDelay.QUICK_PRESET_MS);
        reject(training, SOFT_PIANO, true);
        reject(training, ADAPTIVE_PACE, true);
        reject(training, LEARN_LINES, true);
        reject(training, LEARN_TYPOS, true);
        reject(settings, CLASSICS, "true");
        reject(settings, CLASSIC_SELECTION, 0);
        reject(settings, CLASSIC_SELECTION, -1);
        reject(settings, CLASSIC_SELECTION, ClassicMelodies.DEFAULT_SELECTION | (1 << ClassicMelodies.count()));
        reject(settings, CLASSIC_SELECTION, (long) ClassicMelodies.DEFAULT_SELECTION);
        reject(settings, TONE_VOLUME, -1);
        reject(settings, TONE_VOLUME, ToneVolume.MAX_PERCENT + 1);
        reject(settings, TONE_VOLUME, (long) ToneVolume.DEFAULT_PERCENT);
        reject(settings, TONE_VOLUME, "50");
        reject(settings, HOLD_DELAY, -1);
        reject(settings, HOLD_DELAY, HoldDelay.MIN_MS - 1);
        reject(settings, HOLD_DELAY, HoldDelay.MAX_MS + 1);
        reject(settings, HOLD_DELAY, (long) HoldDelay.QUICK_PRESET_MS);
        reject(settings, HOLD_DELAY, "170");
        reject(settings, SOFT_PIANO, "true");
        reject(settings, ADAPTIVE_PACE, "true");
        reject(settings, LEARN_LINES, "true");
        reject(settings, LEARN_TYPOS, "true");
        reject(settings, LEARN_LINES, 1);
        reject(settings, LEARN_TYPOS, 1);
        reject(settings, KEY_HAPTICS, null);
        reject(legacy, KEY_HAPTICS, null);
        removeRevisions(source, source::remove);
        assert !source.containsKey("test1") && !source.containsKey("map1");
        assert source.containsKey(INCOGNITO);
        validate(select(new HashMap<>(), true, true));
    }

    private static Map<String, Object> example() throws Exception {
        Map<String, Object> source = new HashMap<>();
        source.put(INCOGNITO, true);
        source.put(CLASSIC_SELECTION, ClassicMelodies.bit(0) | ClassicMelodies.bit(ClassicMelodies.count() - 1));
        source.put(TONE_VOLUME, 35);
        source.put(HOLD_DELAY, HoldDelay.QUICK_PRESET_MS + 1);
        source.put(SOFT_PIANO, false);
        source.put(ADAPTIVE_PACE, false);
        source.put(LEARN_LINES, true);
        source.put(LEARN_TYPOS, true);
        source.put(CURRENT, 1);
        source.put(COUNT, 1);
        source.put("row1", DEFAULT_ROW);
        source.put("gap1", 0);
        source.put("date1", 1L);
        SpatialModel map = new SpatialModel();
        source.put("map1", map.encode());
        map.learn("A", 1, 2.5f);
        source.put("adjusted1", map.encode());
        source.put("test1", "replay");
        source.put("unknown", "do not export");
        source.put("restore-generation", 2L);
        AddressBook book = new AddressBook();
        book.remember("dev@example.test");
        source.put(ADDRESS_HISTORY, book.encode());
        source.put(EMOJI, "😀\t3\n");
        Predictor model = new Predictor();
        Editor editor = new Editor(model, "chat", false, true);
        editor.type("", "hello");
        editor.type("hello", " ");
        editor.type("hello ", "w");
        assert !model.encode().equals(new Predictor().encode());
        assert model.addWord("GetWithIt");
        Editor feedback = new Editor(model, "chat", false, true);
        feedback.type("", "dont");
        feedback.confirmEdit(feedback.accept("dont", 0));
        assert model.rejectionCount() == 1;
        Editor signOff = new Editor(model, "chat", false, true);
        signOff.setLearnLines(true);
        signOff.confirmEdit(signOff.type("", "Cheers,"));
        signOff.confirmEdit(signOff.type("Cheers,", "\n"));
        signOff.confirmEdit(signOff.type("Cheers,\n", "Ava"));
        signOff.finishLines();
        model.replaceTraining(TextTraining.read(new ByteArrayInputStream(
                "lunar\nmoonbeam".getBytes(StandardCharsets.UTF_8))));
        Editor repair = new Editor(model, "chat", false, true);
        repair.setLearnTypos(true);
        enter(repair, "ambeint");
        repair.confirmEdit(repair.deleteWord("ambeint"));
        repair.finishDelete();
        enter(repair, "ambient ");
        String pace = "!pace\t" + Predictor.PACE_WARMUP_WORDS + "\t160000\n";
        source.put(MODEL, Predictor.decode(model.encode() + pace).encode());
        return source;
    }

    private static void enter(Editor editor, String text) {
        for (int index = 0; index < text.length(); index++) {
            editor.confirmEdit(editor.type(text.substring(0, index), text.substring(index, index + 1)));
        }
    }

    private static void reject(Map<String, Object> source, String key, Object value) {
        Map<String, Object> damaged = new HashMap<>(source);
        if (value == null) damaged.remove(key);
        else damaged.put(key, value);
        try {
            validate(damaged);
            throw new AssertionError("Accepted damaged " + key);
        } catch (IllegalArgumentException expected) {
            // Rejection must happen before any preferences are changed.
        }
    }
}
