package kbd.keys;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import kbd.spatial.KeyLayout;
import kbd.spatial.SpatialModel;

final class KeyboardLayout {
    static final int WIDTH = KeyLayout.WIDTH;
    static final int HEIGHT = KeyLayout.ROWS;
    static final String SHIFT = "Shift";
    static final String BACKSPACE = "Backspace";
    static final String MODE = "?123";
    static final String SETTINGS = "Settings";
    static final String SPACE = "Space";
    static final String COMMA = ",";
    static final String PERIOD = ".";
    static final String ENTER = "Enter";
    static final String GAP = "Gap";
    // Align the comma edge with the diagnostic overlay's eighth-key sampling grid.
    private static final float COMMA_KEY_WIDTH = 0.75f;
    private static final float SETTINGS_KEY_WIDTH = 1f;

    enum Mode {
        LETTERS, SYMBOLS, EMOJI;

        Mode next() {
            switch (this) {
                case LETTERS: return SYMBOLS;
                case SYMBOLS: return EMOJI;
                default: return LETTERS;
            }
        }
    }

    static final class Key {
        final String code;
        final float left;
        final float right;
        final int row;
        final int note;

        Key(String code, float left, float right, int row, int column) {
            this.code = code;
            this.left = left;
            this.right = right;
            this.row = row;
            note = KeyNotes.forPosition(code, row, column);
        }
    }

    private static final String[][] SYMBOL_ROWS = {
        null,
        {"@", "#", "$", "%", "&", "-", "+", "(", ")", "/"},
        {"*", "\"", "'", ":", ";", "!", "?", "=", "_"},
        {"£", "`", "^", "[", "]", "{", "}", "\\", BACKSPACE},
        {MODE, SPACE, COMMA, ENTER}
    };

    // The first choice is the UK number-row symbol shown on the key.
    private static final String[][] DIGIT_CHOICES = {
        {")", "°", "₀", "⁰"},
        {"!", "¹", "½", "¼"},
        {"\"", "²", "⅔", "½"},
        {"£", "³", "¾", "⅓"},
        {"$"}, {"%"}, {"^"}, {"&"}, {"*"}, {"("}
    };

    private static final List<Key> LETTERS = build(null, false);
    private static final List<Key> LETTERS_WITH_COMMA = build(null, true);
    private static final List<Key> SYMBOLS = build(SYMBOL_ROWS, false);

    static List<Key> keys(Mode mode, boolean commaLeftOfSpace) {
        switch (mode) {
            case SYMBOLS: return SYMBOLS;
            case EMOJI: return Collections.emptyList();
            default: return commaLeftOfSpace ? LETTERS_WITH_COMMA : LETTERS;
        }
    }

    static Key hit(List<Key> keys, float x, float y) {
        for (Key key : keys) {
            if (y >= key.row && y < key.row + 1 && x >= key.left && x < key.right) {
                return key;
            }
        }
        return null;
    }

    static Key named(List<Key> keys, String code) {
        for (Key key : keys) {
            if (code.equals(key.code)) return key;
        }
        return null;
    }

    static String resolveLetterKey(String drawnKey, SpatialModel model, float x, float y) {
        // The stored map still assigns the left edge of Space to its original key.
        if (COMMA.equals(drawnKey) || controlKey(drawnKey)) return drawnKey;
        String prediction = model == null ? SpatialModel.baseline(x, y) : model.predict(x, y);
        return controlKey(prediction) || prediction == null ? drawnKey : prediction;
    }

    private static boolean controlKey(String code) {
        return MODE.equals(code) || BACKSPACE.equals(code) || ENTER.equals(code);
    }

    static String[] alternatives(String key, boolean training) {
        if (training) return PERIOD.equals(key) ? new String[]{PERIOD, "?"} : null;
        String[] digit = digitChoices(key);
        if (digit != null) return digit;
        switch (key) {
            case PERIOD: return new String[]{COMMA, PERIOD, "'", "?", "!"};
            case COMMA: return new String[]{COMMA, ";", ":", "…"};
            case "A": return new String[]{"à", "á", "â", "ä", "æ"};
            case "C": return new String[]{"ç", "¢", "©"};
            case "E": return new String[]{"è", "é", "ê", "ë", "€"};
            case "I": return new String[]{"ì", "í", "î", "ï"};
            case "N": return new String[]{"ñ"};
            case "O": return new String[]{"ò", "ó", "ô", "ö", "œ"};
            case "S": return new String[]{"ß", "$", "§"};
            case "U": return new String[]{"ù", "ú", "û", "ü"};
            case "Y": return new String[]{"ý", "ÿ", "¥"};
            case "$": return new String[]{"€", "£", "¥", "¢"};
            case "-": return new String[]{"–", "—", "−", "•"};
            case "`": return new String[]{"~"};
            case "'": return new String[]{"‘", "’", "`"};
            case "\"": return new String[]{"“", "”", "«", "»"};
            default: return null;
        }
    }

    static String digitHint(String code) {
        String[] choices = digitChoices(code);
        return choices == null ? null : choices[0];
    }

    private static String[] digitChoices(String code) {
        if (code.length() != 1) return null;
        int digit = code.charAt(0) - '0';
        return digit >= 0 && digit < DIGIT_CHOICES.length ? DIGIT_CHOICES[digit] : null;
    }

    private static List<Key> build(String[][] rows, boolean commaLeftOfSpace) {
        List<Key> keys = new ArrayList<>();
        int[] columns = new int[HEIGHT];
        for (KeyLayout.Key geometry : KeyLayout.keys()) {
            int row = geometry.top;
            int column = columns[row]++;
            String code = rows == null || rows[row] == null ? geometry.name : rows[row][column];
            float left = geometry.left;
            if (SPACE.equals(code)) {
                if (rows == SYMBOL_ROWS) {
                    keys.add(new Key(SETTINGS, left, left + SETTINGS_KEY_WIDTH, row, column));
                    left += SETTINGS_KEY_WIDTH;
                } else if (commaLeftOfSpace) {
                    keys.add(new Key(COMMA, left, left + COMMA_KEY_WIDTH, row, column));
                    left += COMMA_KEY_WIDTH;
                }
            }
            keys.add(new Key(code, left, geometry.left + geometry.width, row, column));
        }
        return Collections.unmodifiableList(keys);
    }
}
