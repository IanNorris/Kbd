package kbd.words;

import java.util.Arrays;
import kbd.chars.TouchDecoder;
import kbd.spatial.KeyLayout;
import kbd.spatial.SpatialModel;

/** Physical letter taps for the current editor word. */
final class TouchWord {
    private static final int MAX_LENGTH = 32;
    private final char[] letters = new char[MAX_LENGTH];
    private final float[] xs = new float[MAX_LENGTH];
    private final float[] ys = new float[MAX_LENGTH];
    private SpatialModel map;
    private int sampleCount;
    private int length;
    private TouchDecoder cachedDecoder;
    private String cachedCandidate = "";

    void clear() {
        length = 0;
        map = null;
        cachedDecoder = null;
        cachedCandidate = "";
    }

    void append(String text, SpatialModel incoming, float x, float y) {
        char letter = singleLetter(text);
        if (incoming == null || letter == 0 || !Float.isFinite(x) || !Float.isFinite(y)
                || letter != singleLetter(incoming.predict(x, y))) {
            clear();
            return;
        }

        if (map != incoming || sampleCount != incoming.samples()) {
            clear();
            map = incoming;
            sampleCount = incoming.samples();
        }
        if (length >= MAX_LENGTH) {
            // Once the run is too long, keep later taps from forming a partial word.
            length = MAX_LENGTH + 1;
            return;
        }
        letters[length] = letter;
        xs[length] = x;
        ys[length] = y;
        length++;
        cachedDecoder = null;
        cachedCandidate = "";
    }

    String candidate(String prefix, TouchDecoder decoder) {
        if (!aligned(prefix) || decoder == null) {
            return "";
        }
        if (cachedDecoder != decoder) {
            String decoded = decoder.decode(map, Arrays.copyOf(xs, length), Arrays.copyOf(ys, length));
            cachedCandidate = matches(decoded) ? "" : decoded;
            cachedDecoder = decoder;
        }
        return cachedCandidate;
    }

    double[][] margins(String prefix, KeyLayout.Key[] keys) {
        if (!aligned(prefix)) return null;
        double[][] margins = new double[length][keys.length];
        for (int tap = 0; tap < length; tap++) {
            for (int key = 0; key < keys.length; key++) {
                margins[tap][key] = map.margin(keys[key], xs[tap], ys[tap]);
            }
        }
        return margins;
    }

    private boolean aligned(String prefix) {
        if (map == null || length == 0 || length > MAX_LENGTH) return false;
        if (sampleCount == map.samples() && matches(prefix)) return true;
        clear();
        return false;
    }

    private boolean matches(String text) {
        if (text == null || text.length() != length) {
            return false;
        }
        for (int i = 0; i < length; i++) {
            if (asciiUpper(text.charAt(i)) != letters[i]) {
                return false;
            }
        }
        return true;
    }

    private static char singleLetter(String text) {
        if (text == null || text.length() != 1) {
            return 0;
        }
        char upper = asciiUpper(text.charAt(0));
        return upper >= 'A' && upper <= 'Z' ? upper : 0;
    }

    private static char asciiUpper(char letter) {
        return letter >= 'a' && letter <= 'z' ? (char) (letter - 'a' + 'A') : letter;
    }
}
