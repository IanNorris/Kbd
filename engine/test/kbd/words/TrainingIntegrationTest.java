package kbd.words;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;

public final class TrainingIntegrationTest {
    private static final String APP = "example.prose";
    private static final int CENTRE = 1;

    public static void main(String[] args) throws IOException {
        importIsIndependent();
        typoReviewMatchesExport();
        verifiedWordsWin();
        existingSpaceCorrectionStillWorks();
    }

    private static TextTraining read(String text) throws IOException {
        return TextTraining.read(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    private static String centre(Predictor model, String text) {
        return Editor.withPersonalHistory(model, APP).suggestions(text)[CENTRE];
    }

    private static void importIsIndependent() throws IOException {
        Predictor model = new Predictor();
        model.learn(APP, Collections.emptyList(), "handtyped");
        model.addWord("LunarAPI");
        String previous = model.encode();
        TextTraining training = read("lunar orbit\nsunbeam\n\nlunar orbit\nsunbeam\n\nlunar orbit\nsunbeam");
        model.replaceTraining(training);
        assert centre(model, "lunar orbit ").equals("sunbeam") : centre(model, "lunar orbit ");
        assert centre(model, "orbit su").equals("sunbeam");
        Editor stock = new Editor(model, APP, false, false);
        assert !Arrays.asList(stock.suggestions("lunar orbit ")).contains("sunbeam");
        String encoded = model.encode();
        model = Predictor.decode(encoded);
        assert model.encode().equals(encoded);
        assert model.hasTraining() && centre(model, "lunar orbit ").equals("sunbeam");
        assert model.forgetWord("Sunbeam");
        assert !model.learnedWords().contains("sunbeam");
        model.replaceTraining(training);
        assert model.encode().equals(encoded);
        model.replaceTraining(read("oak\n\nleaf"));
        assert !model.learnedWords().contains("sunbeam");
        assert model.learnedWords().contains("leaf");
        assert model.learnedWords().contains("handtyped");
        model.clearTraining();
        assert !model.hasTraining() && model.encode().equals(previous);
    }

    private static void typoReviewMatchesExport() {
        Predictor model = new Predictor();
        model.observeTypo("orbti", "orbit");
        for (int n = 0; n < 3; n++) model.observeTypo("Ambeint", "Ambient");
        model.observeTypo("https://example.com", "example");
        model = Predictor.decode(model.encode());
        assert !centre(model, "ambeint").equals("ambient");
        model.setPersonalTypos(true);
        assert centre(model, "Ambeint").equals("Ambient");
        TypoReport report = model.typoReport();
        assert report.pairs.size() == 2;
        assert report.export().equals("typed\tretyped\tcount\nambeint\tambient\t3\norbti\torbit\t1\n");
        assert model.removeTypo("Ambeint", "ambient");
        assert !model.removeTypo("ambeint", "ambient");
        assert !centre(model, "ambeint").equals("ambient");
        assert report.pairs.size() == 2 && model.typoCount() == 1;
        assert model.forgetWord("orbit");
        assert model.typoCount() == 0;
        model.observeTypo("orbti", "orbit");
        model.clearTypos();
        assert model.typoReport().export().equals("typed\tretyped\tcount\n");
        assert Predictor.decode(model.encode() + "!typo\t!\tbad\t99999\n").typoCount() == 0;
    }

    private static void existingSpaceCorrectionStillWorks() {
        Predictor model = new Predictor();
        model.setPersonalTypos(true);
        for (int n = 0; n < 3; n++) model.observeTypo("becuase", "because");
        Editor editor = new Editor(model, APP, false, true);
        Edit edit = editor.type("becuase", " ");
        assert edit.event == Edit.Event.AUTO_CORRECTION && edit.insert.equals("because ");
    }

    private static void verifiedWordsWin() throws IOException {
        Predictor model = new Predictor();
        model.setPersonalTypos(true);
        for (int n = 0; n < 3; n++) {
            model.observeTypo("what", "whar");
            model.observeTypo("ambeint", "ambient");
        }
        assert centre(model, "what").equals("what");
        model.replaceTraining(read("ambeint"));
        assert centre(model, "ambeint").equals("ambeint");
        model.clearTraining();
        assert centre(model, "ambeint").equals("ambient");
        assert model.addWord("ambeint");
        assert centre(model, "ambeint").equals("ambeint");
    }
}
