package kbd.words;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import kbd.chars.CharacterModel;
import kbd.chars.TouchDecoder;
import kbd.spatial.KeyLayout;
import kbd.spatial.SpatialModel;

/** The same checks can run against extracted APK assets or a small synthetic dictionary. */
public final class CorrectionFlowTest {
    private static final String APP = "example.chat";
    private static final int LEFT = 0;
    private static final int CENTER = 1;

    public static void main(String[] args) throws Exception {
        Predictor predictor = new Predictor();
        if (args.length == 0) {
            predictor.setLanguageTools(null, syntheticLexicon());
        } else {
            try (InputStream model = Files.newInputStream(Paths.get(args[0]));
                 InputStream words = Files.newInputStream(Paths.get(args[1]))) {
                predictor.setLanguageTools(new TouchDecoder(CharacterModel.read(model)), WordLexicon.read(words));
            }
        }
        for (String[] example : new String[][] {
                {"im", "I'm"}, {"Im", "I'm"}, {"dont", "don't"}, {"youre", "you're"},
                {"whupp3e", "whipped"}, {"Whupp3e", "Whipped"},
                {"alreasy", "already"}, {"Alreasy", "Already"}, {"acconut", "account"}}) {
            exercise(predictor, example[0], example[1]);
        }
        ambiguous(predictor);
        protectedText(predictor);
        completion(predictor);
        learnedContraction(predictor);
    }

    private static WordLexicon syntheticLexicon() {
        Map<String, Integer> words = new HashMap<>();
        words.put("already", 600);
        words.put("whipped", 120);
        words.put("whipper", 15);
        words.put("dont", 90);
        words.put("programming", 300);
        words.put("programmable", 100);
        return WordLexicon.fromCounts(words);
    }

    private static void exercise(Predictor predictor, String original, String expected) {
        Editor editor = new Editor(predictor, APP, false, false);
        String text = taps(editor, original);
        String[] offers = editor.suggestions(text);
        equal(original, offers[LEFT]);
        equal(expected, offers[CENTER]);
        text = edit(text, editor.type(text, " "));
        equal(expected + " ", text);
        text = edit(text, editor.backspace(text));
        equal(original, text);
        equal(original, editor.suggestions(text)[CENTER]);
        equal(original + " ", edit(text, editor.type(text, " ")));

        editor = new Editor(predictor, APP, false, false);
        editor.setAutoCorrect(false);
        text = taps(editor, original);
        equal(expected, editor.suggestions(text)[CENTER]);
        equal(original + " ", edit(text, editor.type(text, " ")));
        editor.reset();
        text = taps(editor, original);
        text = edit(text, editor.accept(text, CENTER));
        equal(expected, text);
        text = edit(text, editor.backspace(text));
        equal(original, text);
        equal(original, editor.suggestions(text)[CENTER]);
    }

    private static void ambiguous(Predictor predictor) {
        for (String[] example : new String[][] {{"its", "it's"}, {"well", "we'll"}, {"ill", "I'll"}}) {
            Editor editor = new Editor(predictor, APP, false, false);
            String text = example[0];
            equal(text, editor.suggestions(text)[CENTER]);
            equal(example[1], editor.suggestions(text)[LEFT]);
            equal(example[1], edit(text, editor.accept(text, LEFT)));
            editor.reset();
            equal(text + " ", edit(text, editor.type(text, " ")));
        }
    }

    private static void protectedText(Predictor predictor) {
        for (String text : new String[]{"IM", "iM", "I'm", "it’s", "WHUPP3E", "whUpp3e", "whupp33e",
                "whupp3", "passw0rd", "v1beta2", "app_im", "site.im", "host@whupp3e", "Ask Alreasy"}) {
            Editor editor = new Editor(predictor, APP, false, false);
            equal(text + " ", edit(text, editor.type(text, " ")));
        }
        Editor literal = new Editor(predictor, APP, true, false);
        for (String text : new String[]{"im", "whupp3e", "alreasy"}) {
            equal("", literal.suggestions(text)[CENTER]);
            equal(text + " ", edit(text, literal.type(text, " ")));
        }
        Editor editor = new Editor(predictor, APP, false, false);
        equal("today I'm ", edit("today Im", editor.type("today Im", " ")));
    }

    private static void completion(Predictor predictor) {
        Editor editor = new Editor(predictor, APP, false, false);
        String prefix = taps(editor, "alread");
        equal("already", editor.suggestions(prefix)[CENTER]);
        equal("already", edit(prefix, editor.accept(prefix, CENTER)));
        equal("already h", edit("already", editor.type("already", "h")));
        editor.reset();
        String[] choices = editor.suggestions("programm");
        assert Arrays.asList(choices).contains("programming") : Arrays.toString(choices);
        equal("programmable", editor.suggestions("programma")[CENTER]);
        equal("programming", editor.suggestions("programming")[CENTER]);
    }

    private static void learnedContraction(Predictor predictor) {
        predictor.learn(APP, Collections.emptyList(), "im");
        Editor editor = new Editor(predictor, APP, false, true);
        equal("I'm", editor.suggestions("im")[CENTER]);
        equal("im ", edit("im", editor.type("im", " ")));
        predictor.learn(APP, Collections.emptyList(), "alreasy");
        equal("alreasy", editor.suggestions("alreasy")[CENTER]);
        equal("already", editor.suggestions("alreasy")[LEFT]);
        equal("alreasy ", edit("alreasy", editor.type("alreasy", " ")));
    }

    private static String taps(Editor editor, String spelling) {
        String text = "";
        SpatialModel grid = new SpatialModel();
        for (char letter : spelling.toCharArray()) {
            KeyLayout.Key key = KeyLayout.key(String.valueOf(Character.toUpperCase(letter)));
            Edit next = editor.type(text, String.valueOf(letter), grid, key.centerX(), key.centerY());
            text = edit(text, next);
            editor.suggestions(text);
        }
        return text;
    }

    private static String edit(String text, Edit edit) {
        return text.substring(0, text.length() - edit.remove) + edit.insert;
    }

    private static void equal(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
}
