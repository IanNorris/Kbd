package kbd.keys;

import static kbd.keys.SoundSettings.Mode.*;

public final class SoundSettingsTest {
    public static void main(String[] args) {
        assert !SoundSettings.OFF.audible();
        for (SoundSettings.Mode mode : SoundSettings.Mode.values()) {
            SoundSettings piano = new SoundSettings(mode, true, 50, 1);
            assert piano.audible();
            assert piano.gain == .25f;
            assert piano.samples.equals("piano/");
            assert piano.matches(new SoundSettings(mode, true, 50, 1));
            assert !piano.matches(new SoundSettings(mode, false, 50, 1));
            assert !piano.matches(new SoundSettings(mode, true, 20, 1));
            assert !new SoundSettings(mode, true, 0, 1).audible();
            assert piano.matches(new SoundSettings(mode, true, 50, 2)) == (mode != CLASSICS);
        }
        assert !new SoundSettings(TRAILER, true, 50, 1).matches(new SoundSettings(CHROMATIC, true, 50, 1));
        assert new SoundSettings(TRAILER, false, 50, 1).samples.equals("trailer/");
        assert new SoundSettings(CLASSICS, false, 50, 1).samples.equals("classics/");
        assert new SoundSettings(CHROMATIC, false, 50, 1).samples.equals("key-sounds/");
    }
}
