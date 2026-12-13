package kbd.keys;

import java.util.function.IntPredicate;

final class MelodySequence {
    private final boolean classics;
    private int score;
    private int next;
    private int lastUnits = ClassicMelodies.UNITS_PER_BEAT;

    MelodySequence(boolean classics) {
        this.classics = classics;
    }

    synchronized int lastUnits() { return lastUnits; }

    synchronized boolean play(IntPredicate playNote) {
        int pitch = classics ? ClassicMelodies.noteAt(score, next) : TrailerMelody.noteAt(next);
        if (!playNote.test(pitch)) return false;
        lastUnits = classics ? ClassicMelodies.unitsAt(score, next) : ClassicMelodies.UNITS_PER_BEAT;
        int length = classics ? ClassicMelodies.length(score) : TrailerMelody.length();
        if (++next == length) {
            next = 0;
            if (classics) score = (score + 1) % ClassicMelodies.count();
        }
        return true;
    }
}
