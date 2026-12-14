package kbd.words;

import java.util.Arrays;

public final class TypoEditsTest {
    private static final String APP = "example.chat";
    private static final String SWAP = "ambeint";
    private static final String MISSED = "ambent";
    private static final String INTENDED = "ambient";

    public static void main(String[] args) {
        learnsConfirmedManualCorrections();
        rejectsUnconfirmedAndUnownedEdits();
        rejectsProtectedAndInactiveEditors();
        rejectsNonTypoAndMachineEdits();
    }

    private static void learnsConfirmedManualCorrections() {
        Predictor model = model();
        Field suffix = new Field(model);
        suffix.type(SWAP);
        for (int index = 0; index < 4; index++) suffix.backspace();
        suffix.type("ient");
        assert model.typoCount() == 0;
        suffix.type(" ");
        assert count(model, SWAP, INTENDED) == 1;
        assert !Arrays.asList(new Field(model).editor.suggestions(SWAP)).contains(INTENDED);

        Field whole = new Field(model);
        whole.type(SWAP);
        whole.deleteWord();
        whole.type(INTENDED + " ");
        assert count(model, SWAP, INTENDED) == 2;
        assert !Arrays.asList(new Field(model).editor.suggestions(SWAP)).contains(INTENDED);

        Field afterSpace = new Field(model);
        afterSpace.type(SWAP + " ");
        afterSpace.deleteWord();
        afterSpace.type(INTENDED + " ");
        assert count(model, SWAP, INTENDED) == 3;
        assert !model.learnedWords().contains(SWAP);

        Field confirmSpace = new Field(model);
        confirmSpace.editor.setAutoCorrect(true);
        confirmSpace.type(SWAP);
        assert Arrays.asList(confirmSpace.editor.suggestions(confirmSpace.text)).contains(INTENDED);
        confirmSpace.type(" ");
        assert confirmSpace.text.equals(SWAP + " ");
        assert count(model, SWAP, INTENDED) == 3;

        Field tap = new Field(model);
        tap.type(SWAP);
        tap.accept(INTENDED);
        assert tap.text.equals(INTENDED);
        tap.backspace();
        assert tap.text.equals(SWAP);
        assert !Arrays.asList(tap.editor.suggestions(tap.text)).contains(INTENDED);
        tap.deleteWord();
        tap.type(INTENDED + " ");
        assert count(model, SWAP, INTENDED) == 3;

        for (int index = 0; index < 3; index++) {
            Field missed = new Field(model);
            missed.type(MISSED + " ");
            missed.backspace();
            for (int remaining = 0; remaining < 3; remaining++) missed.backspace();
            missed.type("ient ");
        }
        assert count(model, MISSED, INTENDED) == 3;
        assert Arrays.asList(new Field(model).editor.suggestions(MISSED)).contains(INTENDED);
        assert !Arrays.asList(new Editor(model, APP, false, false).suggestions(MISSED)).contains(INTENDED);
        model.setPersonalTypos(false);
        assert !Arrays.asList(new Field(model).editor.suggestions(MISSED)).contains(INTENDED);
    }

    private static void rejectsUnconfirmedAndUnownedEdits() {
        Predictor model = model();
        Field failed = new Field(model);
        failed.type(SWAP);
        failed.deleteWord();
        failed.type(INTENDED);
        failed.editor.type(failed.text, " ");
        assert model.typoCount() == 0;
        failed.editor.reset();
        failed.type(" ");

        Field missingDeletion = new Field(model);
        missingDeletion.type(SWAP);
        Edit delete = missingDeletion.editor.deleteWord(missingDeletion.text);
        missingDeletion.text = missingDeletion.text.substring(0, missingDeletion.text.length() - delete.remove);
        missingDeletion.type(INTENDED + " ");

        Field preexisting = new Field(model);
        preexisting.text = SWAP;
        preexisting.deleteWord();
        preexisting.type(INTENDED + " ");

        Field changed = new Field(model);
        changed.type(SWAP);
        changed.deleteWord();
        changed.text = "host changed ";
        changed.type(INTENDED + " ");

        Field partial = new Field(model);
        partial.text = "amb";
        partial.type("eint");
        partial.deleteWord();
        partial.type(INTENDED + " ");

        Field dictated = new Field(model);
        dictated.apply(dictated.editor.dictate(dictated.text, SWAP));
        dictated.deleteWord();
        dictated.type(INTENDED + " ");
        assert model.typoCount() == 0;
    }

    private static void rejectsProtectedAndInactiveEditors() {
        Predictor model = model();
        Field off = new Field(new Editor(model, APP, false, true));
        rewrite(off, SWAP, INTENDED);
        Field turnedOnMidWord = new Field(new Editor(model, APP, false, true));
        turnedOnMidWord.type("amb");
        turnedOnMidWord.editor.setLearnTypos(true);
        rewrite(turnedOnMidWord, "eint", INTENDED);
        for (Editor editor : Arrays.asList(new Editor(model, APP, true, true),
                new Editor(model, APP, false, false), Editor.withPersonalHistory(model, APP))) {
            editor.setLearnTypos(true);
            rewrite(new Field(editor), SWAP, INTENDED);
        }
        Field address = new Field(model);
        address.editor.setAddressMode(true);
        rewrite(address, SWAP, INTENDED);
        Field literal = new Field(model);
        literal.editor.setLiteralWord(true);
        rewrite(literal, SWAP, INTENDED);
        assert model.typoCount() == 0;
    }

    private static void rejectsNonTypoAndMachineEdits() {
        Predictor model = model();
        rewrite(new Field(model), "keyboar", "keyboard");
        rewrite(new Field(model), SWAP, "align");
        rewrite(new Field(model), SWAP + ",", INTENDED);
        rewrite(new Field(model), "mail@" + SWAP, INTENDED);

        Field suggestion = new Field(model);
        suggestion.type(SWAP);
        for (int index = 0; index < 4; index++) suggestion.backspace();
        suggestion.accept(INTENDED);
        suggestion.type(" ");

        Field auto = new Field(model);
        auto.editor.setAutoCorrect(true);
        auto.type("teh ");
        assert auto.text.equals("the ");
        auto.backspace();
        assert auto.text.equals("teh");
        auto.deleteWord();
        auto.type("the ");
        assert model.typoCount() == 0;
    }

    private static void rewrite(Field field, String original, String replacement) {
        field.type(original);
        field.deleteWord();
        field.type(replacement + " ");
    }

    private static Predictor model() {
        Predictor model = new Predictor();
        model.setPersonalTypos(true);
        model.addWord(INTENDED);
        return model;
    }

    private static int count(Predictor model, String original, String replacement) {
        return model.typoReport().pairs.stream()
                .filter(pair -> pair.original.equals(original) && pair.replacement.equals(replacement))
                .mapToInt(pair -> pair.count).sum();
    }

    private static final class Field {
        final Editor editor;
        String text = "";

        Field(Predictor model) {
            this(new Editor(model, APP, false, true));
            editor.setLearnTypos(true);
        }

        Field(Editor editor) {
            this.editor = editor;
            editor.setAutoCorrect(false);
        }

        void accept(String choice) {
            String[] choices = editor.suggestions(text);
            int index = Arrays.asList(choices).indexOf(choice);
            assert index >= 0 : Arrays.toString(choices);
            apply(editor.accept(text, index));
        }

        void backspace() { apply(editor.backspace(text)); }

        void deleteWord() {
            apply(editor.deleteWord(text));
            editor.finishDelete();
        }

        void type(String keys) {
            for (char key : keys.toCharArray()) apply(editor.type(text, Character.toString(key)));
        }

        void apply(Edit edit) {
            if (edit == Edit.NONE) return;
            text = text.substring(0, text.length() - edit.remove) + edit.insert;
            editor.confirmEdit(edit);
        }
    }
}
