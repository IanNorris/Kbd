package kbd.keys;

public final class MelodySequenceTest {
    public static void main(String[] args) {
        loopsInOrder();
        retriesSkippedNotes();
        independentSessions();
        cyclesThroughClassics();
    }

    private static void loopsInOrder() {
        MelodySequence melody = new MelodySequence(false);
        for (int loop = 0; loop < 2; loop++) {
            for (int index = 0; index < TrailerMelody.length(); index++) {
                expectNote(melody, index, true);
            }
        }
    }

    private static void retriesSkippedNotes() {
        MelodySequence melody = new MelodySequence(false);
        for (int index = 0; index < TrailerMelody.length(); index++) {
            expectNote(melody, index, false);
            expectNote(melody, index, false);
            expectNote(melody, index, true);
        }
        expectNote(melody, 0, true);
    }

    private static void independentSessions() {
        MelodySequence first = new MelodySequence(false);
        expectNote(first, 0, true);
        expectNote(new MelodySequence(false), 0, true);
        expectNote(first, 1, true);
    }

    private static void cyclesThroughClassics() {
        MelodySequence melody = new MelodySequence(true);
        int[] openingNotes = {60, 64, 60};
        int[] secondNotes = {60, 64, 62};
        assert ClassicMelodies.count() == openingNotes.length;
        for (int loop = 0; loop < 2; loop++) {
            for (int score = 0; score < ClassicMelodies.count(); score++) {
                assert ClassicMelodies.noteAt(score, 0) == openingNotes[score];
                assert ClassicMelodies.noteAt(score, 1) == secondNotes[score];
                boolean variedRhythm = false;
                for (int index = 0; index < ClassicMelodies.length(score); index++) {
                    int expected = ClassicMelodies.noteAt(score, index);
                    int units = ClassicMelodies.unitsAt(score, index);
                    int before = melody.lastUnits();
                    assert !melody.play(note -> false);
                    assert melody.lastUnits() == before;
                    assert melody.play(note -> note == expected);
                    assert melody.lastUnits() == units;
                    variedRhythm |= units != ClassicMelodies.UNITS_PER_BEAT;
                }
                assert variedRhythm;
            }
        }
    }

    private static void expectNote(MelodySequence melody, int index, boolean played) {
        int[] offered = {KeyNotes.NONE};
        melody.play(note -> {
            assert offered[0] == KeyNotes.NONE : "More than one note was offered";
            offered[0] = note;
            return played;
        });
        int expected = TrailerMelody.noteAt(index);
        assert offered[0] == expected : "Expected " + expected + ", got " + offered[0];
    }
}
