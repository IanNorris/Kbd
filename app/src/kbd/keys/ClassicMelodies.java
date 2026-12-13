package kbd.keys;

import static kbd.keys.MelodyNotes.*;

/** Short single-voice arrangements for typing. Keep playlist bits stable in saved profiles. */
public final class ClassicMelodies {
    static final int UNITS_PER_BEAT = QUARTER;
    static final int TOCCATA = 0;
    public static final int DEFAULT_SELECTION = 1 << TOCCATA;

    private static final int[] MOUNTAIN_KING = {
        note(B3), note(CS4), note(D4), note(E4), note(FS4), note(D4), note(FS4, HALF),
        note(F4), note(CS4), note(F4, HALF), note(E4), note(C4), note(E4, HALF),
        note(B3), note(CS4), note(D4), note(E4), note(FS4), note(D4), note(FS4),
        note(B4), note(BF4), note(FS4), note(D4), note(FS4), note(BF4, HALF),
        fast(B3), fast(CS4), fast(D4), fast(E4), fast(FS4), fast(D4), note(FS4),
        fast(F4), fast(CS4), note(F4), fast(E4), fast(C4), note(E4),
        fast(B3), fast(CS4), fast(D4), fast(E4), fast(FS4), fast(D4), fast(FS4),
        fast(B4), fast(BF4), fast(FS4), fast(BF4), note(B4, HALF)
    };

    private static final int[] FUR_ELISE = {
        note(E5), note(DS5), note(E5), note(DS5), note(E5), note(B4), note(D5), note(C5),
        note(A4, HALF), note(C4), note(E4), note(A4), note(B4, HALF), note(E4), note(GS4), note(B4),
        note(C5, HALF), note(E4), note(E5), note(DS5), note(E5), note(DS5), note(E5), note(B4),
        note(D5), note(C5), note(A4, HALF), note(C4), note(E4), note(A4),
        note(B4, HALF), note(E4), note(C5), note(B4), note(A4, WHOLE)
    };

    private static final int[] TURKISH_MARCH = {
        fast(B3), fast(A3), fast(GS3), fast(A3), note(C4),
        fast(D4), fast(C4), fast(B3), fast(C4), note(E4),
        fast(F4), fast(E4), fast(DS4), fast(E4),
        fast(B4), fast(A4), fast(GS4), fast(A4), fast(B4), fast(A4), fast(GS4), fast(A4),
        note(C5), note(B4), note(C5), note(B4), note(C5), note(B4), note(A4, HALF)
    };

    private static final int[] ENTERTAINER = {
        fast(D4), fast(DS4), fast(E4), note(C5), fast(E4), note(C5), fast(E4), note(C5, HALF),
        fast(C5), fast(D5), fast(DS5), fast(E5), fast(C5), fast(D5),
        note(E5), fast(B4), fast(D5), note(C5, HALF),
        fast(D4), fast(DS4), fast(E4), note(C5), fast(E4), note(C5), fast(E4), note(C5, HALF),
        fast(A4), fast(G4), fast(FS4), fast(A4), fast(C5), note(E5),
        fast(D5), fast(C5), fast(A4), note(D5, HALF)
    };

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

    private static final ClassicMelodies[] SCORES = {
        new ClassicMelodies("Toccata and Fugue in D minor", Toccata.arrangement()),
        new ClassicMelodies("In the Hall of the Mountain King", MOUNTAIN_KING),
        new ClassicMelodies("Für Elise", FUR_ELISE),
        new ClassicMelodies("Turkish March", TURKISH_MARCH),
        new ClassicMelodies("The Entertainer", ENTERTAINER),
        new ClassicMelodies("Twinkle, Twinkle, Little Star", TWINKLE),
        new ClassicMelodies("Ode to Joy", ODE_TO_JOY),
        new ClassicMelodies("Frère Jacques", FRERE_JACQUES)
    };

    private final String title;
    private final int[] notes;

    private ClassicMelodies(String title, int[] notes) {
        this.title = title;
        this.notes = notes;
    }

    public static int count() { return SCORES.length; }
    public static String title(int score) { return SCORES[score].title; }
    public static int bit(int score) { return 1 << score; }

    public static boolean validSelection(int mask) {
        return mask > 0 && mask < (1 << count());
    }

    static int length(int score) { return SCORES[score].notes.length; }
    static int noteAt(int score, int index) { return pitch(SCORES[score].notes[index]); }
    static int unitsAt(int score, int index) { return duration(SCORES[score].notes[index]); }
}
