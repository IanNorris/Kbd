package kbd.words;

import kbd.spatial.KeyLayout;

/** Letter neighborhoods on the stock QWERTY layout. */
final class KeyNeighbors {
    private static final int ALPHABET_LENGTH = 26;
    // A staggered adjacent row can contribute two neighbors without admitting a two-key jump.
    private static final float MAX_COLUMN_DISTANCE = 1;
    private static final int MAX_ROW_DISTANCE = 1;
    private static final String[] NEIGHBORS = neighbors();

    private KeyNeighbors() {}

    static String letters(char lowercase) {
        int index = lowercase - 'a';
        return index >= 0 && index < ALPHABET_LENGTH ? NEIGHBORS[index] : "";
    }

    static boolean adjacent(char source, char target) {
        return letters(source).indexOf(target) >= 0;
    }

    private static String[] neighbors() {
        String[] result = new String[ALPHABET_LENGTH];
        for (char letter = 'A'; letter <= 'Z'; letter++) {
            KeyLayout.Key key = KeyLayout.key(String.valueOf(letter));
            StringBuilder neighbors = new StringBuilder();
            for (KeyLayout.Key candidate : KeyLayout.keys()) {
                char name = candidate.name.charAt(0);
                if (candidate.name.length() == 1 && name >= 'A' && name <= 'Z' && candidate != key
                        && Math.abs(candidate.centerX() - key.centerX()) <= MAX_COLUMN_DISTANCE
                        && Math.abs(candidate.top - key.top) <= MAX_ROW_DISTANCE) {
                    neighbors.append(Character.toLowerCase(name));
                }
            }
            result[letter - 'A'] = neighbors.toString();
        }
        return result;
    }
}
