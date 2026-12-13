package kbd.cli;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import kbd.words.WordLexicon;

public final class LetterEditBenchmarkTest {
    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("letter-edit-benchmark");
        try {
            Path lexicon = directory.resolve("word-lexicon.kwd");
            Map<String, Integer> counts = new HashMap<>();
            counts.put("planets", 100);
            counts.put("planet", 100);
            counts.put("seldom", 3);
            try (OutputStream output = Files.newOutputStream(lexicon)) {
                WordLexicon.fromCounts(counts).write(output);
            }
            Path first = write(directory.resolve("first.txt"),
                    "PLANETS planets planet. TOMMOROW. seldom. co-operate café 123 _cycle");
            Path second = write(directory.resolve("second.txt"), "planet Planets tommorow");
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ByteArrayOutputStream error = new ByteArrayOutputStream();
            check(run(output, error, lexicon, first, second) == 0, error.toString("UTF-8"));
            String report = output.toString("UTF-8");
            check(report.contains("Sample: 2 distinct lexicon words (frequency >= 20), 1 untouched out-of-lexicon words"),
                    report);
            check(report.contains("Omission: 6 cases, already valid 1")
                    && report.contains("Extra insertion: 6 cases") && report.contains("Doubling: 6 cases"), report);
            check(report.contains("First position: 6 cases") && report.contains("Interior position: 6 cases")
                    && report.contains("Last position: 6 cases"), report);
            String control = report.substring(report.indexOf("Untouched out-of-lexicon:"));
            check(control.contains("Space correct changes 0/1") && control.contains("incorrect changes 1/1"), report);

            output.reset();
            check(run(output, error, lexicon, second, first, second) == 0, error.toString("UTF-8"));
            check(report.equals(output.toString("UTF-8")), "Sample changed on duplicate or reordered input");

            StringBuilder unknown = new StringBuilder();
            for (char letter = 'a'; letter <= 'z'; letter++) {
                unknown.append("quux").append(letter).append(' ').append("zzzz").append(letter).append(' ');
            }
            Path many = write(directory.resolve("bounded.txt"), unknown.toString());
            output.reset();
            check(run(output, error, lexicon, many) == 0, error.toString("UTF-8"));
            check(output.toString("UTF-8").contains("32 untouched out-of-lexicon words"), output.toString("UTF-8"));

            check(run(output, error, lexicon) == 2, "Expected a usage error");
            Path invalid = write(directory.resolve("invalid.kwd"), "not a lexicon");
            check(run(output, error, invalid, first) == 1, "Expected an invalid lexicon error");
        } finally {
            try (Stream<Path> paths = Files.walk(directory)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new)) Files.delete(path);
            }
        }
    }

    private static Path write(Path path, String text) throws Exception {
        return Files.write(path, text.getBytes(StandardCharsets.UTF_8));
    }

    private static int run(ByteArrayOutputStream output, ByteArrayOutputStream error, Path... paths) {
        String[] args = new String[paths.length];
        for (int index = 0; index < paths.length; index++) args[index] = paths[index].toString();
        return LetterEditBenchmark.run(args, new PrintStream(output), new PrintStream(error));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
