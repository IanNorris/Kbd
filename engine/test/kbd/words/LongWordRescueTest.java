package kbd.words;

import java.util.HashMap;
import java.util.Map;
import kbd.spatial.KeyLayout;
import kbd.spatial.SpatialModel;

public final class LongWordRescueTest {
    private static final String TARGET = "separation";
    private static final String FOUR_MISSES = "dwoatation";
    private static final String FIVE_MISSES = "dwoatatipn";
    private static final float TAP_FROM_EDGE = 0.04f;

    public static void main(String[] args) {
        rescuesEvenWhenTheFirstKeysAreWrong();
        distinguishesEdgeTapsFromCenterTaps();
        allowsMoreEditsInLongerWords();
        leavesCloseAlternativesAndDistantMissesAlone();
    }

    private static void rescuesEvenWhenTheFirstKeysAreWrong() {
        Editor editor = editor(lexicon(TARGET, 1000));
        String before = "a " + FOUR_MISSES;
        expect(TARGET, editor.suggestions(before)[1]);
        expect(FOUR_MISSES, editor.suggestions(before)[0]);
        expect("Separation", editor.suggestions("Dwoatation")[1]);
        expect("DWOATATION", editor.suggestions("DWOATATION")[1]);
        expect(TARGET, editor.suggestions("a sepa")[1]);

        Edit space = editor.type(before, " ");
        expect(before + " ", apply(before, space));
        expect(Edit.Event.WORD_COMMIT, space.event);

        Editor tap = editor(lexicon(TARGET, 1000));
        Edit accepted = tap.accept(before, 1);
        expect(Edit.Event.TAPPED_REPAIR, accepted.event);
        String corrected = apply(before, accepted);
        expect("a " + TARGET, corrected);
        Edit undo = tap.backspace(corrected);
        expect(Edit.Event.SUGGESTION_UNDO, undo.event);
        expect(before, apply(corrected, undo));
        expect(FOUR_MISSES, tap.suggestions(before)[1]);
    }

    private static void distinguishesEdgeTapsFromCenterTaps() {
        WordLexicon words = lexicon(TARGET, 1000);
        Editor centered = editor(words);
        String before = type(centered, FIVE_MISSES, TARGET, false);
        expect(FIVE_MISSES, centered.suggestions(before)[1]);
        Editor edges = editor(words);
        before = type(edges, FIVE_MISSES, TARGET, true);
        expect(TARGET, edges.suggestions(before)[1]);
        expect(before + " ", apply(before, edges.type(before, " ")));
    }

    private static void allowsMoreEditsInLongerWords() {
        String wanted = "electroencephalography";
        // Six nearby substitutions, a swap of "lo" and an extra x.
        String typed = "wlevtrpencxeohaolgrapjt";
        expect(wanted, editor(lexicon(wanted, 1000)).suggestions("a " + typed)[1]);
    }

    private static void leavesCloseAlternativesAndDistantMissesAlone() {
        Editor ambiguous = editor(lexicon(TARGET, 1000, "feparation", 100));
        expect(FOUR_MISSES, ambiguous.suggestions("a " + FOUR_MISSES)[1]);
        Editor exact = editor(lexicon(TARGET, 1000, FOUR_MISSES, 3));
        expect(FOUR_MISSES, exact.suggestions("a " + FOUR_MISSES)[1]);
        Editor livePrefix = editor(lexicon(TARGET, 1000, FOUR_MISSES + "s", 3));
        expect(FOUR_MISSES + "s", livePrefix.suggestions("a " + FOUR_MISSES)[1]);
        Editor wrongSideOfKeyboard = editor(lexicon(TARGET, 1000));
        expect("pqaaratiqn", wrongSideOfKeyboard.suggestions("a pqaaratiqn")[1]);
    }

    private static String type(Editor editor, String typed, String intended, boolean edges) {
        SpatialModel map = new SpatialModel();
        String text = "a ";
        for (int index = 0; index < typed.length(); index++) {
            char source = typed.charAt(index);
            KeyLayout.Key key = KeyLayout.key(String.valueOf(Character.toUpperCase(source)));
            float x = key.centerX();
            if (edges && source != intended.charAt(index)) {
                KeyLayout.Key target = KeyLayout.key(String.valueOf(Character.toUpperCase(intended.charAt(index))));
                x += Math.copySign(key.width / 2 - TAP_FROM_EDGE, target.centerX() - x);
            }
            text = apply(text, editor.type(text, String.valueOf(source), map, x, key.centerY()));
        }
        return text;
    }

    private static WordLexicon lexicon(Object... pairs) {
        Map<String, Integer> counts = new HashMap<>();
        for (int index = 0; index < pairs.length; index += 2) {
            counts.put((String) pairs[index], (Integer) pairs[index + 1]);
        }
        return WordLexicon.fromCounts(counts);
    }

    private static Editor editor(WordLexicon words) {
        Predictor predictor = new Predictor();
        predictor.setLanguageTools(null, words);
        return new Editor(predictor, "test", false, false);
    }

    private static String apply(String text, Edit edit) {
        return text.substring(0, text.length() - edit.remove) + edit.insert;
    }

    private static void expect(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", found " + actual);
    }
}
