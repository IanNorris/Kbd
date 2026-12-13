package kbd.words;

import java.util.Collections;

public final class TypingPaceTest {
    private static final String EMPTY_HISTORY = "kbd-words-1\n";
    private static final int WARMUP = Predictor.PACE_WARMUP_WORDS;

    public static void main(String[] args) {
        warmupAndThresholds();
        outliersAndChangingPace();
        portabilityAndReset();
        malformedRecords();
    }

    private static void warmupAndThresholds() {
        Predictor fast = new Predictor();
        TypingPace pace = fast.pace();
        assert fast.encode().equals(EMPTY_HISTORY);
        pace.observe(-1);
        pace.observe(29);
        pace.observe(901);
        pace.observe(Integer.MAX_VALUE);
        assert fast.paceSamples() == 0;
        observe(fast, WARMUP - 1, 80);
        assert fast.paceSamples() == WARMUP - 1;
        assert fast.typicalGapMs() == 0;
        assert !pace.deliberate(240);
        pace.observe(80);
        assert fast.paceSamples() == WARMUP;
        assert fast.typicalGapMs() == 80;
        assert !pace.deliberate(154);
        assert pace.deliberate(155);
        assert !pace.deliberate(901);

        Predictor slow = new Predictor();
        observe(slow, WARMUP, 200);
        assert slow.typicalGapMs() == 200;
        assert !slow.pace().deliberate(329);
        assert slow.pace().deliberate(330);
        assert slow.pace().deliberate(900);

        Predictor min = new Predictor();
        observe(min, WARMUP, 30);
        assert min.typicalGapMs() == 30;
        Predictor max = new Predictor();
        observe(max, WARMUP, 900);
        assert max.typicalGapMs() == 900;
    }

    private static void outliersAndChangingPace() {
        Predictor firstPause = new Predictor();
        firstPause.pace().observe(900);
        observe(firstPause, WARMUP - 1, 120);
        assert Math.abs(firstPause.typicalGapMs() - 120) <= 10 : firstPause.typicalGapMs();
        assert firstPause.pace().deliberate(210);

        Predictor lastPause = new Predictor();
        observe(lastPause, WARMUP - 1, 120);
        lastPause.pace().observe(900);
        assert lastPause.typicalGapMs() <= 135;
        int before = lastPause.typicalGapMs();
        lastPause.pace().observe(900);
        assert lastPause.typicalGapMs() <= before + 9;
        String unchanged = lastPause.encode();
        lastPause.pace().observe(4500);
        assert lastPause.encode().equals(unchanged);

        Predictor changed = new Predictor();
        observe(changed, WARMUP, 150);
        assert changed.pace().deliberate(330);
        observe(changed, 36, 330);
        assert changed.typicalGapMs() >= 315;
        assert !changed.pace().deliberate(330);
        observe(changed, 48, 100);
        assert changed.typicalGapMs() <= 110;
        assert changed.pace().deliberate(200);
        assert changed.paceSamples() == WARMUP;
    }

    private static void portabilityAndReset() {
        Predictor predictor = new Predictor();
        predictor.addWord("Khione");
        predictor.learn("example.chat", Collections.emptyList(), "grove");
        predictor.reject("teh", "the");
        String history = predictor.encode();
        assert Predictor.decode(history).encode().equals(history);

        observe(predictor, WARMUP - 1, 140);
        Predictor restored = Predictor.decode(predictor.encode());
        assert restored.encode().equals(history + "!pace\t11\t140000\n");
        assert restored.typicalGapMs() == 0;
        assert restored.paceSamples() == WARMUP - 1;
        predictor.pace().observe(155);
        restored.pace().observe(155);
        assert restored.encode().equals(predictor.encode());
        assert restored.typicalGapMs() > 140;

        Predictor portable = Predictor.decode(restored.encode());
        assert portable.typicalGapMs() == restored.typicalGapMs();
        assert portable.encode().equals(restored.encode());
        int gap = portable.typicalGapMs();
        assert portable.renameWord("Khione", "Celandine");
        assert portable.forgetWord("grove");
        assert portable.typicalGapMs() == gap;
        assert portable.paceSamples() == WARMUP;
        assert portable.rejectionCount() == 1;
        assert portable.savedWords().equals(Collections.singletonList("Celandine"));
        assert portable.learnedWords().isEmpty();

        restored.resetPace();
        assert restored.typicalGapMs() == 0;
        assert restored.paceSamples() == 0;
        assert restored.encode().equals(history);
        observe(restored, WARMUP, 280);
        assert restored.typicalGapMs() == 280;
    }

    private static void malformedRecords() {
        String history = EMPTY_HISTORY + "\t\tZXhhbXBsZQ==\t1\n";
        String[] invalid = {"!pace", "!pace\t1", "!pace\t1\t120000\t2",
                "!pace\t\t120000", "!pace\t1\t", "!pace\t0\t120000", "!pace\t13\t120000",
                "!pace\t-1\t120000", "!pace\t+1\t120000", "!pace\t01\t120000",
                "!pace\t 1\t120000", "!pace\t1\t29999", "!pace\t1\t900001",
                "!pace\t1\t0120000", "!pace\t1\t+120000", "!pace\t1\t120000\r",
                "!pace\t1\t2147483648"};
        for (String record : invalid) {
            Predictor predictor = Predictor.decode(history + record + "\n");
            assert predictor.encode().equals(history) : record;
        }
        String valid = "!pace\t12\t120000\n";
        assert Predictor.decode(history + valid + "!pace\t12\t900000\n").encode().equals(history + valid);
    }

    private static void observe(Predictor predictor, int samples, int medianMs) {
        for (int i = 0; i < samples; i++) predictor.pace().observe(medianMs);
    }
}
