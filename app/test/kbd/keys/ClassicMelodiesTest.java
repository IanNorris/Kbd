package kbd.keys;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import static kbd.keys.MelodyNotes.*;

public final class ClassicMelodiesTest {
    public static void main(String[] args) {
        verifyCatalogue();
        verifyBachThemes();
        resumeDuringFugue();
    }

    private static void verifyCatalogue() {
        Set<String> titles = new HashSet<>();
        int all = 0;
        for (int score = 0; score < ClassicMelodies.count(); score++) {
            String title = ClassicMelodies.title(score);
            assert !title.isEmpty() && titles.add(title);
            int bit = ClassicMelodies.bit(score);
            assert Integer.bitCount(bit) == 1 && (all & bit) == 0;
            all |= bit;
            assert ClassicMelodies.validSelection(bit);
            assert ClassicMelodies.length(score) > 0;
            for (int i = 0; i < ClassicMelodies.length(score); i++) {
                int pitch = ClassicMelodies.noteAt(score, i);
                assert pitch >= KeyNotes.LOWEST && pitch <= KeyNotes.HIGHEST : title;
                assert ClassicMelodies.unitsAt(score, i) > 0 : title;
            }
        }
        assert ClassicMelodies.validSelection(all);
        assert !ClassicMelodies.validSelection(0);
        assert !ClassicMelodies.validSelection(-1);
        assert !ClassicMelodies.validSelection(all + 1);
    }

    private static void verifyBachThemes() {
        int[] score = Toccata.arrangement();
        assert find(score, fast(A5), fast(G5), note(A5, WHOLE)) == 0;
        int rising = find(score, fast(CS4), fast(D4), fast(E4), fast(CS4), fast(D4), fast(E4));
        int alternating = find(score, fast(D4), fast(A3), fast(E4), fast(A3), fast(F4), fast(A3));
        assert rising > 0 && alternating > rising && fugue(score) > alternating;
    }

    private static int fugue(int[] score) {
        return find(score, fast(A4), fast(G4), fast(A4), fast(F4), fast(A4), fast(E4), fast(A4));
    }

    private static int find(int[] score, int... phrase) {
        for (int i = 0; i <= score.length - phrase.length; i++) {
            int j = 0;
            while (j < phrase.length && score[i + j] == phrase[j]) j++;
            if (j == phrase.length) return i;
        }
        throw new AssertionError("Missing theme");
    }

    private static void resumeDuringFugue() {
        MelodySession session = new MelodySession();
        int[] score = Toccata.arrangement();
        int pause = fugue(score) + 1;
        int selection = ClassicMelodies.bit(ClassicMelodies.TOCCATA);
        session.classics.select(selection);
        MelodyTiming timing = new MelodyTiming();
        for (int i = 0; i < pause; i++) tap(timing, session.classics, i * 150L, pitch(score[i]));
        long resumed = TimeUnit.HOURS.toMillis(6);
        tap(timing, session.classics, resumed, pitch(score[pause]));
        // Hiding the board releases the player. The replacement re-applies the same settings.
        session.classics.select(selection);
        tap(new MelodyTiming(), session.classics, resumed + 500, pitch(score[pause + 1]));
    }

    private static void tap(MelodyTiming timing, MelodySequence sequence, long time, int expected) {
        timing.tap(time, true);
        long due = timing.nextAt(sequence.lastUnits());
        assert due >= time && due != MelodyTiming.NO_NOTE;
        assert sequence.play(note -> {
            assert note == expected : "Expected " + expected + " after resuming, got " + note;
            return true;
        });
        timing.consumed(due, true);
        assert timing.nextAt(sequence.lastUnits()) == MelodyTiming.NO_NOTE;
    }
}
