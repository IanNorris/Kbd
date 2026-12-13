package kbd.keys;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import kbd.spatial.SpatialModel;

public final class KeysTest {
    private static final float KEY_DP = 42;
    private static final float ROW_DP = 54;

    public static void main(String[] args) {
        layout();
        commaLayout();
        modeCycle();
        symbolPages();
        punctuation();
        punctuationOrigins();
        cursor();
        picker();
        commaPicker();
        numberSymbols();
        letterSymbols();
        digitPickerRelease();
        shiftChords();
        chromaticNotes();
    }

    private static void chromaticNotes() {
        List<KeyboardLayout.Key> letters = KeyboardLayout.keys(KeyboardLayout.Mode.LETTERS, false);
        expectNotes(letters, "1234567890", 72);
        expectNotes(letters, "QWERTYUIOP", 60);
        expectNotes(letters, "ASDFGHJKL", 48);
        expectNotes(letters, "ZXCVBNM", 36);
        expect(43, KeyboardLayout.named(letters, KeyboardLayout.SPACE).note);
        expect(57, KeyboardLayout.named(letters, KeyboardLayout.BACKSPACE).note);
        expect(58, KeyboardLayout.named(letters, KeyboardLayout.ENTER).note);
        List<KeyboardLayout.Key> comma = KeyboardLayout.keys(KeyboardLayout.Mode.LETTERS, true);
        expect(45, KeyboardLayout.named(comma, KeyboardLayout.COMMA).note);
        expect(43, KeyboardLayout.named(comma, KeyboardLayout.SPACE).note);
        List<KeyboardLayout.Key> symbols = KeyboardLayout.keys(KeyboardLayout.Mode.SYMBOLS, false);
        expectNotes(symbols, "1234567890", 72);
        expectNotes(symbols, "@#$%&-+()/", 60);
        expectNotes(symbols, "`^[]{}\\", 36);
        expect(46, KeyboardLayout.named(symbols, KeyboardLayout.SETTINGS).note);
        for (KeyboardLayout.Key key : symbols) {
            expect(true, key.note >= KeyNotes.LOWEST && key.note <= KeyNotes.HIGHEST);
        }
        List<KeyboardLayout.Key> moreSymbols = KeyboardLayout.keys(KeyboardLayout.Mode.MORE_SYMBOLS, false);
        expectNotes(moreSymbols, "<>|~€¥¢÷×±", 60);
        expect(46, KeyboardLayout.named(moreSymbols, KeyboardLayout.SYMBOL_PAGE).note);
    }

    private static void expectNotes(List<KeyboardLayout.Key> keys, String order, int firstNote) {
        for (int index = 0; index < order.length(); index++) {
            KeyboardLayout.Key key = KeyboardLayout.named(keys, order.substring(index, index + 1));
            expect(firstNote + index, key.note);
        }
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
        expect("@", hit(KeyboardLayout.Mode.SYMBOLS, 0.5f, 1.5f));
        expect("?123", hit(KeyboardLayout.Mode.SYMBOLS, 0.5f, 4.5f));
        expect("Settings", hit(KeyboardLayout.Mode.SYMBOLS, 1f, 4.5f));
        expect("Settings", hit(KeyboardLayout.Mode.SYMBOLS, 1.99f, 4.5f));
        expect("Space", hit(KeyboardLayout.Mode.SYMBOLS, 2f, 4.5f));
        expect(",", hit(KeyboardLayout.Mode.SYMBOLS, 8f, 4.5f));
        expect(null, hit(KeyboardLayout.Mode.EMOJI, 0.5f, 0.5f));
    }

    private static void commaLayout() {
        List<KeyboardLayout.Key> keys = KeyboardLayout.keys(KeyboardLayout.Mode.LETTERS, true);
        expect("?123", KeyboardLayout.hit(keys, 0.99f, 4.5f).code);
        expect(",", KeyboardLayout.hit(keys, 1f, 4.5f).code);
        expect(",", KeyboardLayout.hit(keys, 1.74f, 4.5f).code);
        expect("Space", KeyboardLayout.hit(keys, 1.75f, 4.5f).code);
        expect("Space", KeyboardLayout.hit(keys, 7.99f, 4.5f).code);
        expect(".", KeyboardLayout.hit(keys, 8f, 4.5f).code);
        expect("Enter", KeyboardLayout.hit(keys, 9f, 4.5f).code);
        for (KeyboardLayout.Mode mode : new KeyboardLayout.Mode[]{
                KeyboardLayout.Mode.SYMBOLS, KeyboardLayout.Mode.MORE_SYMBOLS, KeyboardLayout.Mode.EMOJI}) {
            expect(KeyboardLayout.keys(mode, false), KeyboardLayout.keys(mode, true));
        }

        SpatialModel model = new SpatialModel();
        for (int sample = 0; sample < 32; sample++) model.learn("Z", 1.85f, 4.08f);
        expect("Space", SpatialModel.baseline(1.6f, 4.1f));
        expect("Z", model.predict(1.6f, 4.1f));
        expect(",", resolved(keys, null, 1.6f, 4.1f));
        expect(",", resolved(keys, model, 1.6f, 4.1f));
        expect("Space", resolved(keys, null, 1.75f, 4.1f));
        expect("Z", resolved(keys, model, 1.75f, 4.1f));
    }

    private static void modeCycle() {
        expect(KeyboardLayout.Mode.SYMBOLS, KeyboardLayout.Mode.LETTERS.next());
        expect(KeyboardLayout.Mode.EMOJI, KeyboardLayout.Mode.SYMBOLS.next());
        expect(KeyboardLayout.Mode.EMOJI, KeyboardLayout.Mode.MORE_SYMBOLS.next());
        expect(KeyboardLayout.Mode.LETTERS, KeyboardLayout.Mode.EMOJI.next());
        expect(KeyboardLayout.Mode.MORE_SYMBOLS, KeyboardLayout.Mode.SYMBOLS.otherSymbolPage());
        expect(KeyboardLayout.Mode.SYMBOLS, KeyboardLayout.Mode.MORE_SYMBOLS.otherSymbolPage());
    }

    private static void symbolPages() {
        Set<String> printed = new HashSet<>();
        for (KeyboardLayout.Mode mode : new KeyboardLayout.Mode[]{
                KeyboardLayout.Mode.SYMBOLS, KeyboardLayout.Mode.MORE_SYMBOLS}) {
            expect(KeyboardLayout.MODE, hit(mode, 0.5f, 4.5f));
            expect(KeyboardLayout.SETTINGS, hit(mode, 1.5f, 4.5f));
            expect(KeyboardLayout.SPACE, hit(mode, 4.5f, 4.5f));
            expect(KeyboardLayout.SYMBOL_PAGE, hit(mode, 7.5f, 4.5f));
            expect(KeyboardLayout.ENTER, hit(mode, 9.5f, 4.5f));
            expect(KeyboardLayout.BACKSPACE, hit(mode, 9.5f, 3.5f));
            for (KeyboardLayout.Key key : KeyboardLayout.keys(mode, false)) {
                printed.add(key.code);
            }
        }
        String punctuation = "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~";
        for (char symbol : punctuation.toCharArray()) {
            expect(true, printed.contains(String.valueOf(symbol)));
        }
        expect("<", hit(KeyboardLayout.Mode.MORE_SYMBOLS, 0.5f, 1.5f));
        expect(">", hit(KeyboardLayout.Mode.MORE_SYMBOLS, 1.5f, 1.5f));
    }

    private static void punctuation() {
        KeyPress press = period();
        expect(false, periodSample(press, 8.56f, 4.59f));
        expect(null, press.periodFlick());
        expect(false, press.periodDrag());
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
        expect(false, press.periodDrag());
        expect(true, periodSample(press, 9.1f, 4.6f));
        expect("?", press.periodFlick());
        expect(false, periodSample(press, 8.5f, 4.2f));
        expect("?", press.periodFlick());

        press = period();
        expect(true, periodSample(press, 8.08f, 4.55f));
        expect("!", press.periodFlick());

        press = period();
        expect(false, periodSample(press, 8.8f, 4.74f));
        expect(false, periodSample(press, 8.92f, 4.83f));
        expect(null, press.periodFlick());
        expect(true, press.periodDrag());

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
            KeyboardLayout.alternatives(".", false), false);
        for (int index = 0; index < picker.choices.length; index++) {
            expect(picker.choices[index], picker.choice(picker.centerOf(index), picker.top + 0.1f));
        }
        expect(null, picker.choice(picker.centerOf(0), press.y));
        expect(true, picker.staysOpen(press));
        expect(false, picker.hasDefaultChoice());
        expect(-1, picker.highlightedChoice());
        expect(true, picker.left + picker.width() < KeyboardLayout.WIDTH);
        expect(".", picker.choices[1]);
        expect("?", picker.choices[3]);

        KeyPress personalized = press(8.27f, 3.92f, ".");
        KeyboardPicker anchored = new KeyboardPicker(personalized, press.physical,
            KeyboardLayout.alternatives(".", false), false);
        expect(picker.top, anchored.top);

        String[] training = KeyboardLayout.alternatives(".", true);
        expect(2, training.length);
        expect(".", training[0]);
        expect("?", training[1]);
        expect(null, KeyboardLayout.alternatives("A", true));
    }

    private static void commaPicker() {
        List<KeyboardLayout.Key> keys = KeyboardLayout.keys(KeyboardLayout.Mode.LETTERS, true);
        KeyPress press = new KeyPress(KeyboardLayout.hit(keys, 1.4f, 4.5f), ",", 1.4f, 4.5f);
        expect(false, press.periodOrigin());
        KeyboardPicker picker = new KeyboardPicker(press, press.physical,
            KeyboardLayout.alternatives(",", false), false);
        expect(Arrays.asList(",", ";", ":", "…"), Arrays.asList(picker.choices));
        expect(true, picker.staysOpen(press));
        press.move(picker.centerOf(1), picker.top + 0.25f);
        expect(";", picker.releaseChoice(press, press.lastX, press.lastY));
    }

    private static void numberSymbols() {
        String[] symbols = {")", "!", "\"", "£", "$", "%", "^", "&", "*", "("};
        for (int digit = 0; digit < symbols.length; digit++) {
            String code = Integer.toString(digit);
            expect(symbols[digit], KeyboardLayout.holdHint(code));
            expect(null, KeyboardLayout.alternatives(code, true));
            KeyboardLayout.Key key = KeyboardLayout.named(
                KeyboardLayout.keys(KeyboardLayout.Mode.LETTERS, false), code);
            KeyPress owner = press((key.left + key.right) / 2, 0.5f, code);
            KeyboardPicker picker = new KeyboardPicker(owner, key,
                KeyboardLayout.alternatives(code, false), false);
            expect(true, picker.top >= key.row + 1);
            expect(true, picker.left >= 0 && picker.left + picker.width() < KeyboardLayout.WIDTH);
            expect(null, picker.choice(owner.x, owner.y));
            expect(symbols[digit], picker.choice(picker.centerOf(0), picker.top + 0.2f));
            expect(symbols[digit], picker.releaseChoice(owner, owner.x, owner.y));
            expect(true, picker.hasDefaultChoice());
            expect(false, picker.staysOpen(owner));
            expect(0, picker.highlightedChoice());
        }
        expect(null, KeyboardLayout.holdHint(KeyboardLayout.SPACE));
        expect("£", hit(KeyboardLayout.Mode.SYMBOLS, 0.75f, 3.5f));
        expect(true, Arrays.asList(KeyboardLayout.alternatives("$", false)).contains("£"));
        expect(true, Arrays.asList(KeyboardLayout.alternatives("`", false)).contains("~"));
        expect(true, Arrays.asList(KeyboardLayout.alternatives("1", false))
            .containsAll(Arrays.asList("¹", "½", "¼")));
        expect(true, Arrays.asList(KeyboardLayout.alternatives("2", false))
            .containsAll(Arrays.asList("²", "⅔", "½")));
        expect(true, Arrays.asList(KeyboardLayout.alternatives("3", false))
            .containsAll(Arrays.asList("³", "¾", "⅓")));
        expect(true, Arrays.asList(KeyboardLayout.alternatives("0", false))
            .containsAll(Arrays.asList("°", "₀", "⁰")));
    }

    private static void letterSymbols() {
        List<KeyboardLayout.Key> keys = KeyboardLayout.keys(KeyboardLayout.Mode.LETTERS, false);
        for (char letter = 'A'; letter <= 'Z'; letter++) {
            String code = String.valueOf(letter);
            String hint = KeyboardLayout.holdHint(code);
            expect(true, hint != null && hint.length() == 1);
            expect(null, KeyboardLayout.alternatives(code, true));
            KeyboardLayout.Key key = KeyboardLayout.named(keys, code);
            KeyPress owner = press((key.left + key.right) / 2, key.row + 0.5f, code);
            KeyboardPicker picker = new KeyboardPicker(owner, key,
                KeyboardLayout.alternatives(code, false), true);
            expect(true, picker.left >= 0 && picker.left + picker.width() < KeyboardLayout.WIDTH);
            expect(0, picker.highlightedChoice());
            expect(false, picker.staysOpen(owner));
            expect(hint, picker.releaseChoice(owner, owner.x, owner.y));
        }
        expect("@", KeyboardLayout.holdHint("A"));
        expect("-", KeyboardLayout.holdHint("D"));
        expect("_", KeyboardLayout.holdHint("U"));
        expect("\"", KeyboardLayout.holdHint("Q"));
        expect("'", KeyboardLayout.holdHint("W"));
        expect("<", KeyboardLayout.holdHint("N"));
        expect(">", KeyboardLayout.holdHint("M"));

        KeyPress owner = press(1f, 2.5f, "A");
        KeyboardPicker accents = new KeyboardPicker(owner, owner.physical,
            KeyboardLayout.alternatives("A", false), true);
        owner.move(accents.centerOf(1), accents.top + 0.2f);
        expect("À", accents.releaseChoice(owner, owner.lastX, owner.lastY));
        owner.move(owner.x, owner.y);
        expect(null, accents.releaseChoice(owner, owner.lastX, owner.lastY));
    }

    private static void digitPickerRelease() {
        KeyPress digit = press(0.5f, 0.5f, "1");
        KeyboardPicker picker = new KeyboardPicker(digit, digit.physical,
            KeyboardLayout.alternatives("1", false), false);
        digit.move(picker.centerOf(2), picker.top + 0.2f);
        expect(2, picker.highlightedChoice());
        expect("½", picker.releaseChoice(digit, digit.lastX, digit.lastY));

        digit.move(digit.x, digit.y);
        expect(-1, picker.highlightedChoice());
        expect(null, picker.releaseChoice(digit, digit.lastX, digit.lastY));

        KeyPress edge = press(9.5f, 0.95f, "0");
        KeyboardPicker edgePicker = new KeyboardPicker(edge, edge.physical,
            KeyboardLayout.alternatives("0", false), false);
        edge.move(9.5f, 1.08f);
        expect(false, edge.moved);
        expect("⁰", edgePicker.choice(edge.lastX, edge.lastY));
        expect(0, edgePicker.highlightedChoice());
        expect(")", edgePicker.releaseChoice(edge, edge.lastX, edge.lastY));
    }

    private static void shiftChords() {
        earlierShiftCompletesOnce();
        laterShiftStaysAvailable();
        unavailableShiftStaysUnsent();
    }

    private static void earlierShiftCompletesOnce() {
        ShiftChord chord = new ShiftChord();
        KeyPress shift = press(0.55f, 2.85f, "Shift");
        KeyPress first = press(4.45f, 1.5f, "T");
        KeyPress second = press(8.45f, 1.5f, "O");
        expect("A", shift.physical.code);
        chord.down(shift);
        chord.down(first);
        chord.down(second);
        expect(shift, chord.takeFor(first));
        expect(true, shift.used);
        expect(null, chord.takeFor(second));
        expect(null, chord.takeFor(first));
    }

    private static void laterShiftStaysAvailable() {
        ShiftChord chord = new ShiftChord();
        KeyPress shift = press(0.75f, 3.6f, "Shift");
        KeyPress letter = press(4.45f, 1.5f, "T");
        KeyPress digit = press(4.45f, 0.5f, "5");
        chord.down(letter);
        chord.down(shift);
        chord.down(digit);
        expect(null, chord.takeFor(letter));
        expect(null, chord.takeFor(digit));
        expect(false, shift.used);
    }

    private static void unavailableShiftStaysUnsent() {
        ShiftChord chord = new ShiftChord();
        KeyPress shift = press(0.75f, 3.6f, "Shift");
        KeyPress letter = press(4.45f, 1.5f, "T");
        chord.down(shift);
        chord.down(letter);
        chord.end(shift);
        expect(null, chord.takeFor(letter));
        expect(false, shift.used);

        chord.down(shift);
        chord.down(letter);
        chord.clear();
        expect(null, chord.takeFor(letter));
        expect(false, shift.used);

        chord.down(shift);
        chord.down(letter);
        shift.used = true;
        expect(null, chord.takeFor(letter));
    }

    private static KeyPress period() {
        return press(8.5f, 4.5f, ".");
    }

    private static KeyPress press(float x, float y, String code) {
        KeyboardLayout.Key key = KeyboardLayout.hit(
            KeyboardLayout.keys(KeyboardLayout.Mode.LETTERS, false), x, y);
        return new KeyPress(key, code, x, y);
    }

    private static String hit(float x, float y) {
        return hit(KeyboardLayout.Mode.LETTERS, x, y);
    }

    private static String hit(KeyboardLayout.Mode mode, float x, float y) {
        KeyboardLayout.Key key = KeyboardLayout.hit(KeyboardLayout.keys(mode, false), x, y);
        return key == null ? null : key.code;
    }

    private static String resolved(List<KeyboardLayout.Key> keys, SpatialModel model, float x, float y) {
        return KeyboardLayout.resolveLetterKey(KeyboardLayout.hit(keys, x, y).code, model, x, y);
    }

    private static void expect(Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError("Expected " + expected + " but got " + actual);
        }
    }
}
