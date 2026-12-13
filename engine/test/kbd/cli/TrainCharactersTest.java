package kbd.cli;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.Stream;
import kbd.chars.CharacterModel;

public final class TrainCharactersTest {
    public static void main(String[] args) throws Exception {
        CharacterModel.Trainer trainer = new CharacterModel.Trainer();
        TrainCharacters.observe("('Hello'), World! I saw a cat.", trainer);
        TrainCharacters.observe("A B co-operate can't can’t naïve café cafe\u0301 R2D2 v2 node_id"
                + " bob@example.com https://example.com/path example.org 'quoted' X", trainer);
        TrainCharacters.observe("one—two betaΓ Γbeta \uD801\uDC00word plain...", trainer);
        check(trainer.tokenCount() == 11, "Unexpected token count " + trainer.tokenCount());

        Path directory = Files.createTempDirectory("character-trainer");
        try {
            Path first = write(directory.resolve("first.txt"), "Cats are kind.\n");
            Path second = write(directory.resolve("second.txt"), "Cats can play. Dogs can play.\n");
            Path empty = write(directory.resolve("empty.txt"), "A1 D ext.foo 123\n");
            Path modelPath = directory.resolve("characters.bin");
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ByteArrayOutputStream error = new ByteArrayOutputStream();
            check(run(output, error, modelPath, first, second) == 0, error.toString("UTF-8"));
            String report = output.toString("UTF-8");
            check(report.contains("first.txt: 3 word tokens") && report.contains("second.txt: 6 word tokens")
                    && report.contains("from 9 word tokens"), report);
            byte[] original = Files.readAllBytes(modelPath);
            try (InputStream stream = Files.newInputStream(modelPath)) {
                CharacterModel model = CharacterModel.read(stream);
                check(model.logScore("cats") > model.logScore("xqzs"), "CLI wrote unexpected probabilities");
            }
            check(run(output, error, modelPath, first, second) == 0, error.toString("UTF-8"));
            check(Arrays.equals(original, Files.readAllBytes(modelPath)), "Training was not deterministic");

            check(run(output, error, modelPath, empty) == 1, "Expected empty corpus to fail");
            check(error.toString("UTF-8").contains("No word tokens"), error.toString("UTF-8"));
            check(Arrays.equals(original, Files.readAllBytes(modelPath)), "Empty corpus replaced an existing model");
            check(run(output, error, first, first) == 1, "Expected output/input alias to fail");
            check(run(output, error, modelPath) == 2, "Expected a usage error");
        } finally {
            try (Stream<Path> files = Files.walk(directory)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toArray(Path[]::new)) Files.delete(file);
            }
        }
    }

    private static int run(ByteArrayOutputStream output, ByteArrayOutputStream error, Path... paths) {
        String[] args = Arrays.stream(paths).map(Path::toString).toArray(String[]::new);
        return TrainCharacters.run(args, new PrintStream(output), new PrintStream(error));
    }

    private static Path write(Path path, String text) throws Exception {
        return Files.write(path, text.getBytes(StandardCharsets.UTF_8));
    }

    private static void check(boolean success, String message) {
        if (!success) throw new AssertionError(message);
    }
}
