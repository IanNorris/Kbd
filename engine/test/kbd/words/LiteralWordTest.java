package kbd.words;

import java.util.Arrays;

public final class LiteralWordTest {
    private static final String APP = "test.editor";
    private static final int LEFT = 0;
    private static final int CENTRE = 1;
    private static final String ORIGINAL = "teh";
    private static final String CORRECTION = "the";

    public static void main(String[] args) {
        currentWord();
        nextWord();
        exitRoutes();
        protectedTextIsNotLearned();
        savedPrefixAfterShift();
        corrections();
        excludedRejections();
    }

    private static void currentWord() {
        Predictor predictor = new Predictor();
        Editor editor = editor(predictor);
        String text = type(editor, "", ORIGINAL);
        equal(CORRECTION, editor.suggestions(text)[CENTRE]);
        editor.setLiteralWord(true);
        checkLiteral(editor, text);
        equal(Edit.NONE, editor.accept(text, CENTRE));
        text = type(editor, text, ".A-9@");
        checkLiteral(editor, text);
        text = commit(editor, text, editor.backspace(text));
        equal("teh.A-9", text);
        checkLiteral(editor, text);
        text = type(editor, text, " ");
        equal("teh.A-9 ", text);
        equal(false, editor.literalWord());
        text = type(editor, text, ORIGINAL + " ");
        equal("teh.A-9 the ", text);
        equal(0, predictor.rejectionCount());
    }

    private static void nextWord() {
        Editor editor = editor(new Predictor());
        String text = type(editor, "", CORRECTION);
        text = commit(editor, text, editor.accept(text, CENTRE));
        equal(CORRECTION, text);
        editor.setLiteralWord(true);
        equal(false, editor.willUndoCompletion());
        text = type(editor, text, ".env");
        equal("the .env", text);
        text = type(editor, text, "\n");
        equal("the .env\n", text);
        equal(false, editor.literalWord());

        editor.reset();
        text = type(editor, "", CORRECTION + ".");
        equal("the. ", text);
        editor.setLiteralWord(true);
        equal(text, type(editor, text, " "));
        equal(false, editor.literalWord());
    }

    private static void exitRoutes() {
        Predictor predictor = new Predictor();
        Editor editor = editor(predictor);
        editor.setLiteralWord(true);
        String text = type(editor, "", ORIGINAL);
        editor.setLiteralWord(false);
        equal(CORRECTION, editor.suggestions(text)[CENTRE]);
        equal("the ", type(editor, text, " "));

        editor.setLiteralWord(true);
        editor.reset();
        equal(false, editor.literalWord());
        editor.setLiteralWord(true);
        type(editor, "", ORIGINAL);
        equal("and", editor.suggestions("Now adn")[CENTRE]);
        equal(false, editor.literalWord());

        editor.reset();
        editor.setLiteralWord(true);
        text = type(editor, "", ORIGINAL + "\u00a0");
        equal("teh\u00a0", text);
        equal(false, editor.literalWord());
        editor.setLiteralWord(true);
        editor.setAddressMode(true);
        equal(false, editor.literalWord());
        editor.setLiteralWord(true);
        equal(false, editor.literalWord());

        Editor literal = new Editor(predictor, APP, true, false);
        literal.setLiteralWord(true);
        equal(false, literal.literalWord());
    }

    private static void protectedTextIsNotLearned() {
        Predictor predictor = new Predictor();
        Editor editor = editor(predictor);
        String text = type(editor, "", ORIGINAL);
        editor.setLiteralWord(true);
        text = type(editor, text, " ");
        String actual = type(editor, text, "noveltext a");
        equal("teh noveltext a", actual);

        Predictor control = new Predictor();
        type(editor(control), text, "noveltext a");
        equal(control.encode(), predictor.encode());
        equal(false, predictor.isKnownWord(ORIGINAL, true));
        equal(true, predictor.isKnownWord("noveltext", true));
    }

    private static void savedPrefixAfterShift() {
        Predictor predictor = new Predictor();
        equal(true, predictor.addWord("iOS"));
        equal(true, predictor.addWord("GetWord"));
        Editor editor = editor(predictor);
        String text = type(editor, "", "i");
        editor.shiftBoundary(text);
        text = type(editor, text, "O");
        equal("iOS", editor.suggestions(text)[CENTRE]);
        equal("iOS", commit(editor, text, editor.accept(text, CENTRE)));

        editor.reset();
        text = type(editor, "", "Get");
        editor.shiftBoundary(text);
        text = type(editor, text, "W");
        equal("GetWord", editor.suggestions(text)[CENTRE]);
        equal("GetWord", commit(editor, text, editor.accept(text, CENTRE)));
    }

    private static void corrections() {
        Predictor predictor = new Predictor();
        Editor editor = editor(predictor);
        String text = type(editor, "", ORIGINAL + " ");
        equal("the ", text);
        Edit undo = editor.backspace(text);
        equal(Edit.Event.AUTO_OVERRIDE, undo.event);
        equal(0, predictor.rejectionCount());
        equal(ORIGINAL, commit(editor, text, undo));
        equal(1, predictor.rejectionCount());
        String recorded = predictor.encode();
        editor.confirmEdit(undo);
        equal(recorded, predictor.encode());

        predictor = new Predictor();
        editor = editor(predictor);
        text = type(editor, "", ORIGINAL);
        Edit tap = editor.accept(text, CENTRE);
        equal(Edit.Event.TAPPED_REPAIR, tap.event);
        text = commit(editor, text, tap);
        equal(0, predictor.rejectionCount());
        equal(ORIGINAL, commit(editor, text, editor.backspace(text)));
        equal(1, predictor.rejectionCount());

        predictor = new Predictor();
        editor = editor(predictor);
        text = type(editor, "", ORIGINAL);
        Edit keep = editor.accept(text, LEFT);
        equal(true, keep.keptSpelling);
        equal(0, predictor.rejectionCount());
        equal(ORIGINAL, commit(editor, text, keep));
        equal(1, predictor.rejectionCount());
    }

    private static void excludedRejections() {
        Predictor predictor = new Predictor();
        Editor editor = editor(predictor);
        String text = type(editor, "", ORIGINAL);
        Edit failed = editor.accept(text, LEFT);
        editor.reset();
        editor.confirmEdit(failed);
        equal(0, predictor.rejectionCount());

        text = type(editor, "", ORIGINAL + " ");
        failed = editor.backspace(text);
        editor.reset();
        editor.confirmEdit(failed);
        equal(0, predictor.rejectionCount());

        editor = editor(predictor);
        Edit unowned = editor.accept(ORIGINAL, LEFT);
        equal(true, unowned.keptSpelling);
        commit(editor, ORIGINAL, unowned);
        equal(0, predictor.rejectionCount());

        for (Editor noLearning : new Editor[] {Editor.withPersonalHistory(predictor, APP),
                new Editor(predictor, APP, false, false)}) {
            text = type(noLearning, "", ORIGINAL);
            equal(ORIGINAL, commit(noLearning, text, noLearning.accept(text, LEFT)));
            equal(0, predictor.rejectionCount());
        }

        editor.reset();
        editor.setAutoCorrect(false);
        text = type(editor, "", ORIGINAL);
        text = commit(editor, text, editor.backspace(text));
        equal("te", text);
        text = type(editor, text, "h ");
        equal("teh ", text);
        equal(0, predictor.rejectionCount());

        editor.reset();
        text = type(editor, "", "th");
        text = commit(editor, text, editor.accept(text, CENTRE));
        equal("th", commit(editor, text, editor.backspace(text)));
        equal(0, predictor.rejectionCount());
    }

    private static void checkLiteral(Editor editor, String text) {
        equal(true, editor.literalWord());
        equal(Arrays.asList("", "", ""), Arrays.asList(editor.suggestions(text)));
    }

    private static Editor editor(Predictor predictor) {
        return new Editor(predictor, APP, false, true);
    }

    private static String type(Editor editor, String before, String keys) {
        String text = before;
        for (int i = 0; i < keys.length(); i++) {
            text = commit(editor, text, editor.type(text, keys.substring(i, i + 1)));
        }
        return text;
    }

    private static String commit(Editor editor, String before, Edit edit) {
        String text = before.substring(0, before.length() - edit.remove) + edit.insert;
        editor.confirmEdit(edit);
        return text;
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
}
