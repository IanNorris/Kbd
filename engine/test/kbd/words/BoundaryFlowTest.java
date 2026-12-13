package kbd.words;

import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Locale;
import kbd.chars.CharacterModel;
import kbd.chars.TouchDecoder;
import kbd.spatial.KeyLayout;
import kbd.spatial.SpatialModel;

/** The same typed runs can be exercised with either the built-in or the optional models. */
public final class BoundaryFlowTest {
    private static final int LEFT = 0, CENTRE = 1, RIGHT = 2;
    private static final String APP = "test.editor";
    private static final float EDGE_INSET = .07f;
    private final Predictor predictor = new Predictor();

    public static void main(String[] args) throws Exception {
        BoundaryFlowTest test = new BoundaryFlowTest();
        if (args.length != 0) test.loadPack(args[0]);
        test.tapOnlyRepairs();
        test.protectedText();
        test.generatedGap();
        test.cursorAndHistory();
        test.unreliableTouches();
        test.learnOnlyAfterConfirmation();
        test.personalMap();
        if (args.length != 0) test.reportSample();
    }

    // A reproducible diagnostic for comparing packs. Some pairs have valid joined spellings.
    private void reportSample() {
        String[] pairs = {
            "are we", "should we", "will you", "can we", "did you", "for the", "on the",
            "out of", "one more", "thank you", "how are", "with you", "do you", "have you",
            "not sure", "how about", "see if", "does it", "talk about", "it was", "it is",
            "was going", "is there", "over the", "from the", "be able", "to be", "make it",
            "some of", "lots of", "in front", "have to", "going to", "want to", "try to",
            "need to", "as well", "looks like", "at home", "at work", "this is", "this week",
            "next week", "next time", "any other", "every day", "each other", "please let",
            "would be", "your name"
        };
        for (String separator : new String[]{"N", ".", "", "n"}) {
            int recovered = 0, other = 0;
            for (String phrase : pairs) {
                String centre = field("").taps(phrase.replace(" ", separator)).row()[CENTRE];
                if (phrase.equals(centre)) recovered++;
                else if (centre.contains(" ")) other++;
            }
            System.out.printf("Separator [%s] expected pairs %d/%d, other pairs %d%n",
                    separator, recovered, pairs.length, other);
        }
    }

    private void loadPack(String base) throws Exception {
        try (InputStream letters = new FileInputStream(base + ".kch");
             InputStream words = new FileInputStream(base + ".kwd");
             InputStream phrases = new FileInputStream(base + ".kwm")) {
            predictor.setLanguageTools(new TouchDecoder(CharacterModel.read(letters)),
                    WordLexicon.read(words), WordMarkov.read(phrases));
        }
    }

    private void tapOnlyRepairs() {
        // Capitals in the input scripts below are edge taps. The editor receives lowercase.
        repair("", "meetNat", "meet at");
        repair("", "meet.at", "meet at");
        repair("", "meetat", "meet at");
        repair("call ", "Atom", "Tom");
        repair("please call ", "Asam", "Sam");
        repair("", "thankNyou", "thank you");
        repair("", "seeMyou", "see you");
        repair("", "goodmorning", "good morning");
        Field field = field("");
        field.letters("Meetat");
        equal("Meet at", field.row()[CENTRE]);
        field.accept(CENTRE);
        field.letters("noon");
        equal("Meet at noon", field.text);
    }

    private void repair(String prior, String script, String expected) {
        Field field = field(prior);
        field.taps(script);
        String original = field.text;
        equal(original.substring(prior.length()), field.row()[LEFT]);
        equal(expected, field.row()[CENTRE]);
        Edit edit = field.accept(CENTRE);
        equal(Edit.Event.TAPPED_REPAIR, edit.event);
        equal(true, edit.centreTap);
        equal(prior + expected, field.text);
        equal(Edit.Event.SUGGESTION_UNDO, field.undo().event);
        equal(original, field.text);
        field.exclude(expected);

        field = field(prior);
        field.taps(script);
        field.letters(" ");
        equal(original + " ", field.text);

        field = field(prior);
        field.taps(script);
        equal(true, field.accept(LEFT).keptSpelling);
        equal(original, field.text);
    }

    private void protectedText() {
        field("call ").taps("atom").exclude("Tom");
        field("split the ").taps("Atom").exclude("Tom");
        field("").taps("meetnat").exclude("meet at");
        field("").taps("meant").exclude("meet at");
        field("").letters("meet. at").exclude("meet at");
        field("").letters("meet.at").exclude("meet at");
        field("").letters("meetAt").exclude("meet at");
        field("").letters("get_meetat").exclude("meet at");
        field("https://").taps("meetNat").exclude("meet at");
        field("name@").taps("meetNat").exclude("meet at");
        field("foo(").taps("meetat").exclude("meet at");
        Field address = field("");
        address.editor.setAddressMode(true);
        address.taps("meet.at").exclude("meet at");
        equal("meet.at", address.text);
        Field literal = new Field(new Editor(predictor, APP, true, false), "");
        literal.taps("meetNat").exclude("meet at");
        Field disabled = field("");
        disabled.editor.setAutoCorrect(false);
        disabled.taps("meetNat");
        equal("meet at", disabled.row()[CENTRE]);
        disabled.letters(" ");
        equal("meetnat ", disabled.text);
    }

    private void unreliableTouches() {
        Field field = field("");
        field.type("meetnat", 7f, 3.93f);
        field.exclude("meet at");
        field = field("");
        field.letters("meet");
        field.type("n", Float.NaN, 3.93f);
        field.letters("at");
        field.exclude("meet at");
        field = field("");
        field.letters("meet");
        // A coordinate below the edge belongs to Space, so cannot corroborate an N.
        field.type("n", 7f, 4.1f);
        field.letters("at");
        field.exclude("meet at");

        BoundaryTouches taps = new BoundaryTouches();
        taps.append("a", field.map, 1f, 2.93f);
        equal(true, taps.shiftEdge("a"));
        taps.append("t", new SpatialModel(), 4.5f, 1.5f);
        equal(false, taps.shiftEdge("at"));
        taps.clear();
        for (int i = 0; i <= BoundaryRanking.MAX_SOURCE_LENGTH; i++) {
            taps.append("m", null, Float.NaN, Float.NaN);
        }
        equal("", taps.source());
        taps.append("meetat", null, Float.NaN, Float.NaN);
        equal("", taps.source());
        taps.append(" ", null, Float.NaN, Float.NaN);
        taps.append("meetat", null, Float.NaN, Float.NaN);
        equal("meetat", taps.source());
    }

    private void generatedGap() {
        Field field = field("we can ");
        field.taps("meet.");
        field.letters("At");
        equal("we can meet. At", field.text);
        equal("meet at", field.row()[CENTRE]);
        field.accept(CENTRE);
        equal("we can meet at", field.text);
        field.undo();
        equal("we can meet. At", field.text);

        field = field("");
        field.taps("meet.at");
        String other = field.row()[RIGHT];
        if (!other.isEmpty()) {
            field.accept(RIGHT);
            equal("meet. " + other, field.text);
            field.undo();
            equal("meet. at", field.text);
        }
        field = field("");
        field.taps("meet.");
        field.letters(" at");
        field.exclude("meet at");
    }

    private void cursorAndHistory() {
        Field field = field("meet");
        field.taps("Nat").exclude("meet at");
        field = field("");
        field.taps("meetNat");
        field.editor.reset();
        field.exclude("meet at");
        field = field("call ");
        field.taps("Atom");
        field.editor.suggestions("something else");
        field.exclude("Tom");
        field = field("");
        field.taps("meetNat");
        field.map.learn("N", 7, 3.5f);
        field.exclude("meet at");
        field = field("");
        field.taps("meetNat");
        field.accept(CENTRE);
        field.letters(",");
        equal("meet at, ", field.text);
    }

    private void learnOnlyAfterConfirmation() {
        Predictor personal = new Predictor();
        Field field = new Field(new Editor(personal, APP, false, true), "");
        String initial = personal.encode();
        field.taps("meetNat");
        field.accept(CENTRE);
        field.undo();
        equal(initial, personal.encode());
        field = new Field(new Editor(personal, APP, false, true), "");
        field.taps("meetNat");
        field.accept(CENTRE);
        field.letters("x");
        Predictor reference = new Predictor();
        Field direct = new Field(new Editor(reference, APP, false, true), "");
        direct.letters("meet at x");
        equal(reference.encode(), personal.encode());
    }

    private void personalMap() {
        Field field = field("");
        // Space moves up towards N. The tap now borders Space despite missing the stock edge.
        for (int i = 0; i < 16; i++) field.map.learn("Space", 7f, 4.12f);
        field.letters("meet");
        field.type("n", 7f, 3.68f);
        field.letters("at");
        equal("N", field.map.predict(7f, 3.68f));
        equal("meet at", field.row()[CENTRE]);
    }

    private Field field(String before) {
        return new Field(new Editor(predictor, APP, false, false), before);
    }

    private static final class Field {
        final Editor editor;
        final SpatialModel map = new SpatialModel();
        String text;

        Field(Editor editor, String before) {
            this.editor = editor;
            text = before;
        }

        Field taps(String keys) {
            for (char c : keys.toCharArray()) {
                KeyLayout.Key k = key(c);
                float x = c == '.' ? k.left + EDGE_INSET : k.centerX();
                float y = Character.isUpperCase(c) ? k.top + 1 - EDGE_INSET : k.centerY();
                type(String.valueOf(Character.toLowerCase(c)), x, y);
            }
            return this;
        }

        Field letters(String value) {
            for (char c : value.toCharArray()) {
                KeyLayout.Key k = key(c);
                if (k == null) type(String.valueOf(c), Float.NaN, Float.NaN);
                else type(String.valueOf(c), k.centerX(), k.centerY());
            }
            return this;
        }

        private KeyLayout.Key key(char c) {
            return KeyLayout.key(c == ' ' ? "Space" : String.valueOf(c).toUpperCase(Locale.ROOT));
        }

        void type(String value, float x, float y) { apply(editor.type(text, value, map, x, y)); }
        String[] row() { return editor.suggestions(text); }
        Edit accept(int slot) { return apply(editor.accept(text, slot)); }
        Edit undo() { return apply(editor.backspace(text)); }

        void exclude(String phrase) {
            if (Arrays.asList(row()).contains(phrase)) throw new AssertionError(text + " offered " + phrase);
        }

        private Edit apply(Edit edit) {
            text = text.substring(0, text.length() - edit.remove) + edit.insert;
            return edit;
        }
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected [" + expected + "], got [" + actual + "]");
    }
}
