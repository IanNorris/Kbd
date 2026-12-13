package kbd.words;

import java.util.Arrays;
import java.util.Collections;

public final class MessagingTermsTest {
    private static final int CENTER = 1;
    private static final String APP = "example.editor";

    public static void main(String[] args) throws Exception {
        stockSuggestions();
        suggestionsWithModel();
        suggestionsWithLearning();
        regularCorrections();
    }

    private static void stockSuggestions() {
        Editor editor = editor(new Predictor());
        for (String word : new String[]{"lol", "brb", "lmao", "tbh", "idk", "btw", "afaik", "iirc",
                "fwiw", "imo", "omg", "smh", "rn", "ttyl", "thx", "LOL", "Brb", "LoL"}) {
            keeps(editor, "okay " + word, word);
        }
        offers(editor, "okay br", "brb");
        offers(editor, "okay ii", "iirc");
        offers(editor, "okay LM", "LMAO");
        String[] initial = editor.suggestions("");
        for (String suggestion : initial) assert !MessagingTerms.contains(WordText.fold(suggestion));
    }

    private static void suggestionsWithModel() throws Exception {
        Predictor predictor = new Predictor();
        // The transposition would qualify as an automatic repair for an unknown word.
        WordLexicon lexicon = WordLexicon.fromCounts(Collections.singletonMap("afaki", 5000));
        WordMarkov markov = WordMarkov.pack(Arrays.asList("afaki", "bring", "ping"),
                new int[]{3}, new int[]{100}, new int[]{0, 2}, new int[]{1, 2}, new int[]{80, 20});
        predictor.setLanguageTools(null, lexicon, markov);
        Editor editor = editor(predictor);
        equal("afaki", editor.suggestions("ping ")[CENTER]);
        equal("bring", editor.suggestions("ping br")[CENTER]);
        offers(editor, "ping br", "brb");
        offers(editor, "ping BR", "BRB");
        keeps(editor, "ping afaik", "afaik");
        keeps(editor, "ping AFAIK", "AFAIK");
        keeps(editor, "ping lol", "lol");
    }

    private static void suggestionsWithLearning() {
        Predictor predictor = new Predictor();
        Editor editor = new Editor(predictor, APP, false, true);
        String before = "that was lo";
        for (int repetition = 0; repetition < 2; repetition++) {
            predictor.learn(APP, Arrays.asList("that", "was"), "lol");
        }
        equal("lol", editor.suggestions(before)[CENTER]);
        equal("that was lol", apply(before, editor.accept(before, CENTER)));
    }

    private static void regularCorrections() {
        Editor editor = editor(new Predictor());
        equal("I'm", editor.suggestions("im")[CENTER]);
        equal("I'm ", apply("im", editor.type("im", " ")));
        equal("the", editor.suggestions("teh")[CENTER]);
        equal("the ", apply("teh", editor.type("teh", " ")));
        equal("account", editor.suggestions("acconut")[CENTER]);
    }

    private static Editor editor(Predictor predictor) {
        return new Editor(predictor, APP, false, false);
    }

    private static void keeps(Editor editor, String input, String word) {
        equal(word, editor.suggestions(input)[CENTER]);
        equal(input + " ", apply(input, editor.type(input, " ")));
    }

    private static void offers(Editor editor, String input, String word) {
        String[] offers = editor.suggestions(input);
        if (!Arrays.asList(offers).contains(word)) {
            throw new AssertionError("Expected " + word + " among " + Arrays.toString(offers));
        }
    }

    private static String apply(String text, Edit edit) {
        return text.substring(0, text.length() - edit.remove) + edit.insert;
    }

    private static void equal(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
}
