package kbd.keys;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import kbd.spatial.KeyLayout;

final class KeyboardLayout {
    static final int WIDTH = KeyLayout.WIDTH;
    static final int HEIGHT = KeyLayout.ROWS;
    static final String SHIFT = "Shift";
    static final String BACKSPACE = "Backspace";
    static final String MODE = "?123";
    static final String SPACE = "Space";
    static final String PERIOD = ".";
    static final String ENTER = "Enter";
    static final String GAP = "Gap";

    enum Mode { LETTERS, SYMBOLS, EMOJI }

    static final class Key {
        final String code;
        final float left;
        final float right;
        final int row;

        Key(String code, float left, float right, int row) {
            this.code = code;
            this.left = left;
            this.right = right;
            this.row = row;
        }
    }

    private static final String[][] SYMBOL_ROWS = {
        null,
        {"@", "#", "$", "%", "&", "-", "+", "(", ")", "/"},
        {"*", "\"", "'", ":", ";", "!", "?", "=", "_"},
        {"£", "`", "^", "[", "]", "{", "}", "\\", BACKSPACE},
        {MODE, SPACE, ",", ENTER}
    };

    // The first choice is the UK number-row symbol shown on the key.
    private static final String[][] DIGIT_CHOICES = {
        {")", "°", "₀", "⁰"},
        {"!", "¹", "½", "¼"},
        {"\"", "²", "⅔", "½"},
        {"£", "³", "¾", "⅓"},
        {"$"}, {"%"}, {"^"}, {"&"}, {"*"}, {"("}
    };

    private static final String[][] EMOJI_ROWS = {
        {"😀", "😂", "🥹", "😍", "🥳", "😎", "🤔", "🙃", "😅", "😴"},
        {"👍", "👎", "👏", "🙌", "🙏", "👋", "✌️", "💪", "🤝", "🫶"},
        {"❤️", "🧡", "💛", "💚", "💙", "💜", "🔥", "✨", "🎉"},
        {"💯", "⭐", "☀️", "🌙", "🌈", "🐱", "🐶", "🍕", BACKSPACE},
        null
    };

    private static final List<Key> LETTERS = build(null);
    private static final List<Key> SYMBOLS = build(SYMBOL_ROWS);
    private static final List<Key> EMOJI = build(EMOJI_ROWS);

    static List<Key> keys(Mode mode) {
        switch (mode) {
            case SYMBOLS: return SYMBOLS;
            case EMOJI: return EMOJI;
            default: return LETTERS;
        }
    }

    static Key hit(Mode mode, float x, float y) {
        for (Key key : keys(mode)) {
            if (y >= key.row && y < key.row + 1 && x >= key.left && x < key.right) {
                return key;
            }
        }
        return null;
    }

    static Key named(Mode mode, String code) {
        for (Key key : keys(mode)) {
            if (code.equals(key.code)) return key;
        }
        return null;
    }

    static String[] alternatives(String key, boolean training) {
        if (training) return PERIOD.equals(key) ? new String[]{PERIOD, "?"} : null;
        String[] digit = digitChoices(key);
        if (digit != null) return digit;
        switch (key) {
            case PERIOD: return new String[]{",", ".", "'", "?", "!"};
            case ",": return new String[]{",", ";", ":", "…"};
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

    private static List<Key> build(String[][] rows) {
        List<Key> keys = new ArrayList<>();
        int[] columns = new int[HEIGHT];
        for (KeyLayout.Key geometry : KeyLayout.keys()) {
            int row = geometry.top;
            int column = columns[row]++;
            String code = rows == null || rows[row] == null ? geometry.name : rows[row][column];
            keys.add(new Key(code, geometry.left, geometry.left + geometry.width, row));
        }
        return Collections.unmodifiableList(keys);
    }
}
