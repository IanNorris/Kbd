package kbd.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import kbd.chars.CharacterModel;

/** Builds a character model from locally extracted UTF-8 prose. */
public final class TrainCharacters {
    private static final int USAGE_ERROR = 2;
    private static final int TRAINING_ERROR = 1;

    private TrainCharacters() {}

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) System.exit(status);
    }

    static int run(String[] args, PrintStream output, PrintStream error) {
        if (args.length < 2) {
            error.println("Usage: kbd.cli.TrainCharacters OUTPUT INPUT [INPUT...]");
            return USAGE_ERROR;
        }
        try {
            Path destination = Paths.get(args[0]).toAbsolutePath().normalize();
            CharacterModel.Trainer trainer = new CharacterModel.Trainer();
            for (int index = 1; index < args.length; index++) {
                Path source = Paths.get(args[index]);
                if (Files.exists(destination) && Files.isSameFile(destination, source)) {
                    throw new IOException("Output must differ from input: " + source);
                }
                long before = trainer.tokenCount();
                train(source, trainer);
                output.printf(Locale.ROOT, "%s: %d word tokens%n", source, trainer.tokenCount() - before);
            }
            if (trainer.tokenCount() == 0) throw new IOException("No word tokens found in the input");
            save(destination, trainer.build());
            output.printf(Locale.ROOT, "Wrote %s from %d word tokens%n", destination, trainer.tokenCount());
            return 0;
        } catch (IOException | IllegalArgumentException | SecurityException failure) {
            error.println("Could not train character model: " + failure.getMessage());
            return TRAINING_ERROR;
        }
    }

    private static void train(Path source, CharacterModel.Trainer trainer) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(source, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) observe(line, trainer);
        }
    }

    static void observe(String line, CharacterModel.Trainer trainer) {
        EnglishTokens.each(line, trainer::addWord);
    }

    private static void save(Path destination, CharacterModel model) throws IOException {
        Path parent = destination.getParent();
        if (parent == null) throw new IOException("Output must be a file");
        Path staging = Files.createTempFile(parent, ".kbd-characters-", ".part");
        try {
            try (OutputStream stream = Files.newOutputStream(staging)) {
                model.write(stream);
            }
            try {
                Files.move(staging, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(staging, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(staging);
        }
    }
}
