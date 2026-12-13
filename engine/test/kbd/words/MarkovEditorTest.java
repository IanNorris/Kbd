package kbd.words;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public final class MarkovEditorTest {
    private static final int LEFT = 0;
    private static final int CENTER = 1;
    private static final int RIGHT = 2;
    private static final String APP = "example.editor";

    public static void main(String[] args) throws Exception {
        nextWordAndCompletion();
        correctionChoices();
        widerSearch();
        protectedInput();
        personalLearning();
    }

    private static Predictor predictor() throws Exception {
        Map<String, Integer> counts = new HashMap<>();
        counts.put("count", 713);
        counts.put("account", 675);
        counts.put("different", 7871);
        counts.put("document", 473);
        counts.put("documentary", 640);
        counts.put("docunetname", 3);
        counts.put("services", 670);
        Predictor predictor = new Predictor();
        // Both suffixes predict generation, but the longer one favors supply.
        WordMarkov model = WordMarkov.pack(Arrays.asList("count", "different", "electric", "generation",
                        "online", "please", "power", "services", "supply", "think", "we'll"),
                new int[]{6, 7, WordMarkov.contextKey(3, 7), WordMarkov.contextKey(5, 8),
                        WordMarkov.contextKey(6, 7), WordMarkov.contextKey(6, 10)},
                new int[]{40, 100, 100, 100, 100, 100}, new int[]{0, 1, 2, 4, 5, 6, 7},
                new int[]{1, 4, 9, 4, 2, 8, 11}, new int[]{32, 90, 85, 10, 80, 80, 80});
        predictor.setLanguageTools(null, WordLexicon.fromCounts(counts), model);
        return predictor;
    }

    private static void nextWordAndCompletion() throws Exception {
        Editor editor = new Editor(predictor(), APP, false, false);
        equal("generation", editor.suggestions("unknown power ")[CENTER]);
        equal("supply", editor.suggestions("electric power ")[CENTER]);
        equal("supply", editor.suggestions("electric power su")[CENTER]);
        equal("generation", editor.suggestions("electric power ge")[CENTER]);
        equal("generation", editor.suggestions("electric\npower ")[CENTER]);
        equal("generation", editor.suggestions("electric. power ")[CENTER]);
        equal("power", editor.suggestions("electric power")[CENTER]);
        equal("electric power supply", apply("electric power su", editor.accept("electric power su", CENTER)));
        equal("electric power su", apply("electric power supply", editor.backspace("electric power supply")));
    }

    private static void correctionChoices() throws Exception {
        Editor editor = new Editor(predictor(), APP, false, false);
        equal("account", editor.suggestions("acount")[CENTER]);
        String[] offers = editor.suggestions("please acount");
        equal("acount", offers[LEFT]);
        equal("count", offers[CENTER]);
        equal("account", offers[RIGHT]);
        equal("please acount ", apply("please acount", editor.type("please acount", " ")));
        editor.reset();
        equal("well", editor.suggestions("doing well")[CENTER]);
        String[] contraction = editor.suggestions("please think well");
        equal("we'll", contraction[CENTER]);
        equal("well", contraction[LEFT]);
        assert !contraction[LEFT].equals(contraction[RIGHT]);
        equal("please think well ", apply("please think well", editor.type("please think well", " ")));
    }

    private static void widerSearch() throws Exception {
        Editor editor = new Editor(predictor(), APP, false, false);
        equal("dfiferntt", editor.suggestions("dfiferntt")[CENTER]);
        String input = "online services dfiferntt";
        String[] offers = editor.suggestions(input);
        equal("different", offers[CENTER]);
        equal("dfiferntt", offers[LEFT]);
        equal(input + " ", apply(input, editor.type(input, " ")));
        editor.reset();
        String text = apply(input, editor.accept(input, CENTER));
        equal("online services different", text);
        equal(input, apply(text, editor.backspace(text)));
        equal("dfiferntt", editor.suggestions(input)[CENTER]);
        equal("services", editor.suggestions("please power srevixes")[CENTER]);
        equal("different", editor.suggestions("diffrentt")[CENTER]);
    }

    private static void protectedInput() throws Exception {
        Predictor predictor = predictor();
        Editor editor = new Editor(predictor, APP, false, false);
        equal("docunetname", editor.suggestions("docunetn")[CENTER]);
        equal("DIFFRENTT", editor.suggestions("DIFFRENTT")[CENTER]);
        equal("diffrEntt", editor.suggestions("diffrEntt")[CENTER]);
        equal("", editor.suggestions("me@diffrentt")[CENTER]);
        equal("", new Editor(predictor, APP, true, false).suggestions("electric power ")[CENTER]);
        predictor.setLanguageTools(null, null);
        equal("diffrentt", editor.suggestions("diffrentt")[CENTER]);
    }

    private static void personalLearning() throws Exception {
        Predictor predictor = predictor();
        for (int i = 0; i < 4; i++) predictor.learn(APP, Arrays.asList("electric", "power"), "plant");
        predictor.learn(APP, Collections.emptyList(), "diffrentt");
        predictor.learn(APP, Collections.emptyList(), "well");
        String before = predictor.encode();
        Editor personal = new Editor(predictor, APP, false, true);
        equal("plant", personal.suggestions("electric power ")[CENTER]);
        equal("well", personal.suggestions("please think well")[CENTER]);
        equal("diffrentt", personal.suggestions("diffrentt")[CENTER]);
        Editor anonymous = new Editor(predictor, APP, false, false);
        equal("supply", anonymous.suggestions("electric power ")[CENTER]);
        equal("different", anonymous.suggestions("diffrentt")[CENTER]);
        equal(before, predictor.encode());
    }

    private static String apply(String text, Edit edit) {
        return text.substring(0, text.length() - edit.remove) + edit.insert;
    }

    private static void equal(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
}
