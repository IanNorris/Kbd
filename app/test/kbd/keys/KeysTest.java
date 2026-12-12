package kbd.keys;

public final class KeysTest {
    public static void main(String[] args) {
        layout();
        punctuation();
        cursor();
        picker();
    }

    private static void layout() {
        expect("Q", hit(0.5f, 1.5f));
        expect("A", hit(0.5f, 2.5f));
        expect(null, hit(0.49f, 2.5f));
        expect("Shift", hit(1.49f, 3.5f));
        expect("Z", hit(1.5f, 3.5f));
        expect("N", hit(6.9f, 3.5f));
        expect("Backspace", hit(8.5f, 3.5f));
        expect("?123", hit(0.5f, 4.5f));
        expect("Space", hit(1.0f, 4.5f));
        expect("Space", hit(5.0f, 4.5f));
        expect("Space", hit(7.9f, 4.5f));
        expect(".", hit(8.5f, 4.5f));
        expect("Enter", hit(9.5f, 4.5f));
        expect(null, hit(4f, 5f));
        expect("@", KeyboardLayout.hit(KeyboardLayout.Mode.SYMBOLS, 0.5f, 1.5f).code);
        expect("😀", KeyboardLayout.hit(KeyboardLayout.Mode.EMOJI, 0.5f, 0.5f).code);
    }

    private static void punctuation() {
        KeyPress press = period();
        press.move(8.56f, 4.59f);
        expect(".", press.periodAction());

        press = period();
        press.move(8.62f, 5.2f);
        expect(",", press.periodAction());

        press = period();
        press.move(8.46f, 3.9f);
        expect("'", press.periodAction());

        press = period();
        press.move(9.3f, 5.0f);
        expect(null, press.periodAction());
    }

    private static void cursor() {
        KeyPress press = new KeyPress(null, "Space", 7.79f, 4.5f);
        press.move(8.39f, 4.53f);
        expect(true, press.horizontalSwipe());
        expect(2, press.cursorSteps());
        press.move(8.55f, 4.52f);
        expect(0, press.cursorSteps());
        press.move(8.68f, 4.53f);
        expect(1, press.cursorSteps());
        press.move(8.36f, 4.53f);
        expect(-1, press.cursorSteps());
    }

    private static void picker() {
        KeyPress press = period();
        KeyboardPicker picker = new KeyboardPicker(press, KeyboardLayout.alternatives("."), false);
        for (int index = 0; index < picker.choices.length; index++) {
            expect(picker.choices[index], picker.choice(picker.centerOf(index), picker.top + 0.1f));
        }
        expect(null, picker.choice(picker.centerOf(0), press.y));
        expect(true, picker.left + picker.width() < KeyboardLayout.WIDTH);
    }

    private static KeyPress period() {
        KeyboardLayout.Key key = KeyboardLayout.hit(KeyboardLayout.Mode.LETTERS, 8.5f, 4.5f);
        return new KeyPress(key, key.code, 8.5f, 4.5f);
    }

    private static String hit(float x, float y) {
        KeyboardLayout.Key key = KeyboardLayout.hit(KeyboardLayout.Mode.LETTERS, x, y);
        return key == null ? null : key.code;
    }

    private static void expect(Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError("Expected " + expected + " but got " + actual);
        }
    }
}
