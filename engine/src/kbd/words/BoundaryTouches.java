package kbd.words;

import kbd.spatial.KeyLayout;
import kbd.spatial.SpatialModel;

/** Short-lived evidence for a single missing separator or Shift in the active run. */
final class BoundaryTouches {
    private static final int MAX_TAPS = BoundaryRanking.MAX_SOURCE_LENGTH;
    private static final int NONE = -1;
    // Require a close contest between the selected key and the learned control.
    // A quarter of a row allows shallow misses but excludes key-centre hits.
    private static final double MAX_OUTSIDE = .24;
    private static final double MAX_MARGIN_GAP = 2 * MAX_OUTSIDE;
    private static final KeyLayout.Key SPACE = KeyLayout.key("Space");
    private static final KeyLayout.Key SHIFT = KeyLayout.key("Shift");

    private final StringBuilder typed = new StringBuilder(MAX_TAPS);
    private SpatialModel map;
    private int revision;
    private boolean shift;
    private int space = NONE;
    private double closest = Double.POSITIVE_INFINITY;
    private boolean overflow;

    void clear() {
        typed.setLength(0);
        shift = false;
        space = NONE;
        closest = Double.POSITIVE_INFINITY;
        map = null;
        overflow = false;
    }

    void append(String text, SpatialModel incoming, float x, float y) {
        if (text == null || text.isEmpty()) {
            clear();
            return;
        }
        if (text.length() == 1) {
            appendTap(text.charAt(0), incoming, x, y);
        } else {
            // A batch can supply spelling, but its one coordinate cannot describe each letter.
            for (int i = 0; i < text.length(); i++) {
                appendTap(text.charAt(i), null, Float.NaN, Float.NaN);
            }
        }
    }

    private void appendTap(char letter, SpatialModel incoming, float x, float y) {
        char key = Character.toUpperCase(letter);
        if (key != '.' && (key < 'A' || key > 'Z')) {
            clear();
            return;
        }
        if (overflow || typed.length() == MAX_TAPS) {
            overflow = true;
            return;
        }
        if (map != null && (!current() || incoming != null && map != incoming)) clear();
        if (incoming != null) {
            map = incoming;
            revision = map.samples();
        }
        if (key == 'A' && typed.length() == 0) {
            shift = Double.isFinite(edgeGap(key, SHIFT, incoming, x, y));
        } else if (key == '.' || typed.length() > 0 && !hasDot()) {
            double gap = edgeGap(key, SPACE, incoming, x, y);
            if (key == '.' && (typed.length() == 0 || hasDot() || !Double.isFinite(gap))) {
                clear();
                return;
            }
            if (key == '.' || gap < closest) {
                space = typed.length();
                closest = gap;
            }
        }
        typed.append(letter);
    }

    private boolean hasDot() {
        return space != NONE && typed.charAt(space) == '.';
    }

    private static double edgeGap(char key, KeyLayout.Key target, SpatialModel map, float x, float y) {
        if (map == null || !Float.isFinite(x) || !Float.isFinite(y)) return Double.POSITIVE_INFINITY;
        double margin = map.margin(target, x, y);
        if (margin < -MAX_OUTSIDE) return Double.POSITIVE_INFINITY;
        String name = String.valueOf(key);
        double gap = map.margin(KeyLayout.key(name), x, y) - margin;
        return gap <= MAX_MARGIN_GAP && name.equals(map.predict(x, y)) ? gap : Double.POSITIVE_INFINITY;
    }

    private boolean current() {
        return !overflow && (map == null || map.samples() == revision);
    }

    String source() {
        return current() ? typed.toString() : "";
    }

    boolean aligned(String source) {
        if (!current() || typed.length() == 0 || source == null) return false;
        if (source.contentEquals(typed)) return true;
        // A generated gap after the dot has no corresponding touch.
        return hasDot() && source.length() == typed.length() + 1
                && source.startsWith(". ", space)
                && (source.substring(0, space + 1) + source.substring(space + 2)).contentEquals(typed);
    }

    int spaceIndex(String source) {
        return aligned(source) ? space : NONE;
    }

    boolean shiftEdge(String source) {
        return shift && aligned(source);
    }
}
