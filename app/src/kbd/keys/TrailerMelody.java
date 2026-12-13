package kbd.keys;

/** The plucked lead from Open Source Input, arranged for one note per tap. */
final class TrailerMelody {
    private static final int A3 = 57, D4 = 62, E4 = 64, FS4 = 66, GS4 = 68;
    private static final int A4 = 69, B4 = 71, CS5 = 73, E5 = 76;

    // Leave out the backing chords and delay repeats. The typist supplies the rhythm.
    private static final int[] NOTES = {
        // Opening pickup, 0:01
        E4, GS4, A4, D4, A3, E4, A4, B4,
        CS5, B4, B4, E5, CS5, A4, B4, A4,
        // Two variations on the hook, 0:37
        A4, B4, A4, CS5, CS5, B4, E4,
        A4, B4, A4, CS5, GS4, A4, FS4, E4,
        // The closing A leads back into the pickup, 1:11
        A4, GS4, A4, A4, B4, GS4,
        A4, GS4, A4, B4, A4, GS4, A4
    };

    private TrailerMelody() {}

    static int length() { return NOTES.length; }
    static int noteAt(int index) { return NOTES[index]; }
}
