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
    private static final int RIGHT = 2;

    public static void main(String[] args) throws Exception {
        Predictor predictor = new Predictor();
        if (args.length == 0) {
            predictor.setLanguageTools(null, syntheticLexicon());
        } else {
            WordMarkov markov = WordMarkov.empty();
            if (args.length > 2) {
                try (InputStream input = Files.newInputStream(Paths.get(args[2]))) {
                    markov = WordMarkov.read(input);
                }
            }
            try (InputStream model = Files.newInputStream(Paths.get(args[0]));
                 InputStream words = Files.newInputStream(Paths.get(args[1]))) {
                predictor.setLanguageTools(new TouchDecoder(CharacterModel.read(model)), WordLexicon.read(words), markov);
            }
        }
        for (String[] example : new String[][] {
                {"Isnt", "Isn't"}, {"Dontt", "Don't"},
                {"im", "I'm"}, {"Im", "I'm"}, {"dont", "don't"}, {"youre", "you're"},
                {"whupp3e", "whipped"}, {"Whupp3e", "Whipped"},
                {"lpcsl", "local"}, {"Lpcsl", "Local"}, {"supprt", "support"},
                {"keybord", "keyboard"}, {"keyboarrd", "keyboard"}, {"helllo", "hello"},
                {"alreasy", "already"}, {"Alreasy", "Already"}, {"acconut", "account"}}) {
            exercise(predictor, example[0], example[1]);
        }
        if (args.length > 2) packagedPredictions(predictor);
        repairedContractions(predictor);
        ambiguous(predictor);
        protectedText(predictor);
        completion(predictor);
        competingRepairs(predictor);
        learnedContraction(predictor);
        fallbackChecks();
    }

    private static void packagedPredictions(Predictor predictor) {
        Editor editor = new Editor(predictor, APP, false, false);
        equal("hand", editor.suggestions("on the other ")[CENTER]);
        equal("system", editor.suggestions("operating ")[CENTER]);
        equal("supply", editor.suggestions("a power su")[CENTER]);
        boundaryCompletion(predictor);
        for (String[] pair : new String[][] {{"crrwtef", "created"}, {"thiifh", "though"}, {"efen", "even"},
                {"docunetn", "document"}, {"infprnarion", "information"},
                {"diffrentt", "different"}, {"kmfotmwtion", "information"}}) {
            editor = new Editor(predictor, APP, false, false);
            String text = taps(editor, pair[0]);
            equal(pair[0], editor.suggestions(text)[LEFT]);
            equal(pair[1], editor.suggestions(text)[CENTER]);
            equal(text + " ", edit(text, editor.type(text, " ")));
            editor.reset();
            text = taps(editor, pair[0]);
            equal(pair[1], edit(text, editor.accept(text, CENTER)));
            equal(pair[0], edit(pair[1], editor.backspace(pair[1])));
            equal(pair[0], editor.suggestions(pair[0])[CENTER]);
        }
    }

    private static void boundaryCompletion(Predictor predictor) {
        SpatialModel map = new SpatialModel();
        KeyLayout.Key first = KeyLayout.key("T");
        KeyLayout.Key second = KeyLayout.key("I");
        float towardsNeighbour = 0.45f;
        Editor editor = new Editor(predictor, APP, false, false);
        String prior = "manages ";
        String text = edit(prior, editor.type(prior, "t", map, first.centerX(), first.centerY()));
        text = edit(text, editor.type(text, "i", map, second.centerX() + towardsNeighbour, second.centerY()));
        String[] choices = editor.suggestions(text);
        equal("ti", choices[LEFT]);
        equal("to", choices[CENTER]);
        equal("time", choices[RIGHT]);
        equal(text + " ", edit(text, editor.type(text, " ")));
        editor.reset();
        equal("time", editor.suggestions(text)[CENTER]);
    }

    private static WordLexicon syntheticLexicon() {
        Map<String, Integer> words = new HashMap<>();
        words.put("account", 675);
        words.put("count", 713);
        words.put("local", 1726);
        words.put("support", 2170);
        words.put("keyboard", 565);
        words.put("hello", 196);
        words.put("already", 600);
        words.put("whipped", 120);
        words.put("whipper", 15);
        words.put("isnt", 27);
        words.put("jst", 40);
        words.put("dont", 200);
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

    private static void repairedContractions(Predictor predictor) {
        for (String original : new String[]{"Ijst", "Isntt", "Isnnt", "Isjt"}) {
            Editor editor = new Editor(predictor, APP, false, false);
            String text = taps(editor, original);
            String[] slots = editor.suggestions(text);
            equal(original, slots[LEFT]);
            equal("Isn't", slots[CENTER]);
            assert !Arrays.asList(slots).contains("Isnt");
            equal(original + " ", edit(text, editor.type(text, " ")));
            editor.reset();
            text = taps(editor, original);
            text = edit(text, editor.accept(text, CENTER));
            equal("Isn't", text);
            equal(original, edit(text, editor.backspace(text)));
            equal(original, editor.suggestions(original)[CENTER]);
        }
        Editor editor = new Editor(predictor, APP, false, false);
        String[] slots = editor.suggestions("Isn");
        equal("Isn't", slots[CENTER]);
        assert !Arrays.asList(slots).contains("Isnt");
        equal("IJST ", edit("IJST", editor.type("IJST", " ")));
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

    private static void competingRepairs(Predictor predictor) {
        Editor editor = new Editor(predictor, APP, false, false);
        String original = "Acount";
        String[] choices = editor.suggestions(original);
        equal(original, choices[LEFT]);
        equal("Account", choices[CENTER]);
        equal("Count", choices[RIGHT]);
        equal(original + " ", edit(original, editor.type(original, " ")));
        editor.reset();
        equal("Count", edit(original, editor.accept(original, RIGHT)));
        equal(original, edit("Count", editor.backspace("Count")));
        equal(original, editor.suggestions(original)[CENTER]);
    }

    private static void fallbackChecks() {
        Predictor predictor = new Predictor();
        Editor editor = new Editor(predictor, APP, false, true);
        equal("keyboard", editor.suggestions("keybord")[CENTER]);
        equal("keybord ", edit("keybord", editor.type("keybord", " ")));
        equal("tomorrow", editor.suggestions("tom")[CENTER]);

        Map<String, Integer> words = new HashMap<>();
        words.put("painting", 259);
        words.put("failing", 1000);
        words.put("hello", 500);
        words.put("local", 999);
        words.put("locally", 100);
        words.put("keyboard", 1200);
        predictor.setLanguageTools(null, WordLexicon.fromCounts(words));
        for (String[] pair : new String[][] {{"panting", "painting"}, {"failings", "failing"},
                {"helo", "hello"}, {"lpcsl", "local"}, {"locall", "locally"},
                {"xkeyboard", "keyboard"}, {"keyboardx", "keyboard"}}) {
            editor.reset();
            equal(pair[1], editor.suggestions(pair[0])[CENTER]);
            equal(pair[0] + " ", edit(pair[0], editor.type(pair[0], " ")));
        }
        predictor.learn(APP, Collections.emptyList(), "keybord");
        equal("keybord", editor.suggestions("keybord")[CENTER]);
        equal("keyboard", editor.suggestions("keybord")[LEFT]);
        equal("keybord ", edit("keybord", editor.type("keybord", " ")));
    }

    private static void learnedContraction(Predictor predictor) {
        predictor.learn(APP, Collections.emptyList(), "im");
        predictor.learn(APP, Collections.emptyList(), "isnt");
        Editor editor = new Editor(predictor, APP, false, true);
        String[] partial = editor.suggestions("Isn");
        equal("Isn't", partial[CENTER]);
        assert !Arrays.asList(partial).contains("Isnt");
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
