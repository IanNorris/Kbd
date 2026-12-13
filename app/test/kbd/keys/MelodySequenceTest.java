package kbd.keys;

public final class MelodySequenceTest {
    public static void main(String[] args) {
        loopsInOrder();
        retriesSkippedNotes();
        independentSessions();
    }

    private static void loopsInOrder() {
        MelodySequence melody = new MelodySequence();
        for (int loop = 0; loop < 2; loop++) {
            for (int index = 0; index < TrailerMelody.length(); index++) {
                expectNote(melody, index, true);
            }
        }
    }

    private static void retriesSkippedNotes() {
        MelodySequence melody = new MelodySequence();
        for (int index = 0; index < TrailerMelody.length(); index++) {
            expectNote(melody, index, false);
            expectNote(melody, index, false);
            expectNote(melody, index, true);
        }
        expectNote(melody, 0, true);
    }

    private static void independentSessions() {
        MelodySequence first = new MelodySequence();
        expectNote(first, 0, true);
        expectNote(new MelodySequence(), 0, true);
        expectNote(first, 1, true);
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
