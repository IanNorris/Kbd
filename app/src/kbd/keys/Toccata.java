package kbd.keys;

import static kbd.keys.MelodyNotes.*;

/** A one-voice cut of BWV 565. Bar numbers follow the Mutopia organ score. */
final class Toccata {
    private Toccata() {}

    static int[] arrangement() {
        return new int[]{
            // Bars 1–3. Give the opening calls their own registers and roll the chord.
            fast(A5), fast(G5), note(A5, WHOLE),
            fast(G5), fast(F5), fast(E5), fast(D5), note(CS5), note(D5, HALF),
            fast(A4), fast(G4), note(A4, WHOLE),
            fast(E4), fast(F4), note(CS4), note(D4, HALF),
            fast(A3), fast(G3), note(A3, WHOLE),
            fast(G3), fast(F3), fast(E3), fast(D3), note(CS3), note(D3, HALF),
            fast(CS4), fast(E4), fast(G4), fast(BF4), fast(CS5), note(E5, HALF), note(D5, WHOLE),

            // Bars 4–5. The repeated three-note figures climb to A.
            fast(CS4),
            fast(D4), fast(E4), fast(CS4), fast(D4), fast(E4), fast(CS4),
            fast(D4), fast(E4), fast(CS4), note(D4), note(E4),
            fast(F4), fast(G4), fast(E4), fast(F4), fast(G4), fast(E4),
            fast(F4), fast(G4), fast(E4), note(F4), note(G4),
            fast(A4), fast(BF4), fast(G4), fast(A4), fast(BF4), fast(G4),
            fast(A4), fast(BF4), fast(G4), note(A4, HALF),

            // Bars 12–14. Interleave the moving line with the other hand's repeated A.
            fast(D4), fast(A3), fast(E4), fast(A3), fast(F4), fast(A3), fast(D4), fast(A3),
            fast(E4), fast(A3), fast(F4), fast(A3), fast(G4), fast(A3), fast(E4), fast(A3),
            fast(F4), fast(A3), fast(G4), fast(A3), fast(A4), fast(A3), fast(F4), fast(A3),
            fast(G4), fast(A3), fast(A4), fast(A3), fast(BF4), fast(A3), fast(G4), fast(A3),
            fast(A4), fast(A3), fast(F4), fast(A3), fast(G4), fast(A3), fast(E4), fast(A3),
            fast(F4), fast(A3), fast(D4), fast(A3), fast(E4), fast(A3), fast(CS4), fast(A3),
            note(D4, HALF),

            // Bars 30–34. Follow the subject, then its answer a fourth higher.
            fast(A4), fast(G4), fast(A4), fast(F4), fast(A4), fast(E4), fast(A4),
            fast(D4), fast(A4), fast(CS4), fast(A4), fast(D4), fast(A4), fast(E4), fast(A4),
            fast(F4), fast(A4), fast(A3), fast(A4), fast(B3), fast(A4), fast(CS4), fast(A4),
            fast(D4), fast(A4), fast(CS4), fast(A4), fast(D4), fast(A4), fast(E4), fast(A4),
            note(F4), note(FS4), note(G4), note(C4),
            fast(D5), fast(C5), fast(D5), fast(BF4), fast(D5), fast(A4), fast(D5),
            fast(G4), fast(D5), fast(FS4), fast(D5), fast(G4), fast(D5), fast(A4), fast(D5),
            fast(BF4), fast(D5), fast(D4), fast(D5), fast(E4), fast(D5), fast(FS4), fast(D5),
            fast(G4), fast(D5), fast(FS4), fast(D5), fast(G4), fast(D5), fast(A4), fast(D5),
            note(BF4), note(D5), note(BF4), note(D5, WHOLE)
        };
    }
}
