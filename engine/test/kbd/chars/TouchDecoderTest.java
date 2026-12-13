package kbd.chars;

import kbd.spatial.SpatialModel;

public final class TouchDecoderTest {
    public static void main(String[] args) {
        CharacterModel.Trainer trainer = new CharacterModel.Trainer();
        for (int sample = 0; sample < 1000; sample++) trainer.addWord("cat");
        TouchDecoder decoder = new TouchDecoder(trainer.build());
        SpatialModel grid = new SpatialModel();
        float[] rows = {3.5f, 2.5f, 1.5f};
        float[] ambiguous = {4.52f, 1, 3.98f};
        assert decoder.decode(grid, ambiguous, rows).equals("cat");
        assert decoder.decode(grid, new float[]{5, 1, 3.5f}, rows).equals("var");
        assert decoder.decode(grid, new float[]{4.52f, 1}, new float[]{3.5f, 2.5f}).equals("va");
        assert decoder.decode(grid, new float[0], new float[0]).isEmpty();
        for (int i = 0; i < 40; i++) {
            grid.learn("C", 4.3f, 3.5f);
            grid.learn("T", 4.1f, 1.5f);
        }
        assert grid.predict(ambiguous[0], rows[0]).equals("C");
        assert decoder.decode(grid, ambiguous, rows).equals("cat");
        reject(decoder, new float[]{1}, new float[]{});
        reject(decoder, new float[]{7}, new float[]{4.5f});
        reject(decoder, new float[]{Float.NaN}, new float[]{1.5f});
    }

    private static void reject(TouchDecoder decoder, float[] xs, float[] ys) {
        try {
            decoder.decode(new SpatialModel(), xs, ys);
            throw new AssertionError("Expected invalid coordinates to fail");
        } catch (IllegalArgumentException expected) {
            // Nonletters must terminate a run before it enters the decoder.
        }
    }
}
