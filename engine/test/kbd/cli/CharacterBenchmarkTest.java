package kbd.cli;

import kbd.chars.CharacterModel;

public final class CharacterBenchmarkTest {
    public static void main(String[] args) {
        CharacterModel.Trainer trainer = new CharacterModel.Trainer();
        for (int i = 0; i < 500; i++) trainer.addWord("keyboard");
        CharacterModel model = trainer.build();
        CharacterBenchmark first = new CharacterBenchmark(model);
        CharacterBenchmark second = new CharacterBenchmark(model);
        try {
            first.summary();
            throw new AssertionError("Empty evaluation produced statistics");
        } catch (IllegalArgumentException expected) {
            // Empty holdouts must never produce NaN in reports.
        }
        for (int i = 0; i < 10000; i++) {
            first.measure("Keyboard", 0, 8);
            second.measure("_keyboard_", 1, 9);
        }
        assert first.summary().equals(second.summary());
        assert first.summary().startsWith("10000 words, ");
        assert !first.summary().contains("Simulated 0 letters");
        assert !first.summary().contains("fixed 0,");
    }
}
