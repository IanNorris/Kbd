package kbd.keys;

import java.util.Locale;

final class KeyboardPicker {
    private static final float HEIGHT = 0.94f;
    private static final float WIDTH_PER_CHOICE = 0.94f;
    private static final float SIDE_MARGIN = 0.15f;
    private static final int DEFAULT_DIGIT_CHOICE = 0;

    final KeyPress owner;
    final String[] choices;
    final float left;
    final float top;
    private final boolean digit;

    KeyboardPicker(KeyPress owner, KeyboardLayout.Key anchor, String[] choices, boolean shifted) {
        this.owner = owner;
        this.choices = choices.clone();
        digit = KeyboardLayout.digitHint(anchor.code) != null;
        if (shifted) {
            for (int index = 0; index < choices.length; index++) {
                this.choices[index] = choices[index].toUpperCase(Locale.ROOT);
            }
        }
        float center = (anchor.left + anchor.right) / 2;
        left = Math.max(SIDE_MARGIN,
            Math.min(center - width() / 2, KeyboardLayout.WIDTH - width() - SIDE_MARGIN));
        top = anchor.row == 0 ? 1 : anchor.row - HEIGHT;
    }

    float width() {
        return choices.length * WIDTH_PER_CHOICE;
    }

    float bottom() {
        return top + HEIGHT;
    }

    int index(float x, float y) {
        if (x < left || x >= left + width() || y < top || y >= bottom()) return -1;
        return (int) ((x - left) / WIDTH_PER_CHOICE);
    }

    float centerOf(int index) {
        return left + (index + 0.5f) * WIDTH_PER_CHOICE;
    }

    String choice(float x, float y) {
        int index = index(x, y);
        return index < 0 ? null : choices[index];
    }

    boolean hasDefaultChoice() {
        return digit;
    }

    int highlightedChoice() {
        return digit && !owner.moved ? DEFAULT_DIGIT_CHOICE : index(owner.lastX, owner.lastY);
    }

    boolean staysOpen(KeyPress released) {
        return !digit && stationaryOwner(released);
    }

    String releaseChoice(KeyPress released, float x, float y) {
        return digit && stationaryOwner(released) ? choices[DEFAULT_DIGIT_CHOICE] : choice(x, y);
    }

    private boolean stationaryOwner(KeyPress released) {
        return released == owner && !owner.moved;
    }
}
