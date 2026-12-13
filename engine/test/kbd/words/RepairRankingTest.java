package kbd.words;

import java.util.Collections;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import kbd.spatial.KeyLayout;
import kbd.spatial.SpatialModel;

public final class RepairRankingTest {
    private static final Map<String, Integer> NO_CONTEXT = Collections.emptyMap();

    public static void main(String[] args) {
        competeWithEarlierProposals();
        contextualPreference();
        boundaryTapAgainstCompletion();
        personalContext();
        preserveOnlyConfidentAutomaticRepairs();
        protectLiteralInput();
        boundLargeSearches();
    }

    private static void personalContext() {
        Predictor predictor = new Predictor();
        Map<String, Integer> counts = new HashMap<>();
        counts.put("even", 500);
        counts.put("eden", 100);
        predictor.setLanguageTools(null, WordLexicon.fromCounts(counts));
        String app = "example.chat";
        for (int repeat = 0; repeat < 4; repeat++) {
            predictor.learn(app, Arrays.asList("garden", "of"), "eden");
        }
        String input = "garden of efen";
        Editor personal = Editor.withPersonalHistory(predictor, app);
        equal("eden", personal.suggestions(input)[1]);
        equal("even", new Editor(predictor, app, false, false).suggestions(input)[1]);
        Edit accept = personal.accept(input, 1);
        assert accept.event == Edit.Event.TAPPED_REPAIR;
        equal("efen", personal.backspace("garden of eden").insert);
        equal("efen", personal.suggestions(input)[1]);
        equal(" ", personal.type(input, " ").insert);
    }

    private static void boundaryTapAgainstCompletion() {
        Map<String, Integer> strong = Collections.singletonMap("to", 200);
        TouchWord edge = taps("ti", "to", 0.45f);
        Spelling best = RepairRanking.againstCompletion("ti", edge, 70, strong);
        equal("to", best.word);
        assert !best.automatic;
        assert RepairRanking.againstCompletion("ti", taps("ti", "to", 0), 70, strong) == Spelling.NONE;
        assert RepairRanking.againstCompletion("ti", new TouchWord(), 70, strong) == Spelling.NONE;
        assert RepairRanking.againstCompletion("ti", edge, 190, strong) == Spelling.NONE;
        assert RepairRanking.againstCompletion("ti", edge, 70, NO_CONTEXT) == Spelling.NONE;
    }

    private static void competeWithEarlierProposals() {
        Map<String, Integer> counts = new HashMap<>();
        counts.put("created", 500);
        counts.put("though", 1_000);
        counts.put("even", 1_000);
        counts.put("fen", 40);
        WordLexicon words = WordLexicon.fromCounts(counts);

        for (String[] example : new String[][] {
                {"crrwtef", "created", "crewter"},
                {"thiifh", "though", "thiigh"},
                {"efen", "even", "fen"}
        }) {
            String source = example[0];
            String expected = example[1];
            String previous = example[2];
            String decoded = source.length() == previous.length() ? previous : "";
            Spelling primary = new Spelling(previous, false, false, "");
            for (TouchWord taps : new TouchWord[] {new TouchWord(), taps(source, expected, 0), taps(source, expected, 0.2f)}) {
                Spelling repair = RepairRanking.rank(source, words, taps, primary, decoded, NO_CONTEXT);
                equal(expected, repair.word);
                assert !repair.automatic;
            }
        }
    }

    private static void contextualPreference() {
        Map<String, Integer> counts = new HashMap<>();
        counts.put("even", 500);
        counts.put("eden", 100);
        counts.put("open", 65_535);
        WordLexicon words = WordLexicon.fromCounts(counts);
        Spelling noContext = repair("efen", words, NO_CONTEXT);
        equal("even", noContext.word);
        equal("eden", noContext.alternative);

        Spelling expectedEden = repair("efen", words, Collections.singletonMap("eden", 300));
        equal("eden", expectedEden.word);
        equal("even", expectedEden.alternative);
        assert !expectedEden.automatic;

        equal("even", repair("efen", words, Collections.singletonMap("open", Integer.MAX_VALUE)).word);
    }

    private static void preserveOnlyConfidentAutomaticRepairs() {
        WordLexicon words = WordLexicon.fromCounts(Collections.singletonMap("planet", 100));
        Spelling automatic = new Spelling("planet", true, false, "");
        assert RepairRanking.rank("palnet", words, new TouchWord(), automatic, "", NO_CONTEXT).automatic;
        assert !repair("palnet", words, Collections.singletonMap("planet", 300)).automatic;

        Map<String, Integer> counts = new HashMap<>();
        counts.put("eden", 400);
        counts.put("even", 500);
        Spelling competing = RepairRanking.rank("efen", WordLexicon.fromCounts(counts), new TouchWord(),
                new Spelling("even", true, false, ""), "", NO_CONTEXT);
        equal("even", competing.word);
        equal("eden", competing.alternative);
        assert !competing.automatic;
    }

    private static void protectLiteralInput() {
        Map<String, Integer> counts = new HashMap<>();
        counts.put("even", 1_000);
        counts.put("created", 500);
        counts.put("stoat", 7);
        WordLexicon words = WordLexicon.fromCounts(counts);
        for (String token : new String[] {"EFeN", "Efen", "ef3n", "even", "crea", "qxzv", "stoau", "ok",
                "abcdefghijklmnopqrstuvwxyzabcdefghijk"}) {
            assert repair(token, words, Collections.singletonMap("even", 300)) == Spelling.NONE : token;
        }
    }

    private static void boundLargeSearches() {
        Map<String, Integer> counts = new HashMap<>();
        Map<String, Integer> scores = new HashMap<>();
        for (int index = 0; index < 5_000; index++) {
            String word = "cr" + (char) ('a' + index / 676) + (char) ('a' + (index / 26) % 26)
                    + (char) ('a' + index % 26) + "zz";
            counts.put(word, 100);
            scores.put(word, 300);
        }
        counts.put("created", 500);
        WordLexicon words = WordLexicon.fromCounts(counts);
        assert repair("crrwtef", words, NO_CONTEXT) == Spelling.NONE;
        equal("created", repair("crrwtef", words, Collections.singletonMap("created", 300)).word);

        counts.put("even", 500);
        counts.put("eden", 100);
        scores.put("eden", 300);
        equal("eden", repair("efen", WordLexicon.fromCounts(counts), scores).word);
    }

    private static Spelling repair(String source, WordLexicon words, Map<String, Integer> context) {
        return RepairRanking.rank(source, words, new TouchWord(), Spelling.NONE, "", context);
    }

    private static TouchWord taps(String source, String intended, float toward) {
        TouchWord taps = new TouchWord();
        SpatialModel grid = new SpatialModel();
        for (int index = 0; index < source.length(); index++) {
            String typed = source.substring(index, index + 1);
            KeyLayout.Key key = KeyLayout.key(typed.toUpperCase(java.util.Locale.ROOT));
            KeyLayout.Key target = KeyLayout.key(intended.substring(index, index + 1).toUpperCase(java.util.Locale.ROOT));
            float x = key.centerX() + toward * (target.centerX() - key.centerX());
            float y = key.centerY() + toward * (target.centerY() - key.centerY());
            assert typed.equalsIgnoreCase(grid.predict(x, y));
            taps.append(typed, grid, x, y);
        }
        return taps;
    }

    private static void equal(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
}
