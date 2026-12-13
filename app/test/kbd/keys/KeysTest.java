package kbd.keys;

public final class KeysTest {
    private static final float KEY_DP = 42;
    private static final float ROW_DP = 54;

    public static void main(String[] args) {
        layout();
        punctuation();
        punctuationOrigins();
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
        expect(false, periodSample(press, 8.56f, 4.59f));
        expect(null, press.periodFlick());
        expect(false, press.periodSideways());
        expect(".", press.code);

        press = press(8.55f, 4.88f, ".");
        expect(true, periodSample(press, 8.64f, 5.04f));
        expect(",", press.periodFlick());
        expect(false, periodSample(press, 8.59f, 4.89f));
        expect(",", press.periodFlick());

        press = press(8.5f, 4.11f, ".");
        expect(true, periodSample(press, 8.64f, 3.94f));
        expect("'", press.periodFlick());

        press = period();
        expect(false, periodSample(press, 8.8f, 4.72f));
        expect(false, press.periodSideways());
        expect(false, periodSample(press, 9.1f, 4.6f));
        expect(true, press.periodSideways());

        press = period();
        press.move(8.65f, 4.62f);
        expect(true, press.detectPeriodFlick(KEY_DP, 76));
        expect(",", press.periodFlick());

        press = period();
        press.used = true;
        expect(false, periodSample(press, 8.55f, 4.17f));
        expect(null, press.periodFlick());
    }

    private static void punctuationOrigins() {
        KeyPress press = press(8.27f, 3.92f, ".");
        expect("M", press.physical.code);
        expect(true, press.periodOrigin());
        expect(true, periodSample(press, 8.19f, 3.75f));
        expect("'", press.periodFlick());

        press = press(8.55f, 4.12f, "M");
        expect(true, press.periodOrigin());
        expect(false, periodSample(press, 8.55f, 4.19f));
        expect("M", press.code);

        press = press(8.05f, 4.5f, "Space");
        expect(true, press.periodOrigin());
        expect(true, periodSample(press, 8.08f, 4.68f));
        expect(",", press.periodFlick());

        press = press(7.98f, 4.92f, ".");
        expect("Space", press.physical.code);
        expect(false, press.periodOrigin());
        press.move(8.65f, 4.9f);
        expect(true, press.horizontalSwipe());
        expect(false, press(8.7f, 3.95f, ".").periodOrigin());
        expect(false, press(9.05f, 4.2f, ".").periodOrigin());
    }

    private static boolean periodSample(KeyPress press, float x, float y) {
        press.move(x, y);
        return press.detectPeriodFlick(KEY_DP, ROW_DP);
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
        KeyboardPicker picker = new KeyboardPicker(press, press.physical,
            KeyboardLayout.alternatives("."), false);
        for (int index = 0; index < picker.choices.length; index++) {
            expect(picker.choices[index], picker.choice(picker.centerOf(index), picker.top + 0.1f));
        }
        expect(null, picker.choice(picker.centerOf(0), press.y));
        expect(true, picker.left + picker.width() < KeyboardLayout.WIDTH);

        KeyPress personalized = press(8.27f, 3.92f, ".");
        KeyboardPicker anchored = new KeyboardPicker(personalized, press.physical,
            KeyboardLayout.alternatives("."), false);
        expect(picker.top, anchored.top);
    }

    private static KeyPress period() {
        return press(8.5f, 4.5f, ".");
    }

    private static KeyPress press(float x, float y, String code) {
        KeyboardLayout.Key key = KeyboardLayout.hit(KeyboardLayout.Mode.LETTERS, x, y);
        return new KeyPress(key, code, x, y);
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
