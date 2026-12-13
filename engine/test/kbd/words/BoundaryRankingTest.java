package kbd.words;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public final class BoundaryRankingTest {
    private static final String CHAT = "example.chat";
    private static final String NOTES = "example.notes";

    public static void main(String[] args) throws Exception {
        spaces();
        shifts();
        protectLiteralInput();
        rankCorpusTransitions();
        rankPersonalTransitions();
    }

    private static void spaces() {
        Predictor predictor = new Predictor();
        equal("meet at", predictor.boundaryRepair(CHAT, false, "", "meetnat", 4, false));
        equal("meet at", predictor.boundaryRepair(CHAT, false, "", "meetat", -1, false));
        equal("thank you", predictor.boundaryRepair(CHAT, false, "", "thankyou", -1, false));
        equal("Meet at", predictor.boundaryRepair(CHAT, false, "", "Meet. At", 4, false));
        equal("meet at", predictor.boundaryRepair(CHAT, false, "", "meet.at", 4, false));
        equal("I am", predictor.boundaryRepair(CHAT, false, "", "inam", 1, false));
        equal("take a", predictor.boundaryRepair(CHAT, false, "", "takena", 4, false));
        equal("", predictor.boundaryRepair(CHAT, false, "", "Iam", -1, false));
        equal("", predictor.boundaryRepair(CHAT, false, "", "meeta", -1, false));
        equal("", predictor.boundaryRepair(CHAT, false, "", "meetnat", -1, false));
        equal("", predictor.boundaryRepair(CHAT, false, "", "meetnat", 3, false));
        equal("", predictor.boundaryRepair(CHAT, false, "", "meet. At", -1, false));
        equal("", predictor.boundaryRepair(CHAT, false, "", "meet.  At", 4, false));
        equal("", predictor.boundaryRepair(CHAT, false, "", "meet at", 4, false));
    }

    private static void shifts() {
        Predictor predictor = new Predictor();
        equal("Tom", predictor.boundaryRepair(CHAT, false, "call ", "atom", -1, true));
        equal("Sam", predictor.boundaryRepair(CHAT, false, "call ", "asam", -1, true));
        equal("Nina", predictor.boundaryRepair(CHAT, false, "tell ", "anina", -1, true));
        equal("", predictor.boundaryRepair(CHAT, false, "split the ", "atom", -1, true));
        equal("", predictor.boundaryRepair(CHAT, false, "call ", "atom", -1, false));
        equal("", predictor.boundaryRepair(CHAT, false, "", "atom", -1, true));
        equal("", predictor.boundaryRepair(CHAT, false, "are you ", "athere", -1, true));
    }

    private static void protectLiteralInput() {
        Predictor predictor = new Predictor();
        for (String literal : Arrays.asList("another", "meant", "username", "thankYou", "THANKYOU",
                "thank_you", "th4nkyou", "teh", "cant", "idk")) {
            equal("", predictor.boundaryRepair(CHAT, false, "", literal, -1, false));
        }
        predictor.setLanguageTools(null, WordLexicon.fromCounts(Collections.singletonMap("meetat", 20)));
        equal("", predictor.boundaryRepair(CHAT, false, "", "meetat", -1, false));
        predictor.setLanguageTools(null, WordLexicon.fromCounts(Collections.singletonMap("meetational", 20)));
        equal("", predictor.boundaryRepair(CHAT, false, "", "meetat", -1, false));
        predictor.learn(CHAT, Collections.emptyList(), "meetAt");
        predictor.setLanguageTools(null, WordLexicon.empty());
        equal("", predictor.boundaryRepair(CHAT, true, "", "meetat", -1, false));
        equal("meet at", predictor.boundaryRepair(CHAT, false, "", "meetat", -1, false));
    }

    private static void rankCorpusTransitions() throws Exception {
        Predictor predictor = new Predictor();
        Map<String, Integer> frequencies = new HashMap<>();
        frequencies.put("crisp", 120);
        frequencies.put("leaves", 400);
        WordLexicon words = WordLexicon.fromCounts(frequencies);
        predictor.setLanguageTools(null, words);
        equal("", predictor.boundaryRepair(CHAT, false, "", "crispleaves", -1, false));
        WordMarkov corpus = WordMarkov.pack(Arrays.asList("crisp", "leaves"),
                new int[]{1}, new int[]{100}, new int[]{0, 1}, new int[]{2}, new int[]{40});
        predictor.setLanguageTools(null, words, corpus);
        equal("crisp leaves", predictor.boundaryRepair(CHAT, false, "", "crispleaves", -1, false));
    }

    private static void rankPersonalTransitions() {
        Predictor predictor = new Predictor();
        for (int count = 0; count < 4; count++) {
            predictor.learn(CHAT, Collections.singletonList("now"), "here");
            predictor.learn(NOTES, Collections.singletonList("no"), "where");
            predictor.learn(CHAT, Collections.singletonList("notify"), "Azra");
        }
        equal("now here", predictor.boundaryRepair(CHAT, true, "", "nowhere", -1, false));
        equal("no where", predictor.boundaryRepair(NOTES, true, "", "nowhere", -1, false));
        equal("", predictor.boundaryRepair("example.other", true, "", "nowhere", -1, false));
        equal("", predictor.boundaryRepair(CHAT, false, "", "nowhere", -1, false));
        equal("Azra", predictor.boundaryRepair(CHAT, true, "notify ", "aazra", -1, true));
        equal("", predictor.boundaryRepair(CHAT, false, "notify ", "aazra", -1, true));
    }

    private static void equal(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected [" + expected + "], got [" + actual + "]");
    }
}
