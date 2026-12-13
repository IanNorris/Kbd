package kbd.keys;

public final class ToneVolumeTest {
    public static void main(String[] args) {
        assert ToneVolume.gain(ToneVolume.DEFAULT_PERCENT) == 1f;
        assert ToneVolume.gain(0) == 0f;
        assert ToneVolume.gain(50) == 0.25f;
        float previous = -1f;
        for (int percent = 0; percent <= ToneVolume.MAX_PERCENT; percent++) {
            assert ToneVolume.valid(percent);
            float gain = ToneVolume.gain(percent);
            assert gain > previous && gain <= 1f;
            previous = gain;
        }
        for (int invalid : new int[]{-1, ToneVolume.MAX_PERCENT + 1, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            assert !ToneVolume.valid(invalid);
            assert ToneVolume.gain(invalid) == 0f;
        }
    }
}
