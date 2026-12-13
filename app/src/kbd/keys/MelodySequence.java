package kbd.keys;

import java.util.function.IntPredicate;

final class MelodySequence {
    private int next;

    void play(IntPredicate playNote) {
        if (playNote.test(TrailerMelody.noteAt(next))) {
            next = (next + 1) % TrailerMelody.length();
        }
    }
}
