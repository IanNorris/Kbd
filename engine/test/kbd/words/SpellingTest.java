package kbd.words;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import kbd.chars.CharacterModel;
import kbd.chars.TouchDecoder;
import kbd.spatial.SpatialModel;

public final class SpellingTest {
    private static final int LITERAL = 0;
    private static final int CENTRE = 1;
    private static final String APP = "test.keyboard";

    public static void main(String[] args) {
        swapsInEitherDirection();
        acceptanceAndUndo();
        protectsOriginalWords();
        conservativeSpace();
        literalAndPersonal();
        physicalTaps();
    }

    private static void swapsInEitherDirection() {
        Predictor predictor = new Predictor();
        for (String[] pair : new String[][] {
                {"acconut", "account"}, {"Acconut", "Account"}, {"ekyboard", "keyboard"},
                {"keyboadr", "keyboard"}, {"keybaord", "keyboard"}, {"sysclal", "syscall"}}) {
            Field field = new Field(predictor);
            field.type(pair[0]);
            field.offer(pair[0], pair[1]);
            field.type(" ");
            equal(pair[1] + " ", field.text);
            field.undo();
            equal(pair[0], field.text);
            field.type(" ");
            equal(pair[0] + " ", field.text);
        }
    }

    private static void acceptanceAndUndo() {
        Field field = new Field(new Predictor());
        field.type("My Acconut");
        field.accept(CENTRE);
        equal("My Account", field.text);
        field.undo();
        equal("My Acconut", field.text);
        equal("Acconut", field.editor.suggestions(field.text)[CENTRE]);
        field.type(" ");
        equal("My Acconut ", field.text);

        field = new Field(new Predictor());
        field.type("acconut");
        field.accept(LITERAL);
        field.type("x");
        equal("acconut x", field.text);

        field = new Field(new Predictor());
        field.type("acconut");
        field.accept(CENTRE);
        field.type("d");
        equal("account d", field.text);
    }

    private static void protectsOriginalWords() {
        Predictor predictor = new Predictor();
        Map<String, Integer> words = new HashMap<>();
        words.put("trial", 7);
        words.put("trail", 5000);
        predictor.setLanguageTools(null, WordLexicon.fromCounts(words));
        for (String word : new String[]{"trial", "trail", "form", "from", "account", "ACCONUT",
                "accOnut", "90acconut", "www.acconut", "my@acconut", "https://acconut"}) {
            Field field = new Field(predictor);
            field.type(word);
            field.type(" ");
            equal(word + " ", field.text);
        }
        Field existingDomain = new Field(predictor);
        existingDomain.text = "k.acconut";
        existingDomain.type(" ");
        equal("k.acconut ", existingDomain.text);

        Field typedDomain = new Field(predictor);
        typedDomain.type("k.");
        equal("k. ", typedDomain.text);
        typedDomain.undo();
        typedDomain.type("acconut ");
        equal("k.acconut ", typedDomain.text);
        equal("trial", new Field(predictor).editor.suggestions("trial")[CENTRE]);
    }

    private static void conservativeSpace() {
        Predictor predictor = new Predictor();
        Map<String, Integer> words = new HashMap<>();
        words.put("stoat", 7);
        words.put("planet", 100);
        predictor.setLanguageTools(null, WordLexicon.fromCounts(words));
        Field missing = new Field(predictor);
        missing.type("plan te");
        missing.type(" ");
        equal("plan te ", missing.text);
        Field unique = new Field(predictor);
        unique.type("palnet");
        unique.offer("palnet", "planet");
        unique.type(" ");
        equal("planet ", unique.text);
        for (String[] pair : new String[][] {{"stoau", "stoau"}, {"sotat", "stoat"}, {"tehn", "then"}}) {
            Field field = new Field(predictor);
            field.type(pair[0]);
            equal(pair[1], field.editor.suggestions(field.text)[CENTRE]);
            field.type(" ");
            equal(pair[0] + " ", field.text);
        }
        Map<String, Integer> options = new HashMap<>();
        options.put("abced", 800);
        options.put("bacde", 200);
        Spelling choice = Spelling.transposition("abcde", word -> options.getOrDefault(word, 0));
        equal("abced", choice.word);
        assert !choice.automatic;

        Field name = new Field(predictor);
        name.type("Ask Palnet");
        name.offer("Palnet", "Planet");
        name.type(" ");
        equal("Ask Palnet ", name.text);

        Field disabled = new Field(predictor);
        disabled.editor.setAutoCorrect(false);
        disabled.type("acconut");
        disabled.offer("acconut", "account");
        disabled.type(" ");
        equal("acconut ", disabled.text);
    }

    private static void literalAndPersonal() {
        Predictor predictor = new Predictor();
        Editor literal = new Editor(predictor, APP, true, true);
        equal("", literal.suggestions("acconut")[CENTRE]);
        assert literal.type("acconut", " ").remove == 0;
        predictor.learn(APP, Collections.emptyList(), "Acconut");
        Field field = new Field(predictor);
        field.type("acconut");
        equal("acconut", field.editor.suggestions(field.text)[CENTRE]);
        field.type(" ");
        equal("acconut ", field.text);
        String snapshot = predictor.encode();
        Editor anonymous = new Editor(predictor, APP, false, false);
        equal("account", anonymous.suggestions("acconut")[CENTRE]);
        equal("account ", anonymous.type("acconut", " ").insert);
        equal("acconut", anonymous.backspace("account ").insert);
        equal(" ", anonymous.type("acconut", " ").insert);
        equal(snapshot, predictor.encode());
    }

    private static void physicalTaps() {
        Predictor predictor = new Predictor();
        CharacterModel.Trainer trainer = new CharacterModel.Trainer();
        for (int i = 0; i < 500; i++) trainer.addWord("cater");
        TouchDecoder decoder = new TouchDecoder(trainer.build());
        predictor.setLanguageTools(decoder, WordLexicon.fromCounts(Collections.singletonMap("cater", 100)));
        Field field = new Field(predictor);
        field.physicalVater();
        field.offer("Vater", "Cater");
        field.type(" ");
        equal("Cater ", field.text);
        field.undo();
        equal("Vater", field.text);
        predictor.setLanguageTools(decoder, WordLexicon.empty());
        field = new Field(predictor);
        field.physicalVater();
        field.offer("Vater", "Cater");
        field.type(" ");
        equal("Vater ", field.text);
        predictor.setLanguageTools(decoder, WordLexicon.fromCounts(Collections.singletonMap("vater", 3)));
        field = new Field(predictor);
        field.physicalVater();
        equal("Vater", field.editor.suggestions(field.text)[CENTRE]);
        predictor.setLanguageTools(null, null);
        equal("account", field.editor.suggestions("acconut")[CENTRE]);
    }

    private static void equal(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }

    private static final class Field {
        String text = "";
        final Editor editor;

        Field(Predictor predictor) {
            editor = new Editor(predictor, APP, false, true);
        }

        void type(String chars) {
            for (char c : chars.toCharArray()) apply(editor.type(text, String.valueOf(c)));
        }

        void physicalVater() {
            SpatialModel grid = new SpatialModel();
            float[] xs = {4.51f, 1, 4.5f, 2.5f, 3.5f};
            float[] ys = {3.5f, 2.5f, 1.5f, 1.5f, 1.5f};
            for (int i = 0; i < xs.length; i++) {
                apply(editor.type(text, "Vater".substring(i, i + 1), grid, xs[i], ys[i]));
            }
        }

        void offer(String literal, String correction) {
            String[] offers = editor.suggestions(text);
            equal(literal, offers[LITERAL]);
            equal(correction, offers[CENTRE]);
        }

        void accept(int slot) { apply(editor.accept(text, slot)); }
        void undo() { apply(editor.backspace(text)); }

        void apply(Edit edit) { text = text.substring(0, text.length() - edit.remove) + edit.insert; }
    }
}
