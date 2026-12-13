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
import kbd.words.WordLexicon;

public final class TrainLexiconTest {
    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("word-lexicon-test");
        try {
            Path first = write(directory.resolve("first.txt"),
                    "Apple pear pear. A an Echo Echo. can't naïve hvac-duct Word2\n");
            Path second = write(directory.resolve("second.txt"),
                    "apple Apple pear echo Unique unique. abcdefghijklmnopqrstuvwxyzabcdefg\n");
            Path empty = write(directory.resolve("empty.txt"), "A an can't naïve 123\n");
            Path invalid = Files.write(directory.resolve("invalid.txt"), new byte[] {(byte) 0xc3, 0x28});
            Path destination = directory.resolve("word-lexicon.bin");
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ByteArrayOutputStream error = new ByteArrayOutputStream();
            check(run(output, error, destination, first, second) == 0, error.toString("UTF-8"));
            String report = output.toString("UTF-8");
            check(report.contains("first.txt: 5 word tokens") && report.contains("second.txt: 6 word tokens")
                    && report.contains("3 terms from 11 word tokens"), report);
            try (InputStream input = Files.newInputStream(destination)) {
                WordLexicon lexicon = WordLexicon.read(input);
                check(lexicon.frequency("apple") == 3 && lexicon.frequency("pear") == 3
                        && lexicon.frequency("echo") == 3, "Words were not counted across files");
                check(lexicon.frequency("unique") == 0, "Rare vocabulary should be filtered");
            }
            byte[] original = Files.readAllBytes(destination);
            check(run(output, error, destination, second, first) == 0, error.toString("UTF-8"));
            check(Arrays.equals(original, Files.readAllBytes(destination)), "Unexpected input order dependence");
            check(run(output, error, destination, empty) == 1, "Empty corpus should fail");
            check(run(output, error, destination, first, invalid) == 1, "Malformed input should fail");
            check(Arrays.equals(original, Files.readAllBytes(destination)), "Failure replaced existing output");
            check(run(output, error, first, first) == 1, "Expected output/input alias to fail");
            check(run(output, error, destination) == 2, "Expected a usage error");
            try (Stream<Path> list = Files.list(directory)) {
                check(list.noneMatch(path -> path.getFileName().toString().endsWith(".part")), "Staging file leaked");
            }
        } finally {
            try (Stream<Path> paths = Files.walk(directory)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new)) Files.delete(path);
            }
        }
    }

    private static Path write(Path file, String text) throws Exception {
        return Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    private static int run(ByteArrayOutputStream output, ByteArrayOutputStream error, Path... paths) {
        String[] args = Arrays.stream(paths).map(Path::toString).toArray(String[]::new);
        return TrainLexicon.run(args, new PrintStream(output), new PrintStream(error));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
