package kbd.keys;

import java.util.function.IntPredicate;

final class MelodySequence {
    private final boolean classics;
    private int selection = ClassicMelodies.DEFAULT_SELECTION;
    private int score = Integer.numberOfTrailingZeros(selection);
    private int next;
    private int lastUnits = ClassicMelodies.UNITS_PER_BEAT;

    MelodySequence(boolean classics) {
        this.classics = classics;
    }

    synchronized int lastUnits() { return lastUnits; }

    synchronized int selection() { return selection; }

    synchronized void select(int selection) {
        if (!ClassicMelodies.validSelection(selection)) selection = ClassicMelodies.DEFAULT_SELECTION;
        this.selection = selection;
        if ((selection & ClassicMelodies.bit(score)) == 0) {
            score = Integer.numberOfTrailingZeros(selection);
            next = 0;
        }
    }

    synchronized boolean play(IntPredicate playNote) {
        int pitch = classics ? ClassicMelodies.noteAt(score, next) : TrailerMelody.noteAt(next);
        if (!playNote.test(pitch)) return false;
        lastUnits = classics ? ClassicMelodies.unitsAt(score, next) : ClassicMelodies.UNITS_PER_BEAT;
        int length = classics ? ClassicMelodies.length(score) : TrailerMelody.length();
        if (++next == length) {
            next = 0;
            if (classics) {
                do {
                    score = (score + 1) % ClassicMelodies.count();
                } while ((selection & ClassicMelodies.bit(score)) == 0);
            }
        }
        return true;
    }
}
