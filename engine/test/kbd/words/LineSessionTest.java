package kbd.words;

import java.util.function.Function;

public final class LineSessionTest {
    private static final String APP = "example.chat";
    private static final String OTHER_APP = "example.notes";
    private static final String PROMPT = "Cheers,";
    private static final String NEXT = "Ava";
    private static final String BLOCK = "\n" + NEXT;
    private static final int LEFT = 0;
    private static final int CENTRE = 1;
    private static final int RIGHT = 2;

    public static void main(String[] args) {
        learnsAfterThreeConfirmedExamples();
        acceptsAndUndoesAnEntireLine();
        completesAManuallyStartedLine();
        protectedFields();
        requiresConfirmedTypingInTheActiveSession();
        observesEachPairOnce();
        optInStartsAtCurrentEdit();
        acceptingAnOfferDoesNotReinforceIt();
        resetsOnContextChanges();
    }

    private static void learnsAfterThreeConfirmedExamples() {
        Predictor predictor = new Predictor();
        teach(predictor, NEXT, true);
        expectNoContinuation(prompted(predictor, APP));
        teach(predictor, NEXT, false);
        expectNoContinuation(prompted(predictor, APP));
        teach(predictor, NEXT, true);

        Field field = prompted(predictor, APP);
        String[] suggestions = field.suggestions();
        String[] ordinary = new Editor(predictor, APP, false, true).suggestions(field.text);
        equal(ordinary[LEFT], suggestions[LEFT]);
        equal(BLOCK, suggestions[CENTRE]);
        equal(ordinary[RIGHT], suggestions[RIGHT]);
        expectNoContinuation(prompted(predictor, OTHER_APP));

        Field wrongCase = new Field(enabled(predictor, APP));
        wrongCase.tap("cheers,");
        expectNoContinuation(wrongCase);
        equal(BLOCK, prompted(Predictor.decode(predictor.encode()), APP).suggestions()[CENTRE]);
    }

    private static void acceptsAndUndoesAnEntireLine() {
        Predictor predictor = learned();
        Field field = prompted(predictor, APP);
        equal(PROMPT + " ", field.text);
        field.accept();
        equal(PROMPT + BLOCK, field.text);
        field.backspace();
        equal(PROMPT + " ", field.text);
        field.tap("\nT");
        equal(PROMPT + "\nT", field.text);

        Field continued = prompted(predictor, APP);
        continued.accept();
        continued.tap("\nDone");
        equal(PROMPT + BLOCK + "\nDone", continued.text);
    }

    private static void completesAManuallyStartedLine() {
        Field field = prompted(learned(), APP);
        field.tap("\nA");
        equal(NEXT, field.suggestions()[CENTRE]);
        field.accept();
        equal(PROMPT + BLOCK, field.text);
        field.backspace();
        equal(PROMPT + "\nA", field.text);

        Field wrongCase = prompted(learned(), APP);
        wrongCase.tap("\na");
        String ordinary = new Editor(new Predictor(), APP, false, true).suggestions(wrongCase.text)[CENTRE];
        equal(ordinary, wrongCase.suggestions()[CENTRE]);
    }

    private static void protectedFields() {
        protectedField(model -> new Editor(model, APP, false, true));
        protectedField(model -> enable(new Editor(model, APP, false, false)));
        protectedField(model -> enable(new Editor(model, APP, true, true)));
        protectedField(model -> {
            Editor editor = enabled(model, APP);
            editor.setAddressMode(true);
            return editor;
        });

        Field literalWord = prompted(learned(), APP);
        literalWord.editor.setLiteralWord(true);
        expectNoContinuation(literalWord);

        Predictor model = new Predictor();
        for (int example = 0; example < 3; example++) {
            Field field = prompted(model, APP);
            field.tap("\n");
            field.editor.setLiteralWord(true);
            field.tap(NEXT + "\n");
            field.editor.finishLines();
        }
        expectNoContinuation(prompted(model, APP));
    }

    private static void protectedField(Function<Predictor, Editor> create) {
        Field reader = new Field(create.apply(learned()));
        reader.tap(PROMPT);
        expectNoContinuation(reader);

        Predictor model = new Predictor();
        for (int example = 0; example < 3; example++) {
            Field field = new Field(create.apply(model));
            field.tap(PROMPT + "\n" + NEXT + "\n");
            field.editor.finishLines();
        }
        expectNoContinuation(prompted(model, APP));
    }

    private static void requiresConfirmedTypingInTheActiveSession() {
        Field existing = new Field(enabled(learned(), APP));
        existing.text = PROMPT + " ";
        expectNoContinuation(existing);

        Predictor model = new Predictor();
        for (int example = 0; example < 3; example++) {
            Field prefilled = new Field(enabled(model, APP));
            prefilled.text = PROMPT + "\n";
            prefilled.tap(NEXT + "\n");
            prefilled.editor.finishLines();

            Field unconfirmed = prompted(model, APP);
            unconfirmed.tap("\n");
            unconfirmed.apply(unconfirmed.editor.type(unconfirmed.text, NEXT), false);
            unconfirmed.editor.finishLines();

            Field unconfirmedEnter = prompted(model, APP);
            unconfirmedEnter.tap("\n" + NEXT);
            unconfirmedEnter.apply(unconfirmedEnter.editor.type(unconfirmedEnter.text, "\n"), false);
            unconfirmedEnter.editor.finishLines();

            Field dictated = prompted(model, APP);
            dictated.tap("\n");
            dictated.apply(dictated.editor.dictate(dictated.text, NEXT), true);
            dictated.tap("\n");
            dictated.editor.finishLines();
        }
        expectNoContinuation(prompted(model, APP));
    }

    private static void optInStartsAtCurrentEdit() {
        Predictor model = new Predictor();
        for (int example = 0; example < 3; example++) {
            Field earlier = new Field(new Editor(model, APP, false, true));
            earlier.tap(PROMPT + "\n");
            earlier.editor.setLearnLines(true);
            earlier.tap(NEXT + "\n");

            Field stale = prompted(model, APP);
            stale.tap("\n");
            stale.apply(stale.editor.type(stale.text, NEXT), false);
            stale.tap("\n");
        }
        expectNoContinuation(prompted(model, APP));

        Field reopened = prompted(model, APP);
        reopened.tap("\n" + NEXT);
        reopened.editor.finishLines();
        reopened.tap("\n");
        teach(model, NEXT, false);
        expectNoContinuation(prompted(model, APP));
    }

    private static void observesEachPairOnce() {
        Predictor predictor = new Predictor();
        Field finished = prompted(predictor, APP);
        finished.tap("\n" + NEXT);
        for (int call = 0; call < 3; call++) finished.editor.finishLines();
        expectNoContinuation(prompted(predictor, APP));

        Field entered = prompted(predictor, APP);
        entered.tap("\n" + NEXT + "\n");
        entered.editor.finishLines();
        entered.editor.finishLines();
        expectNoContinuation(prompted(predictor, APP));

        teach(predictor, NEXT, false);
        equal(BLOCK, prompted(predictor, APP).suggestions()[CENTRE]);
    }

    private static void acceptingAnOfferDoesNotReinforceIt() {
        Predictor model = learned();
        for (int example = 0; example < 6; example++) {
            Field field = prompted(model, APP);
            field.accept();
            field.tap("\n");
            field.editor.finishLines();
        }
        // A conflicting fourth example should suppress the offer even after six acceptances.
        teach(model, "Bo", true);
        expectNoContinuation(prompted(model, APP));
    }

    private static void resetsOnContextChanges() {
        Predictor known = learned();
        Field reset = prompted(known, APP);
        equal(BLOCK, reset.suggestions()[CENTRE]);
        reset.editor.reset();
        expectNoContinuation(reset);

        Field diverged = prompted(known, APP);
        diverged.tap("Today");
        diverged.text = PROMPT + " ";
        expectNoContinuation(diverged);

        Predictor model = new Predictor();
        for (int example = 0; example < 3; example++) {
            Field field = prompted(model, APP);
            field.tap("\n");
            field.editor.reset();
            field.tap(NEXT + "\n");
            field.editor.finishLines();

            Field changed = new Field(enabled(model, APP));
            changed.tap("Hello,\n");
            changed.text = PROMPT + "\n";
            changed.tap(NEXT + "\n");
            changed.editor.finishLines();
        }
        expectNoContinuation(prompted(model, APP));
    }

    private static Predictor learned() {
        Predictor model = new Predictor();
        for (int example = 0; example < 3; example++) teach(model, NEXT, true);
        return model;
    }

    private static void teach(Predictor predictor, String following, boolean enter) {
        Field field = prompted(predictor, APP);
        field.tap("\n" + following);
        if (enter) field.tap("\n");
        else field.editor.finishLines();
    }

    private static Field prompted(Predictor predictor, String app) {
        Field field = new Field(enabled(predictor, app));
        field.tap(PROMPT);
        return field;
    }

    private static Editor enabled(Predictor predictor, String app) {
        return enable(new Editor(predictor, app, false, true));
    }

    private static Editor enable(Editor editor) {
        editor.setLearnLines(true);
        return editor;
    }

    private static void expectNoContinuation(Field field) {
        String centre = field.suggestions()[CENTRE];
        if (centre.startsWith("\n")) throw new AssertionError("Unexpected continuation [" + centre + "]");
    }

    private static void equal(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected [" + expected + "], got [" + actual + "]");
    }

    private static final class Field {
        private final Editor editor;
        private String text = "";

        Field(Editor editor) {
            this.editor = editor;
        }

        void tap(String keys) {
            for (int index = 0; index < keys.length(); index++) {
                apply(editor.type(text, keys.substring(index, index + 1)), true);
            }
        }

        void accept() {
            apply(editor.accept(text, CENTRE), true);
        }

        void backspace() {
            apply(editor.backspace(text), true);
        }

        String[] suggestions() {
            return editor.suggestions(text);
        }

        void apply(Edit edit, boolean confirm) {
            text = text.substring(0, text.length() - edit.remove) + edit.insert;
            if (confirm) editor.confirmEdit(edit);
        }
    }
}
