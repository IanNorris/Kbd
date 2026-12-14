package kbd.app;

import java.util.HashMap;
import java.util.Map;
import kbd.keys.ClassicMelodies;
import kbd.keys.EmojiUsage;
import kbd.keys.HoldDelay;
import kbd.keys.ToneVolume;
import kbd.spatial.SpatialModel;
import kbd.words.AddressBook;
import kbd.words.Predictor;

/** Explicitly select transferable profile fields. Replays and diagnostics stay separate. */
final class BackupData {
    static final int DEFAULT_ROW = 54, MIN_ROW = 36, MAX_ROW = 76, MAX_GAP = 144;
    static final String CURRENT = "current", COUNT = "count";
    static final String MODEL = "model", EMOJI = "usage", ADDRESS_HISTORY = "address-history";
    static final String COMMA_LEFT_OF_SPACE = "comma-left-of-space", KEY_HAPTICS = "key-haptics";
    static final String KEY_SOUNDS = "key-sounds", MELODY = "trailer-melody", CLASSICS = "classic-melodies";
    static final String CLASSIC_SELECTION = "classic-selection";
    static final String TONE_VOLUME = "tone-volume", SOFT_PIANO = "soft-piano";
    static final String HOLD_DELAY = "hold-delay-ms";
    static final String REMEMBER_ADDRESSES = "remember-addresses", AUTO = "auto-correct";
    static final String ADAPTIVE_PACE = "adaptive-pace";
    static final String LEARN_TYPOS = "learn-typos";
    static final String LEARN_LINES = "learn-lines";
    static final String INCOGNITO = "incognito", DIAGNOSTIC = "diagnostic";
    private static final String[] DEFAULT_OFF = {
        COMMA_LEFT_OF_SPACE, KEY_HAPTICS, KEY_SOUNDS, INCOGNITO, DIAGNOSTIC, LEARN_LINES, LEARN_TYPOS
    };
    private static final String[] DEFAULT_ON = {MELODY, CLASSICS, SOFT_PIANO, REMEMBER_ADDRESSES, AUTO, ADAPTIVE_PACE};
    private static final String[] SETTINGS_WITH_RESTORE_DEFAULTS = {
        CLASSIC_SELECTION, TONE_VOLUME, SOFT_PIANO, ADAPTIVE_PACE, HOLD_DELAY, LEARN_LINES, LEARN_TYPOS
    };
    private static final int MAX_LAYOUTS = 1000;
    private static final int MAX_MAP_LENGTH = 16_384;
    private static final int MAX_EMOJI_LENGTH = 32_768;
    // A base64 row can include the app id, three context words and one successor.
    private static final int MAX_LANGUAGE_ROW_LENGTH = 2048;
    // Reject pathological line counts before handing variable-length data to tolerant local readers.
    private static final int MAX_LANGUAGE_ROWS = 40_000;
    private static final String[] REVISION_KEYS = {"date", "row", "gap", "map", "comparison", "adjusted", "test"};

    private BackupData() {}

    static Map<String, Object> select(Map<String, ?> source, boolean settings, boolean training) {
        require(settings || training);
        Map<String, Object> result = new HashMap<>();
        if (settings) {
            for (String key : DEFAULT_OFF) copy(result, source, key, false);
            for (String key : DEFAULT_ON) copy(result, source, key, true);
            int selection = copy(result, source, CLASSIC_SELECTION, ClassicMelodies.DEFAULT_SELECTION);
            require(ClassicMelodies.validSelection(selection));
            int volume = copy(result, source, TONE_VOLUME, ToneVolume.DEFAULT_PERCENT);
            require(ToneVolume.valid(volume));
            int holdDelay = copy(result, source, HOLD_DELAY, HoldDelay.DEVICE_DEFAULT_MS);
            require(HoldDelay.valid(holdDelay));
        }
        if (training) {
            int count = copy(result, source, COUNT, 0);
            int active = copy(result, source, CURRENT, 0);
            require(count >= 0 && count <= MAX_LAYOUTS && active >= 0 && active <= count);
            for (int i = 1; i <= count; i++) copyLayout(result, source, i);
            copyHistory(result, source);
        }
        return result;
    }

    private static void copyHistory(Map<String, Object> result, Map<String, ?> source) {
        String model = copy(result, source, MODEL, "");
        String addresses = copy(result, source, ADDRESS_HISTORY, "");
        String emoji = copy(result, source, EMOJI, "");
        require(emoji.length() <= MAX_EMOJI_LENGTH);
        if (!addresses.isEmpty()) canonical(result, ADDRESS_HISTORY, addresses, AddressBook.decode(addresses).encode());
        canonical(result, EMOJI, emoji, EmojiUsage.canonical(emoji));
        int rows = 0;
        int start = 0;
        for (int i = 0; i < model.length(); i++) {
            require(i - start <= MAX_LANGUAGE_ROW_LENGTH);
            if (model.charAt(i) == '\n') {
                require(++rows <= MAX_LANGUAGE_ROWS);
                start = i + 1;
            }
        }
        if (!model.isEmpty()) canonical(result, MODEL, model, Predictor.decode(model).encode());
    }

    private static void canonical(Map<String, Object> result, String key, String local, String encoded) {
        // Some migrated XML values include indentation after the last newline. Never drop records.
        require(local.trim().equals(encoded.trim()));
        result.put(key, encoded);
    }

    static Map<String, Object> validate(Map<String, ?> data) {
        boolean settings = data.containsKey(INCOGNITO);
        Map<String, Object> result = select(data, settings, data.containsKey(COUNT));
        if (settings) {
            // Older settings backups use the installation default for each field they predate.
            Map<String, Object> migrated = new HashMap<>(data);
            for (String key : SETTINGS_WITH_RESTORE_DEFAULTS) {
                if (!data.containsKey(key)) migrated.put(key, result.get(key));
            }
            data = migrated;
        }
        // Require every other setting so missing entries cannot reset saved preferences.
        require(result.equals(data));
        return result;
    }

    static void removeRevisions(Map<String, ?> values, java.util.function.Consumer<String> remove) {
        int count = (Integer) values.get(COUNT);
        for (int i = 1; i <= count; i++) {
            for (String key : REVISION_KEYS) remove.accept(key + i);
        }
    }

    private static void copyLayout(Map<String, Object> result, Map<String, ?> source, int i) {
        int row = copy(result, source, "row" + i, -1);
        int gap = copy(result, source, "gap" + i, -1);
        require(row >= MIN_ROW && row <= MAX_ROW && gap >= 0 && gap <= MAX_GAP);
        require(copy(result, source, "date" + i, 0L) > 0);
        copyMap(result, source, "map" + i, true);
        copyMap(result, source, "adjusted" + i, false);
        copyMap(result, source, "comparison" + i, false);
    }

    private static void copyMap(Map<String, Object> result, Map<String, ?> source, String key, boolean required) {
        String encoded = copy(result, source, key, "");
        if (!required && encoded.isEmpty()) return;
        require(encoded.length() <= MAX_MAP_LENGTH);
        canonical(result, key, encoded, SpatialModel.decode(encoded.trim()).encode());
    }

    private static <T> T copy(Map<String, Object> result, Map<String, ?> source, String key, T fallback) {
        Object value = source.get(key);
        if (value == null) value = fallback;
        require(fallback.getClass().isInstance(value));
        result.put(key, value);
        @SuppressWarnings("unchecked") T typed = (T) value;
        return typed;
    }

    private static void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException("Invalid Kbd profile");
    }
}
