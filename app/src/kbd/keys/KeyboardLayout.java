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
        {"~", "`", "^", "[", "]", "{", "}", "\\", BACKSPACE},
        {MODE, SPACE, ",", ENTER}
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
        switch (key) {
            case PERIOD: return new String[]{",", ".", "'", "?", "!"};
            case ",": return new String[]{",", ";", ":", "…"};
            case "1": return new String[]{"¹", "½", "¼"};
            case "2": return new String[]{"²", "⅔", "½"};
            case "3": return new String[]{"³", "¾", "⅓"};
            case "0": return new String[]{"°", "₀", "⁰"};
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
            case "'": return new String[]{"‘", "’", "`"};
            case "\"": return new String[]{"“", "”", "«", "»"};
            default: return null;
        }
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
