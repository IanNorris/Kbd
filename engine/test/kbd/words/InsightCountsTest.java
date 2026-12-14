package kbd.words;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

public final class InsightCountsTest {
    private static final String CHAT = "example.chat";
    private static final String NOTES = "example.notes";
    private static final PredictionTotals SAMPLE = new PredictionTotals(9, 3, 5, 4, 7, 2, 1);

    public static void main(String[] args) {
        roundTrip();
        invalidRecords();
        observationOrder();
        wordLimit();
    }

    private static void roundTrip() {
        InsightCounts counts = new InsightCounts();
        assert counts.record(CHAT, SAMPLE);
        assert counts.record(NOTES, SAMPLE);
        assert counts.record(CHAT, SAMPLE);
        String encoded = counts.encode();
        InsightCounts restored = InsightCounts.decode(encoded);
        assert restored.encode().equals(encoded);
        Map<String, PredictionTotals> snapshot = restored.snapshot();
        assert new ArrayList<>(snapshot.keySet()).equals(Arrays.asList(NOTES, CHAT));
        PredictionTotals chat = snapshot.get(CHAT);
        assert chat.words == 18;
        assert chat.stockCentre == 6 && chat.stockAny == 10;
        assert chat.personalCentre == 8 && chat.personalAny == 14;
        assert chat.centreGains == 4 && chat.centreLosses == 2;
        snapshot.clear();
        assert restored.encode().equals(encoded);
    }

    private static void invalidRecords() {
        InsightCounts counts = new InsightCounts();
        assert !counts.record(null, SAMPLE);
        assert !counts.record("", SAMPLE);
        assert !counts.record("example.\nnotes", SAMPLE);
        assert !counts.record("example..notes", SAMPLE);
        assert !counts.record(CHAT, null);
        assert !counts.record(CHAT, emptyOffers(0));
        assert !counts.record(CHAT, emptyOffers(InsightCounts.MAX_WORDS_PER_APP + 1));
        assert counts.snapshot().isEmpty();

        assert counts.record(CHAT, SAMPLE);
        String valid = counts.encode();
        String damaged = valid
            + "example.invalid\t1\t1\t0\t1\t1\t0\t0\n"
            + "example.unpaired\t2\t1\t1\t2\t2\t0\t0\n"
            + "example.text\tnine\t3\t5\t4\t7\t2\t1\n"
            + CHAT + "\t1\t0\t0\t0\t0\t0\t0\n";
        assert InsightCounts.decode(damaged).encode().equals(valid);
        assert InsightCounts.decode(null).snapshot().isEmpty();
        assert InsightCounts.decode("unrecognized format").snapshot().isEmpty();
    }

    private static void observationOrder() {
        InsightCounts counts = new InsightCounts();
        for (int app = 0; app < InsightCounts.MAX_APPS; app++) assert counts.record("example.app" + app, SAMPLE);
        assert counts.record("example.app0", SAMPLE);
        counts = InsightCounts.decode(counts.encode());
        assert counts.snapshot().get("example.app1") != null;
        assert counts.record(NOTES, SAMPLE);
        Map<String, PredictionTotals> retained = counts.snapshot();
        assert retained.size() == InsightCounts.MAX_APPS;
        assert retained.containsKey("example.app0");
        assert !retained.containsKey("example.app1");
        assert retained.containsKey(NOTES);
    }

    private static void wordLimit() {
        InsightCounts counts = new InsightCounts();
        assert counts.record(CHAT, emptyOffers(InsightCounts.MAX_WORDS_PER_APP - SAMPLE.words));
        assert counts.record(CHAT, SAMPLE);
        assert counts.snapshot().get(CHAT).words == InsightCounts.MAX_WORDS_PER_APP;
        assert counts.record(CHAT, SAMPLE);
        assert counts.snapshot().keySet().equals(Collections.singleton(CHAT));
        assert counts.snapshot().get(CHAT).words == SAMPLE.words;
        assert counts.snapshot().get(CHAT).centreLosses == SAMPLE.centreLosses;
    }

    private static PredictionTotals emptyOffers(int words) {
        return new PredictionTotals(words, 0, 0, 0, 0, 0, 0);
    }
}
