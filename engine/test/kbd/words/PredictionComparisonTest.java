package kbd.words;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.CancellationException;

public final class PredictionComparisonTest {
    private static final String FIRST_APP = "example.one";
    private static final String SECOND_APP = "example.two";
    private static final int REPETITIONS = 50;

    public static void main(String[] args) throws IOException {
        comparesPersonalHistory();
        limitsOffersToIncompleteWords();
        usesTypedContext();
        validatesTotals();
        cancelsOnInterrupt();
    }

    private static void comparesPersonalHistory() {
        Predictor predictor = new Predictor();
        for (int i = 0; i < REPETITIONS; i++) {
            predictor.learn(FIRST_APP, Collections.emptyList(), "tomfall");
            predictor.learn(SECOND_APP, Collections.emptyList(), "tomflan");
        }
        String before = predictor.encode();
        PredictionTotals gain = PredictionComparison.word(predictor, FIRST_APP, "", "TOMFALL");
        expectTotals(gain, 1, 0, 0, 1, 1, 1, 0);
        PredictionTotals loss = PredictionComparison.word(predictor, FIRST_APP, "", "tomorrow");
        expectTotals(loss, 1, 1, 1, 0, 1, 0, 1);
        expectTotals(gain.plus(loss), 2, 1, 1, 1, 2, 1, 1);

        PredictionTotals sideOnly = PredictionComparison.word(predictor, SECOND_APP, "", "TOMFALL");
        expectTotals(sideOnly, 1, 0, 0, 0, 1, 0, 0);
        // Visiting the two app profiles in their original order restores the snapshot's LRU order.
        assert predictor.encode().equals(before);
    }

    private static void limitsOffersToIncompleteWords() {
        Predictor predictor = new Predictor();
        PredictionComparison.Tally tally = new PredictionComparison.Tally(predictor, "", false);
        tally.observeLine("Tomorrow");
        tally.observeLine("X");
        tally.observeLine("can’t");
        tally.observeLine("test@example.com item2 x_y café");
        char[] overLimit = new char[WordLexicon.MAX_WORD_LENGTH + 1];
        Arrays.fill(overLimit, 'x');
        tally.observeLine(new String(overLimit));
        assert tally.words(false) == 3;
        assert tally.words(true) == 2;
        expectCounts(tally.countsBy(0, false), 0, 0);
        expectCounts(tally.countsBy(PredictionComparison.MAX_TYPED, false), 1, 2);
        expectCounts(tally.countsBy(PredictionComparison.MAX_TYPED, true), 1, 2);

        expectTotals(PredictionComparison.word(predictor, FIRST_APP, "", "x"), 1, 0, 0, 0, 0, 0, 0);
        expectTotals(PredictionComparison.word(predictor, FIRST_APP, "", "can’t"), 1, 0, 1, 0, 1, 0, 0);
        assert PredictionComparison.word(predictor, FIRST_APP, "", "test@example.com") == null;
        assert PredictionComparison.word(predictor, FIRST_APP, "user@", "sample") == null;
        assert PredictionComparison.word(predictor, FIRST_APP, "", "café") == null;
        assert PredictionComparison.word(predictor, FIRST_APP, "", new String(overLimit)) == null;
    }

    private static void usesTypedContext() throws IOException {
        Predictor predictor = new Predictor();
        predictor.setLanguageTools(null, null, WordMarkov.pack(Arrays.asList("sentinel", "x"),
                new int[]{WordMarkov.contextKey(0, 1)}, new int[]{100}, new int[]{0, 1},
                new int[]{2}, new int[]{100}));
        expectTotals(PredictionComparison.word(predictor, FIRST_APP, "sentinel ", "x"), 1, 1, 1, 1, 1, 0, 0);
        expectTotals(PredictionComparison.word(predictor, FIRST_APP, "", "x"), 1, 0, 0, 0, 0, 0, 0);
    }

    private static void validatesTotals() {
        try {
            new PredictionTotals(1, 1, 1, 1, 1, 1, 1);
            throw new AssertionError("A word cannot be both a gain and a loss");
        } catch (IllegalArgumentException expected) {
            // Counts loaded from storage must describe a possible set of comparisons.
        }
    }

    private static void cancelsOnInterrupt() {
        Predictor predictor = new Predictor();
        Thread.currentThread().interrupt();
        try {
            PredictionComparison.word(predictor, FIRST_APP, "", "cancelled");
            throw new AssertionError("Expected evaluation to cancel");
        } catch (CancellationException expected) {
            assert Thread.currentThread().isInterrupted();
        } finally {
            Thread.interrupted();
        }
    }

    private static void expectCounts(PredictionComparison.Counts counts, int centre, int any) {
        assert counts.centre == centre : counts.centre;
        assert counts.any == any : counts.any;
    }

    private static void expectTotals(PredictionTotals totals, int words, int stockCentre, int stockAny,
                                     int personalCentre, int personalAny, int gains, int losses) {
        assert totals.words == words : totals.words;
        assert totals.stockCentre == stockCentre : totals.stockCentre;
        assert totals.stockAny == stockAny : totals.stockAny;
        assert totals.personalCentre == personalCentre : totals.personalCentre;
        assert totals.personalAny == personalAny : totals.personalAny;
        assert totals.centreGains == gains : totals.centreGains;
        assert totals.centreLosses == losses : totals.centreLosses;
    }
}
