package kbd.words;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class PredictionSampleTest {
    private static final String APP = "example.chat";
    private final List<String> samples = new ArrayList<>();
    private String text = "";
    private final Editor editor;

    private PredictionSampleTest(Editor editor) {
        this.editor = editor;
        editor.setAutoCorrect(false);
        editor.setPredictionObserver((context, target) -> samples.add(context + "[" + target + "]"));
    }

    public static void main(String[] args) {
        samplesOnlyConfirmedWords();
        excludesExternalTextAndCorrections();
        rejectsProtectedFields();
        resetsObserverAtOptInBoundaries();
    }

    private static PredictionSampleTest ordinary() {
        return new PredictionSampleTest(new Editor(new Predictor(), APP, false, true));
    }

    private static void samplesOnlyConfirmedWords() {
        PredictionSampleTest field = ordinary();
        field.text = "external ";
        field.type("one two three four five ");
        assert field.samples.equals(Arrays.asList("[one]", "one [two]", "one two [three]",
            "one two three [four]", "two three four [five]")) : field.samples;
        field.type("six");
        field.editor.type(field.text, " ");
        assert field.samples.size() == 5;
        field.editor.reset();
        field.text = "";
        field.type("new ");
        assert field.samples.get(5).equals("[new]");
    }

    private static void excludesExternalTextAndCorrections() {
        PredictionSampleTest field = ordinary();
        field.text = "prefill";
        field.type("ed ");
        field.apply(field.editor.dictate(field.text, "external"), false);
        field.type(" ");
        field.apply(field.editor.type(field.text, "pasted"), false);
        field.type(" ");
        field.type("tom");
        field.apply(field.editor.accept(field.text, 1), false);
        field.type(" ");
        field.editor.setAutoCorrect(true);
        field.type("teh ");
        assert field.text.endsWith("the ") : field.text;
        field.type("mist");
        field.apply(field.editor.backspace(field.text), false);
        field.type("s ");
        assert field.samples.isEmpty() : field.samples;
        field.type("next ");
        assert field.samples.equals(Arrays.asList("[next]")) : field.samples;
    }

    private static void rejectsProtectedFields() {
        Predictor model = new Predictor();
        for (Editor editor : Arrays.asList(new Editor(model, APP, true, true),
                new Editor(model, APP, false, false), Editor.withPersonalHistory(model, APP))) {
            PredictionSampleTest field = new PredictionSampleTest(editor);
            field.type("private ");
            assert field.samples.isEmpty();
        }
        PredictionSampleTest field = ordinary();
        field.editor.setLiteralWord(true);
        field.type("protected ");
        field.editor.setAddressMode(true);
        field.type("mail ");
        field.editor.setAddressMode(false);
        field.type("safe ");
        assert field.samples.equals(Arrays.asList("[safe]")) : field.samples;
    }

    private static void resetsObserverAtOptInBoundaries() {
        PredictionSampleTest field = ordinary();
        field.type("wor");
        field.editor.setPredictionObserver(null);
        field.type("d hidden sec");
        field.editor.setPredictionObserver((context, target) -> field.samples.add(context + target));
        field.type("ret allowed ");
        assert field.samples.equals(Arrays.asList("allowed")) : field.samples;
    }

    private void type(String keys) {
        for (char key : keys.toCharArray()) {
            apply(editor.type(text, Character.toString(key)), Character.isLetter(key));
        }
    }

    private void apply(Edit edit, boolean physicalLetter) {
        text = text.substring(0, text.length() - edit.remove) + edit.insert;
        editor.confirmEdit(edit, physicalLetter);
    }
}
