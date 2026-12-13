package kbd.diagnostics;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kbd.words.Edit;
import kbd.words.Editor;
import kbd.words.Predictor;
import kbd.words.WordLexicon;

public final class RetypeExamplesTest {
    public static void main(String[] args) {
        manualRepair();
        confirmationBoundaries();
        languageEditUndo();
        incidentalEdits();
        safeWords();
        newestUniqueWords();
    }

    private static void manualRepair() {
        Test test = new Test("The kettle lookd");
        test.backspace();
        test.type("ed");
        test.expect();
        test.type(" ");
        test.expect("looked");
        test.type("drfat.");
        test.deleteWord();
        test.type("draft\n");
        test.expect("draft", "looked");
        test.type("infprxatszn");
        test.deleteWord();
        test.type("information ");
        test.expect("information", "draft", "looked");

        test = new Test("The kettle lookd");
        test.backspaceWithOffers("lookd", "looked", "looks");
        test.type("ed ");
        test.expect();
    }

    private static void confirmationBoundaries() {
        Test test = new Test("drfat");
        test.deleteWord();
        test.type("draft.");
        test.expect("draft");
        test.finish();
        test.expect("draft");

        for (String ending : Arrays.asList(",next", "?!next", "!\nnext")) {
            test = new Test("drfat");
            test.deleteWord();
            test.type("draft" + ending);
            test.finish();
            test.expect("draft");
        }

        test = new Test("locol");
        test.backspace();
        test.backspace();
        test.type("al");
        test.expect();
        test.finish();
        test.expect("local");

        test = new Test("programmirg");
        test.backspace();
        test.backspace();
        test.type("n");
        test.accept("programming");
        test.expect("programming");
        test.backspace();
        test.finish();
        test.expect();

        test = new Test("good thre");
        test.deleteWord();
        test.accept("the");
        test.expect("the");
    }

    private static void languageEditUndo() {
        Test test = new Test("programm");
        test.accept("programming");
        test.expect();
        test.backspace();
        test.type("able ");
        test.expect("programmable");

        test = new Test("Im");
        test.editor.setAutoCorrect(true);
        test.type(" ");
        if (!"I'm ".equals(test.before)) throw new AssertionError(test.before);
        test.backspace();
        test.type("agine!");
        test.finish();
        test.expect("Imagine");

        test = new Test("programm");
        test.accept("programming");
        test.backspace();
        test.type(" ");
        test.expect();
    }

    private static void incidentalEdits() {
        Test test = new Test("programm");
        test.accept("programming");
        test.type("a ");
        test.expect();

        test = new Test("programm");
        test.accept("programming");
        test.backspace();
        test.type("ing ");
        test.expect();

        test = new Test("theme");
        test.backspace();
        test.type("e ");
        test.expect();

        test = new Test("theme");
        test.backspace();
        test.type(" ");
        test.expect();

        test = new Test("theme");
        test.backspace();
        test.apply(test.editor.redo(test.before), null);
        test.type(" ");
        test.expect();

        test = new Test("theme");
        test.deleteWord();
        test.type("button ");
        test.expect();

        test = new Test("button drfat");
        test.deleteWord();
        test.deleteWord();
        test.type("draft ");
        test.expect();

        test = new Test("drfat");
        test.deleteWord();
        test.type("draft");
        test.examples.resetContext();
        test.finish();
        test.expect();
    }

    private static void safeWords() {
        for (String word : Arrays.asList("keyboard", "Keyboard", "isn't", "Isn’t")) {
            if (!RetypeExamples.valid(word)) throw new AssertionError(word);
        }
        for (String word : Arrays.asList("", "a", "LAB", "password", "passphrase", "key123", "key_board",
                "simple.example", "name@example.test", "two words", "‘quoted’", "draft\n",
                "abcdefghijklmnopqrstuvwxyz")) {
            if (RetypeExamples.valid(word)) throw new AssertionError(word);
        }
        for (String context : Arrays.asList("https://example.test/", "sample@", "api key: ", "Password is ",
                "auth_token= ")) {
            Test test = new Test(context + "drfat");
            test.backspace();
            test.backspace();
            test.backspace();
            test.type("aft ");
            test.expect();
        }
        Test test = new Test("drfat");
        test.deleteWord();
        test.type("draft.example ");
        test.expect();

        test = new Test("drfat");
        test.deleteWord();
        test.type("draft@example.test ");
        test.expect();

        test = new Test("drfat");
        test.deleteWord();
        test.type("draft42 ");
        test.expect();
    }

    private static void newestUniqueWords() {
        Test test = new Test("");
        for (String word : Arrays.asList("first", "second", "carrot", "cherry", "apple", "banana", "berry",
                "melon", "orange", "Cherry")) {
            test.type(word + "x");
            test.deleteWord();
            test.type(word + " ");
        }
        test.expect("Cherry", "orange", "melon", "berry", "banana", "apple", "carrot", "second");
    }

    private static final class Test {
        final RetypeExamples examples = new RetypeExamples();
        final Editor editor;
        String before;

        Test(String before) {
            this.before = before;
            Predictor predictor = new Predictor();
            Map<String, Integer> counts = new HashMap<>();
            counts.put("programming", 300);
            counts.put("programmable", 100);
            predictor.setLanguageTools(null, WordLexicon.fromCounts(counts));
            editor = new Editor(predictor, "example.test", false, false);
            editor.setAutoCorrect(false);
        }

        void type(String text) {
            for (int index = 0; index < text.length(); index++) {
                apply(editor.type(before, text.substring(index, index + 1)), null);
            }
        }

        void backspace() {
            backspaceWithOffers();
        }

        void backspaceWithOffers(String... offers) {
            apply(editor.backspace(before), offers);
        }

        void deleteWord() {
            apply(editor.deleteWord(before), null);
            editor.finishDelete();
        }

        void accept(String word) {
            String[] choices = editor.suggestions(before);
            int slot = Arrays.asList(choices).indexOf(word);
            if (slot < 0) throw new AssertionError(word + " absent from " + Arrays.toString(choices));
            apply(editor.accept(before, slot), choices);
        }

        void apply(Edit edit, String[] offers) {
            examples.observe(before, edit, offers);
            before = before.substring(0, before.length() - edit.remove) + edit.insert;
        }

        void finish() {
            examples.finish();
        }

        void expect(String... expected) {
            List<String> actual = examples.words();
            if (!Arrays.asList(expected).equals(actual)) {
                throw new AssertionError("Expected " + Arrays.toString(expected) + ", got " + actual);
            }
        }
    }
}
