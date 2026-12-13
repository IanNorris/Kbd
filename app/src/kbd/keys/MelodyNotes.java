package kbd.keys;

/** MIDI pitches and durations for the keyboard's single-voice arrangements. */
final class MelodyNotes {
    static final int CS3 = 49, D3 = 50, E3 = 52, F3 = 53, G3 = 55, GS3 = 56, A3 = 57, B3 = 59;
    static final int C4 = 60, CS4 = 61, D4 = 62, DS4 = 63, E4 = 64, F4 = 65, FS4 = 66;
    static final int G4 = 67, GS4 = 68, A4 = 69, BF4 = 70, B4 = 71;
    static final int C5 = 72, CS5 = 73, D5 = 74, DS5 = 75, E5 = 76, F5 = 77, G5 = 79, A5 = 81;
    static final int EIGHTH = 1, QUARTER = 2, DOTTED_QUARTER = 3, HALF = 4, WHOLE = 8;

    // Keep pitch and subdivision together so edits to an arrangement retain their rhythm.
    private static final int DURATION_BITS = Byte.SIZE;
    private static final int DURATION_MASK = (1 << DURATION_BITS) - 1;

    private MelodyNotes() {}

    static int note(int pitch) { return note(pitch, QUARTER); }
    static int fast(int pitch) { return note(pitch, EIGHTH); }
    static int note(int pitch, int units) { return pitch << DURATION_BITS | units; }
    static int pitch(int note) { return note >> DURATION_BITS; }
    static int duration(int note) { return note & DURATION_MASK; }
}
