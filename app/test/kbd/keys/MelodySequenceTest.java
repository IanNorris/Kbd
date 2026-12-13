package kbd.keys;

public final class MelodySequenceTest {
    public static void main(String[] args) {
        loopsInOrder();
        retriesSkippedNotes();
        independentSessions();
        startsWithDefaultClassic();
        cyclesThroughSelectedClassics();
        preservesPositionWhileTheCurrentClassicStaysSelected();
        startsFirstSelectedClassicWhenCurrentIsRemoved();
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
        MelodySession ime = new MelodySession();
        MelodySession preview = new MelodySession();
        expectNote(ime.trailer, 0, true);
        expectClassic(ime.classics, 0, 0);
        expectNote(preview.trailer, 0, true);
        expectClassic(preview.classics, 0, 0);
        expectNote(ime.trailer, 1, true);
        expectClassic(ime.classics, 0, 1);
    }

    private static void startsWithDefaultClassic() {
        MelodySequence melody = new MelodySequence(true);
        assert melody.selection() == ClassicMelodies.DEFAULT_SELECTION;
        expectClassic(melody, 0, 0);
    }

    private static void cyclesThroughSelectedClassics() {
        MelodySequence melody = new MelodySequence(true);
        int lastScore = ClassicMelodies.count() - 1;
        melody.select(ClassicMelodies.bit(0) | ClassicMelodies.bit(lastScore));
        for (int loop = 0; loop < 2; loop++) {
            for (int score : new int[] {0, lastScore}) {
                for (int index = 0; index < ClassicMelodies.length(score); index++) {
                    int before = melody.lastUnits();
                    assert !melody.play(note -> false);
                    assert melody.lastUnits() == before;
                    expectClassic(melody, score, index);
                }
            }
        }
    }

    private static void preservesPositionWhileTheCurrentClassicStaysSelected() {
        MelodySequence melody = new MelodySequence(true);
        melody.select(ClassicMelodies.bit(1));
        expectClassic(melody, 1, 0);
        melody.select(ClassicMelodies.bit(0) | ClassicMelodies.bit(1));
        expectClassic(melody, 1, 1);
        melody.select(ClassicMelodies.bit(0) | ClassicMelodies.bit(1));
        expectClassic(melody, 1, 2);
    }

    private static void startsFirstSelectedClassicWhenCurrentIsRemoved() {
        MelodySequence melody = new MelodySequence(true);
        melody.select(ClassicMelodies.bit(1));
        expectClassic(melody, 1, 0);
        int selection = ClassicMelodies.bit(0) | ClassicMelodies.bit(2);
        melody.select(selection);
        expectClassic(melody, 0, 0);
        melody.select(ClassicMelodies.bit(2));
        for (int index = 0; index < ClassicMelodies.length(2); index++) {
            expectClassic(melody, 2, index);
        }
        expectClassic(melody, 2, 0);
    }

    private static void expectClassic(MelodySequence melody, int score, int index) {
        int expected = ClassicMelodies.noteAt(score, index);
        assert melody.play(note -> note == expected) : "Wrong pitch for score " + score + " at " + index;
        assert melody.lastUnits() == ClassicMelodies.unitsAt(score, index);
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
