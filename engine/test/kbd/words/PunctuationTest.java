package kbd.words;

public final class PunctuationTest {
    private static final int CENTER = 1;
    private static final String APP = "example.editor";

    public static void main(String[] args) {
        typesAfterEachMark();
        acceptsSuggestions();
        respectsExplicitSpaceAndBackspace();
        attachesPunctuationAndQuotes();
        stripsBeforeNewline();
        protectsNumbersAndAddresses();
        respectsExistingWhitespaceAndResets();
        preservesLiteralInput();
    }

    private static void typesAfterEachMark() {
        for (String mark : new String[]{".", ",", "?", "!", ":", ";", "…"}) {
            assert Editor.isSpacingPunctuation(mark);
            Field field = new Field("Hello");
            field.type(mark);
            field.expect("Hello" + mark + " ");
            field.type("there");
            field.expect("Hello" + mark + " there");
        }
    }

    private static void acceptsSuggestions() {
        Field field = new Field("tom");
        field.accept(CENTER);
        field.expect("tomorrow");
        field.type(",");
        field.expect("tomorrow, ");
        String next = field.editor.suggestions(field.text)[CENTER];
        assert !next.isEmpty();
        field.accept(CENTER);
        field.expect("tomorrow, " + next);
        field.backspace();
        field.expect("tomorrow, ");

        field = new Field("tom");
        field.accept(CENTER);
        field.type("!");
        field.backspace();
        field.expect("tomorrow!");
        field.type("x");
        field.expect("tomorrow!x");
    }

    private static void respectsExplicitSpaceAndBackspace() {
        Field field = new Field("Hello");
        field.type(".");
        field.type(" ");
        field.expect("Hello. ");
        field.type(" ");
        field.expect("Hello.  ");

        field = new Field("Chapter 1");
        field.type(".");
        field.type(" ");
        field.type("2");
        field.expect("Chapter 1. 2");

        field = new Field("Hello");
        field.type(".");
        field.backspace();
        field.expect("Hello.");
        field.type("there");
        field.expect("Hello.there");
    }

    private static void attachesPunctuationAndQuotes() {
        Field field = new Field("Really");
        field.tap("?!");
        field.expect("Really?! ");

        field = new Field("Wait");
        field.tap("...");
        field.expect("Wait... ");

        field = new Field("(\"Really");
        field.tap("?!\")");
        field.expect("(\"Really?!\") ");
        field.type("Next");
        field.expect("(\"Really?!\") Next");

        field = new Field("['Isn't it");
        field.tap("?']");
        field.expect("['Isn't it?'] ");

        field = new Field("“Enough");
        field.tap("!”");
        field.expect("“Enough!” ");

        field = new Field("He said");
        field.tap(":\"");
        field.expect("He said: \"");

        field = new Field("don");
        field.tap("'t");
        field.expect("don't");
    }

    private static void stripsBeforeNewline() {
        Field field = new Field("Hello");
        field.tap(".\n");
        field.expect("Hello.\n");

        field = new Field("Hello");
        field.tap(". \n");
        field.expect("Hello. \n");
    }

    private static void protectsNumbersAndAddresses() {
        for (String token : new String[]{"3.14", "1,000", "12:30", "٣.١٤", "me@example.test",
                "https://example.test/path?x=1", "www.example.test", "mailto:me@example.test"}) {
            Field field = new Field("Try ");
            field.tap(token);
            field.expect("Try " + token);
        }
    }

    private static void respectsExistingWhitespaceAndResets() {
        Field field = new Field("Hello");
        field.apply(field.editor.type(field.text, ".", null, Float.NaN, Float.NaN, true));
        field.expect("Hello.");

        field = new Field("Hello");
        field.tap(".");
        field.editor.reset();
        field.type(" ");
        field.expect("Hello.  ");

        field = new Field("Hello");
        field.tap(".");
        field.text = "Changed ";
        field.type(" ");
        field.expect("Changed  ");

        field = new Field("one two");
        field.tap(".");
        field.apply(field.editor.deleteWord(field.text));
        field.editor.finishDelete();
        field.apply(field.editor.redo(field.text));
        field.type(" ");
        field.expect("one two.  ");
    }

    private static void preservesLiteralInput() {
        Field field = new Field("Hello", true);
        field.tap("?!\n");
        field.expect("Hello?!\n");

        field = new Field("Hello");
        field.type("!?");
        field.expect("Hello!?");
        assert !Editor.isSpacingPunctuation("'") && !Editor.isSpacingPunctuation("!?");
    }

    private static final class Field {
        final Editor editor;
        String text;

        Field(String text) {
            this(text, false);
        }

        Field(String text, boolean literal) {
            this.text = text;
            editor = new Editor(new Predictor(), APP, literal, false);
        }

        void type(String value) {
            apply(editor.type(text, value));
        }

        void tap(String keys) {
            for (int index = 0; index < keys.length(); index++) {
                type(keys.substring(index, index + 1));
            }
        }

        void accept(int index) {
            apply(editor.accept(text, index));
        }

        void backspace() {
            apply(editor.backspace(text));
        }

        void apply(Edit edit) {
            text = text.substring(0, text.length() - edit.remove) + edit.insert;
        }

        void expect(String expected) {
            if (!expected.equals(text)) {
                throw new AssertionError("Expected [" + expected + "], got [" + text + "]");
            }
        }
    }
}
