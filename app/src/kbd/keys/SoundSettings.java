package kbd.keys;

/** Immutable so the sound worker sees one consistent snapshot of the keyboard settings. */
public final class SoundSettings {
    public enum Mode {
        CHROMATIC("key-sounds/"), TRAILER("trailer/"), CLASSICS("classics/");

        final String samples;
        Mode(String samples) { this.samples = samples; }
    }

    public static final SoundSettings OFF = new SoundSettings(Mode.CHROMATIC, false, 0, 0);
    final Mode mode;
    final String samples;
    final int selection;
    final float gain;

    public SoundSettings(Mode mode, boolean piano, int percent, int selection) {
        this.mode = mode;
        samples = piano ? "piano/" : mode.samples;
        this.selection = mode == Mode.CLASSICS ? selection : 0;
        gain = ToneVolume.gain(percent);
    }

    boolean audible() { return gain > 0f; }

    boolean matches(SoundSettings other) {
        return mode == other.mode && samples.equals(other.samples)
            && selection == other.selection && gain == other.gain;
    }
}
