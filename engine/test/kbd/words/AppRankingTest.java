package kbd.words;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class AppRankingTest {
    private static final String CHAT = "example.chat";
    private static final String NOTES = "example.notes";
    private static final int CENTER = 1;

    public static void main(String[] args) {
        sharedCompletionsNeedLocalSupport();
        repeatedSharedPhrasesRetainContext();
    }

    private static void sharedCompletionsNeedLocalSupport() {
        Predictor predictor = predictorWithLexicon();
        List<String> context = Collections.singletonList("mineral");
        for (int repeat = 0; repeat < 64; repeat++) predictor.learn(CHAT, context, "zirconite");
        Editor notes = Editor.withPersonalHistory(predictor, NOTES);
        assertCenter(notes, "zir", "zirconite");

        predictor.learn(NOTES, Collections.emptyList(), "unrelated");
        String[] offers = assertCenter(notes, "zir", "zircon");
        assert Arrays.asList(offers).contains("zirconite") : Arrays.toString(offers);
        assertCenter(notes, "zirconite", "zirconite");
        assertCenter(Editor.withPersonalHistory(predictor, CHAT), "zir", "zirconite");

        predictor.learn(NOTES, context, "zirconite");
        assertCenter(notes, "zir", "zircon");
        predictor.learn(NOTES, context, "zirconite");
        predictor.learn(NOTES, context, "zirconite");
        assertCenter(notes, "zir", "zirconite");

        assert predictor.addWord("Zircaloy");
        assertCenter(notes, "zir", "Zircaloy");
    }

    private static void repeatedSharedPhrasesRetainContext() {
        Predictor predictor = predictorWithLexicon();
        List<String> context = Collections.singletonList("porous");
        for (int repeat = 0; repeat < 4; repeat++) predictor.learn(CHAT, context, "zirconite");
        predictor.learn(NOTES, Collections.emptyList(), "unrelated");
        Editor notes = Editor.withPersonalHistory(predictor, NOTES);
        assertCenter(notes, "porous zir", "zirconite");
    }

    private static Predictor predictorWithLexicon() {
        Predictor predictor = new Predictor();
        predictor.setLanguageTools(null, WordLexicon.fromCounts(Collections.singletonMap("zircon", 128)));
        return predictor;
    }

    private static String[] assertCenter(Editor editor, String input, String expected) {
        String[] offers = editor.suggestions(input);
        assert offers[CENTER].equals(expected) : input + " should offer " + expected + " in " + Arrays.toString(offers);
        return offers;
    }
}
