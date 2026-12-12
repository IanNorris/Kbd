package kbd.spatial;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Key geometry in units of one letter width horizontally and one row vertically. */
public final class KeyLayout {
    public static final int WIDTH = 10;
    public static final int ROWS = 5;
    private static final Map<String, Key> BY_NAME = createKeys();
    private static final List<Key> KEYS = Collections.unmodifiableList(
            new ArrayList<>(BY_NAME.values()));

    private KeyLayout() {}

    public static List<Key> keys() {
        return KEYS;
    }

    public static Key key(String name) {
        return BY_NAME.get(name);
    }

    static boolean onGrid(float x, float y) {
        return x >= 0 && x < WIDTH && y >= 0 && y < ROWS;
    }

    private static Map<String, Key> createKeys() {
        Map<String, Key> keys = new LinkedHashMap<>();
        letters(keys, "1234567890", 0, 0);
        letters(keys, "QWERTYUIOP", 0, 1);
        letters(keys, "ASDFGHJKL", 0.5f, 2);
        add(keys, "Shift", 0, 3, 1.5f);
        letters(keys, "ZXCVBNM", 1.5f, 3);
        add(keys, "Backspace", 8.5f, 3, 1.5f);
        add(keys, "?123", 0, 4, 1);
        add(keys, "Space", 1, 4, 7);
        add(keys, ".", 8, 4, 1);
        add(keys, "Enter", 9, 4, 1);
        return Collections.unmodifiableMap(keys);
    }

    private static void letters(Map<String, Key> keys, String row, float left, int top) {
        for (int column = 0; column < row.length(); column++) {
            add(keys, String.valueOf(row.charAt(column)), left + column, top, 1);
        }
    }

    private static void add(Map<String, Key> keys, String name, float left, int top, float width) {
        keys.put(name, new Key(name, left, top, width));
    }

    public static final class Key {
        public final String name;
        public final float left;
        public final int top;
        public final float width;

        private Key(String name, float left, int top, float width) {
            this.name = name;
            this.left = left;
            this.top = top;
            this.width = width;
        }

        public float centerX() {
            return left + width / 2;
        }

        public float centerY() {
            return top + 0.5f;
        }

        double margin(double x, double y) {
            double horizontal = Math.min(x - left, left + width - x);
            double vertical = Math.min(y - top, top + 1 - y);
            if (horizontal >= 0 && vertical >= 0) {
                return Math.min(horizontal, vertical);
            }
            return -Math.hypot(Math.min(0, horizontal), Math.min(0, vertical));
        }
    }
}
