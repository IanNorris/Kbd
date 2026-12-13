package kbd.spatial;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import kbd.chars.CharacterModel;

public final class CharacterReplayTest {
    public static void main(String[] args) throws Exception {
        scoresGainedAndLostLetters();
        splitsAtRecognizedKeys();
        preservesBackspaceAndLiteralActions();
        inferenceDoesNotUsePromptBoundaries();
        preservesAmbiguityAndShiftErrors();
        rejectsInvalidDecoderOutput();
        runsWithModelAndMultipleReplayFiles();
        System.out.println("Character replay tests passed");
    }

    private static void scoresGainedAndLostLetters() {
        Trial trial = new Trial("fa");
        trial.tap("D", KeyLayout.key("F").left - 0.05f, 2.5f, 50);
        tap(trial, "A");
        SpatialModel fitted = new SpatialModel();
        CharacterReplay.Comparison result = CharacterReplay.compare(trial, fitted, (model, xs, ys) -> {
            equal("da", recognize(model, xs, ys));
            return "fs";
        });
        equal(1, result.counts.stock);
        equal(1, result.counts.fitted);
        equal(1, result.counts.decodedErrors());
        equal(1, result.counts.gained);
        equal(1, result.counts.lost);
        equal(0, result.counts.unscored);
        equal(1, result.counts.changedRuns);
        equal("da", result.changes.get(0).before);
        equal("fs", result.changes.get(0).after);
    }

    private static void splitsAtRecognizedKeys() {
        Trial trial = new Trial("a b");
        tap(trial, "A");
        trial.tap("N", 7, 3.88f, 100);
        tap(trial, "B");
        SpatialModel fitted = new SpatialModel();
        for (int i = 0; i < 16; i++) {
            fitted.learn("Space", 7, 3.88f);
        }
        List<String> runs = new ArrayList<>();
        CharacterReplay.Comparison result = CharacterReplay.compare(trial, fitted, (model, xs, ys) -> {
            equal(fitted, model);
            String text = recognize(model, xs, ys);
            runs.add(text);
            return text;
        });
        equal(Arrays.asList("a", "b"), runs);
        equal(1, result.counts.stock);
        equal(0, result.counts.fitted);
        equal(0, result.counts.decodedErrors());
    }

    private static void preservesBackspaceAndLiteralActions() {
        Trial trial = new Trial("cat. Dog?1a");
        for (String key : new String[]{"C", "A", "X", "Backspace", "T", ".", "Space",
                "Shift", "D", "O", "G", "?", "1", "A"}) {
            tap(trial, key);
        }
        List<String> runs = new ArrayList<>();
        CharacterReplay.Comparison result = CharacterReplay.compare(trial, new SpatialModel(), (model, xs, ys) -> {
            String text = recognize(model, xs, ys);
            runs.add(text);
            return text;
        });
        equal(Arrays.asList("cat", "dog", "a"), runs);
        equal(0, result.counts.decodedErrors());
        equal(0, result.counts.changedRuns);

        Trial shiftedRetry = new Trial("b");
        for (String key : new String[]{"Shift", "A", "Backspace", "B"}) {
            tap(shiftedRetry, key);
        }
        CharacterReplay.compare(shiftedRetry, new SpatialModel(), (model, xs, ys) -> {
            equal("b", recognize(model, xs, ys));
            return "b";
        });

        Trial shiftBetweenLetters = new Trial("aB");
        tap(shiftBetweenLetters, "A");
        tap(shiftBetweenLetters, "Shift");
        tap(shiftBetweenLetters, "B");
        List<String> shiftRuns = new ArrayList<>();
        CharacterReplay.compare(shiftBetweenLetters, new SpatialModel(), (model, xs, ys) -> {
            String text = recognize(model, xs, ys);
            shiftRuns.add(text);
            return text;
        });
        equal(Arrays.asList("a", "b"), shiftRuns);
    }

    private static void inferenceDoesNotUsePromptBoundaries() {
        List<String> runs = new ArrayList<>();
        CharacterReplay.Decoder decoder = (model, xs, ys) -> {
            String text = recognize(model, xs, ys);
            runs.add(text);
            return text;
        };
        for (String prompt : new String[]{"fan", "fa n"}) {
            Trial trial = new Trial(prompt);
            tap(trial, "F");
            tap(trial, "A");
            tap(trial, "N");
            CharacterReplay.Comparison result = CharacterReplay.compare(trial, new SpatialModel(), decoder);
            equal(prompt.contains(" ") ? 1 : 0, result.counts.decodedErrors());
        }
        equal(Arrays.asList("fan", "fan"), runs);
    }

    private static void preservesAmbiguityAndShiftErrors() {
        Trial duplicate = new Trial("cat");
        for (String key : new String[]{"C", "A", "A", "T"}) {
            tap(duplicate, key);
        }
        CharacterReplay.Comparison ambiguous = CharacterReplay.compare(duplicate, new SpatialModel(),
                (model, xs, ys) -> "cbxt");
        equal(1, ambiguous.counts.fitted);
        equal(1, ambiguous.counts.decodedErrors());
        equal(0, ambiguous.counts.gained);
        equal(0, ambiguous.counts.lost);
        equal(2, ambiguous.counts.unscored);
        equal(2, ambiguous.changes.get(0).unscored);

        Trial missedShift = new Trial("F");
        missedShift.tap("A", KeyLayout.key("A").centerX(), 2.95f, 50);
        tap(missedShift, "F");
        CharacterReplay.Comparison nonletter = CharacterReplay.compare(missedShift, new SpatialModel(),
                (model, xs, ys) -> "bf");
        equal(1, nonletter.counts.fitted);
        equal(1, nonletter.counts.decodedErrors());
        equal(1, nonletter.counts.unscored);
    }

    private static void rejectsInvalidDecoderOutput() {
        Trial trial = new Trial("a");
        tap(trial, "A");
        expectInvalid(() -> CharacterReplay.compare(trial, new SpatialModel(), (model, xs, ys) -> ""));
        expectInvalid(() -> CharacterReplay.compare(trial, new SpatialModel(), (model, xs, ys) -> "A"));
        expectInvalid(() -> CharacterReplay.compare(trial, new SpatialModel(), (model, xs, ys) -> "."));
    }

    private static void runsWithModelAndMultipleReplayFiles() throws Exception {
        Path model = Files.createTempFile("character-replay", ".model");
        Path replay = Files.createTempFile("character-replay", ".kbd");
        try {
            CharacterModel.Trainer trainer = new CharacterModel.Trainer();
            trainer.addWord("cat");
            trainer.addWord("fan");
            trainer.addWord("dog");
            try (OutputStream stream = Files.newOutputStream(model)) {
                trainer.build().write(stream);
            }
            Trial trial = new Trial("cat");
            tap(trial, "C");
            tap(trial, "A");
            tap(trial, "T");
            byte[] originalReplay = ReplayFile.encode(new SpatialModel(), trial.encode())
                    .getBytes(StandardCharsets.UTF_8);
            Files.write(replay, originalReplay);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ByteArrayOutputStream error = new ByteArrayOutputStream();
            String[] args = {model.toString(), replay.toString(), replay.toString()};
            equal(0, CharacterReplay.run(args, new PrintStream(output), new PrintStream(error)));
            String report = output.toString("UTF-8");
            equal(2, report.split("1\\. cat", -1).length - 1);
            equal(true, report.contains("\nTotals\n  Stock 0 errors, fitted 0, fitted + chars 0"));
            equal(true, Arrays.equals(originalReplay, Files.readAllBytes(replay)));
            equal(2, CharacterReplay.run(new String[0], new PrintStream(output), new PrintStream(error)));
        } finally {
            Files.deleteIfExists(replay);
            Files.deleteIfExists(model);
        }
    }

    private static void tap(Trial trial, String key) {
        KeyLayout.Key location = KeyLayout.key("?".equals(key) ? "." : key);
        trial.tap(key, location.centerX(), location.centerY(), 50L * (trial.tapCount() + 1));
    }

    private static String recognize(SpatialModel model, float[] xs, float[] ys) {
        equal(xs.length, ys.length);
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < xs.length; i++) {
            String key = model.predict(xs[i], ys[i]);
            if (key == null || key.length() != 1 || !Character.isUpperCase(key.charAt(0))) {
                throw new AssertionError("Decoder heard a nonletter: " + key);
            }
            result.append(Character.toLowerCase(key.charAt(0)));
        }
        return result.toString();
    }

    private static void expectInvalid(Runnable runnable) {
        try {
            runnable.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected invalid decoder output to be rejected");
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }
}
