package kbd.keys;

/** Short arrangements of three traditional and classical tunes in C major. */
final class ClassicMelodies {
    private static final int G3 = 55, C4 = 60, D4 = 62, E4 = 64, F4 = 65, G4 = 67, A4 = 69;
    static final int UNITS_PER_BEAT = 2;
    private static final int EIGHTH = 1, QUARTER = UNITS_PER_BEAT, DOTTED_QUARTER = 3, HALF = 4;

    private static final int[] TWINKLE = {
        note(C4), note(C4), note(G4), note(G4), note(A4), note(A4), note(G4, HALF),
        note(F4), note(F4), note(E4), note(E4), note(D4), note(D4), note(C4, HALF),
        note(G4), note(G4), note(F4), note(F4), note(E4), note(E4), note(D4, HALF),
        note(G4), note(G4), note(F4), note(F4), note(E4), note(E4), note(D4, HALF),
        note(C4), note(C4), note(G4), note(G4), note(A4), note(A4), note(G4, HALF),
        note(F4), note(F4), note(E4), note(E4), note(D4), note(D4), note(C4, HALF)
    };

    private static final int[] ODE_TO_JOY = {
        note(E4), note(E4), note(F4), note(G4), note(G4), note(F4), note(E4), note(D4),
        note(C4), note(C4), note(D4), note(E4), note(E4, DOTTED_QUARTER),
        note(D4, EIGHTH), note(D4, HALF),
        note(E4), note(E4), note(F4), note(G4), note(G4), note(F4), note(E4), note(D4),
        note(C4), note(C4), note(D4), note(E4), note(D4, DOTTED_QUARTER),
        note(C4, EIGHTH), note(C4, HALF),
        note(D4), note(D4), note(E4), note(C4),
        note(D4), note(E4, EIGHTH), note(F4, EIGHTH), note(E4), note(C4),
        note(D4), note(E4, EIGHTH), note(F4, EIGHTH), note(E4), note(D4), note(C4), note(D4),
        note(G4, HALF),
        note(E4), note(E4), note(F4), note(G4), note(G4), note(F4), note(E4), note(D4),
        note(C4), note(C4), note(D4), note(E4), note(D4, DOTTED_QUARTER),
        note(C4, EIGHTH), note(C4, HALF)
    };

    private static final int[] FRERE_JACQUES = {
        note(C4), note(D4), note(E4), note(C4),
        note(C4), note(D4), note(E4), note(C4),
        note(E4), note(F4), note(G4, HALF),
        note(E4), note(F4), note(G4, HALF),
        note(G4, EIGHTH), note(A4, EIGHTH), note(G4, EIGHTH), note(F4, EIGHTH), note(E4), note(C4),
        note(G4, EIGHTH), note(A4, EIGHTH), note(G4, EIGHTH), note(F4, EIGHTH), note(E4), note(C4),
        note(C4), note(G3), note(C4, HALF), note(C4), note(G3), note(C4, HALF)
    };

    private static final int[][] SCORES = {TWINKLE, ODE_TO_JOY, FRERE_JACQUES};

    private ClassicMelodies() {}

    private static int note(int pitch) { return note(pitch, QUARTER); }

    // Keep pitch and subdivision together so edits to the arrangement retain their rhythm.
    private static int note(int pitch, int units) { return pitch << 8 | units; }

    static int count() { return SCORES.length; }
    static int length(int score) { return SCORES[score].length; }
    static int noteAt(int score, int index) { return SCORES[score][index] >> 8; }
    static int unitsAt(int score, int index) { return SCORES[score][index] & 0xff; }
}
