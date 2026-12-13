package kbd.words;

import java.util.Arrays;

public final class WordsTest {
    private static final int LEFT = 0;
    private static final int CENTER = 1;
    private static final int RIGHT = 2;
    private static final String APP = "fixture.editor";
    private static final String OTHER_APP = "fixture.other";

    public static void main(String[] args) {
        exactAndCasedWords();
        completionAndSpacing();
        spellingRecovery();
        wordDeletionAndRedo();
        adaptivePhrasesAndAppBias();
        privacyAndRecovery();
        System.out.println("WordsTest passed");
    }

    private static void exactAndCasedWords() {
        Editor editor = editor(new Predictor());
        equal("can", editor.suggestions("can")[CENTER]);
        equal("atom", editor.suggestions("split the atom")[CENTER]);
        equal("atom", editor.suggestions("call atom")[CENTER]);
        equal("CPU", editor.suggestions("the cpu")[CENTER]);
        equal("TTY", editor.suggestions("the TTY")[CENTER]);
        equal("tty", editor.suggestions("the tty")[CENTER]);
        equal(3, editor.suggestions("hello ").length);
    }

    private static void completionAndSpacing() {
        Field field = new Field(editor(new Predictor()), "tom");
        equal("tomorrow", field.editor.suggestions(field.text)[CENTER]);
        field.accept(CENTER);
        equal("tomorrow", field.text);
        check(!field.editor.suggestions(field.text)[CENTER].equals("tomorrow"), "next word after acceptance");
        field.backspace();
        equal("tom", field.text);
        field.accept(CENTER);
        field.type(" ");
        field.type("m");
        equal("tomorrow m", field.text);

        field = new Field(editor(new Predictor()), "tom");
        field.accept(CENTER);
        field.type(",");
        equal("tomorrow, ", field.text);

        field = new Field(editor(new Predictor()), "tom");
        field.accept(CENTER);
        field.type("m");
        equal("tomorrow m", field.text);

        field = new Field(editor(new Predictor()), "don");
        field.type("'");
        field.type("t");
        equal("don't", field.text);
    }

    private static void spellingRecovery() {
        Field field = new Field(editor(new Predictor()), "teh");
        field.type(" ");
        equal("the ", field.text);
        field.backspace();
        equal("teh", field.text);
        field.type(" ");
        equal("teh ", field.text);
        field.backspace();
        equal("teh", field.text);
        field.redo();
        equal("teh ", field.text);

        field = new Field(editor(new Predictor()), "go.teh");
        field.type(" ");
        equal("go.teh ", field.text);
        field = new Field(editor(new Predictor()), "webuyanycar");
        field.type(" ");
        equal("webuyanycar ", field.text);
    }

    private static void wordDeletionAndRedo() {
        Field field = new Field(editor(new Predictor()), "one two three!  ");
        field.deleteWord();
        equal("one two ", field.text);
        field.deleteWord();
        equal("one ", field.text);
        field.editor.finishDelete();
        check(field.editor.canRedo(), "hold gesture should be available for redo");
        field.redo();
        equal("one two three!  ", field.text);
        check(!field.editor.canRedo(), "redo is consumed");

        field.deleteWord();
        field.editor.finishDelete();
        field.deleteWord();
        field.editor.finishDelete();
        field.redo();
        equal("one two ", field.text);

        field = new Field(editor(new Predictor()), "one 💯");
        field.backspace();
        equal("one ", field.text);
        field.redo();
        equal("one 💯", field.text);
        field.backspace();
        field.type("x");
        check(!field.editor.canRedo(), "typing invalidates redo");
    }

    private static void adaptivePhrasesAndAppBias() {
        Predictor predictor = new Predictor();
        for (int repeat = 0; repeat < 4; repeat++) {
            train(predictor, APP, "quiet orchard dusk");
            train(predictor, OTHER_APP, "quiet orchid dawn");
        }
        Editor editor = editor(predictor);
        Editor other = new Editor(predictor, OTHER_APP, false, true);
        equal("orchard", editor.suggestions("quiet orc")[CENTER]);
        equal("orchid", other.suggestions("quiet orc")[CENTER]);
        String[] slots = editor.suggestions("quiet ");
        equal("orchard dusk", slots[CENTER]);
        check(!slots[LEFT].contains(" ") && !slots[RIGHT].contains(" "), "side slots hold one word");
        Field field = new Field(editor, "quiet ");
        field.accept(CENTER);
        equal("quiet orchard dusk", field.text);
        field.backspace();
        equal("quiet ", field.text);
        equal("orchard dusk", editor(Predictor.decode(predictor.encode())).suggestions("quiet ")[CENTER]);
    }

    private static void privacyAndRecovery() {
        Predictor predictor = new Predictor();
        String blank = predictor.encode();
        Field incognito = new Field(new Editor(predictor, APP, false, false), "");
        incognito.type("privateword");
        incognito.type(" ");
        incognito.type("x");
        equal(blank, predictor.encode());

        Field literal = new Field(new Editor(predictor, APP, true, true), "teh");
        literal.type(" ");
        literal.type("x");
        equal("teh x", literal.text);
        check(Arrays.equals(new String[] {"", "", ""}, literal.editor.suggestions("teh")), "literal suggestions");
        equal(blank, predictor.encode());

        Field host = new Field(editor(predictor), "hostsupplied");
        host.type(" ");
        host.type("x");
        equal(blank, predictor.encode());

        Field undone = new Field(editor(predictor), "");
        undone.type("teh");
        undone.type(" ");
        undone.backspace();
        undone.type("x");
        equal(blank, predictor.encode());

        Field external = new Field(editor(predictor), "tom");
        external.accept(CENTER);
        external.text = "different";
        external.type("x");
        equal("differentx", external.text);
        equal(blank, Predictor.decode("bad data").encode());
        equal(blank, Predictor.decode(blank + "corrupt\tline\tdata\t10\n").encode());
    }

    private static void train(Predictor predictor, String app, String phrase) {
        Field field = new Field(new Editor(predictor, app, false, true), "");
        for (String word : phrase.split(" ")) {
            field.type(word);
            field.type(" ");
        }
        field.type(".");
    }

    private static Editor editor(Predictor predictor) {
        return new Editor(predictor, APP, false, true);
    }

    private static void equal(Object expected, Object actual) {
        check(expected.equals(actual), "expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static final class Field {
        final Editor editor;
        String text;

        Field(Editor editor, String text) {
            this.editor = editor;
            this.text = text;
        }

        void type(String value) {
            apply(editor.type(text, value));
        }

        void accept(int index) {
            apply(editor.accept(text, index));
        }

        void backspace() {
            apply(editor.backspace(text));
        }

        void deleteWord() {
            apply(editor.deleteWord(text));
        }

        void redo() {
            apply(editor.redo(text));
        }

        private void apply(Edit edit) {
            text = text.substring(0, text.length() - edit.remove) + edit.insert;
        }
    }
}
