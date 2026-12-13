package kbd.cli;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import kbd.words.WordMarkov;

public final class TrainWordMarkovTest {
    public static void main(String[] args) throws Exception {
        List<List<String>> runs = new ArrayList<>();
        WordSequences.each("We can’t leave, but 'they're here'. Café 7am F2 api.example next\nLine",
                runs::add);
        check(runs.equals(Arrays.asList(Arrays.asList("we", "can't", "leave"), Arrays.asList("but"),
                Arrays.asList("they're", "here"), Arrays.asList("next"), Arrays.asList("line"))), runs.toString());
        runs.clear();
        WordSequences.each("one-two use https://example.test/path then x_y rest", runs::add);
        check(runs.equals(Arrays.asList(Arrays.asList("use"), Arrays.asList("then"), Arrays.asList("rest"))),
                runs.toString());
        runs.clear();
        WordSequences.each("first\u2028second\u2029third", runs::add);
        check(runs.equals(Arrays.asList(Arrays.asList("first"), Arrays.asList("second"), Arrays.asList("third"))),
                runs.toString());

        Path directory = Files.createTempDirectory("word-markov-test");
        try {
            String familiar = "we can test. we can test. we can test. we can run. we can run.\n"
                    + "They can run. They can run. They can run. can prove. prove. prove.\n"
                    + "We can’t leave. We can't leave. We can’t leave.\n"
                    + "speak, hello. speak 123 hello. speak rare hello.\nspeak\nhello\n";
            StringBuilder top = new StringBuilder();
            for (char letter = 'a'; letter <= 'n'; letter++) {
                String follower = "option" + letter;
                top.append("choice ").append(follower).append(". choice ").append(follower)
                        .append(". ").append(follower).append(".\n");
            }
            Path first = write(directory.resolve("first.txt"), familiar);
            Path second = write(directory.resolve("second.txt"), top.toString());
            Path destination = directory.resolve("words.kwm");
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ByteArrayOutputStream error = new ByteArrayOutputStream();
            check(run(output, error, destination, first, second) == 0, error.toString("UTF-8"));
            String report = output.toString("UTF-8");
            check(report.contains("first.txt: ") && report.contains("second.txt: ") && report.contains("contexts"),
                    report);
            try (InputStream input = Files.newInputStream(destination)) {
                WordMarkov model = WordMarkov.read(input);
                List<WordMarkov.Next> next = model.next(Arrays.asList("we", "can"));
                check(next.size() == 4, "Expected four continuations across two orders");
                expect(next.get(0), "test", 3, 5, 2);
                expect(next.get(1), "run", 2, 5, 2);
                expect(next.get(2), "run", 5, 9, 1);
                expect(next.get(3), "test", 3, 9, 1);
                expect(model.next(Arrays.asList("we", "can't")).get(0), "leave", 3, 3, 2);
                check(model.next(Arrays.asList("speak")).isEmpty(), "Transition crossed a boundary");
                next = model.next(Arrays.asList("choice"));
                check(next.size() == WordMarkov.MAX_NEXT, "Top list was not pruned");
                expect(next.get(0), "optiona", 2, 28, 1);
                expect(next.get(11), "optionl", 2, 28, 1);
            }
            byte[] original = Files.readAllBytes(destination);
            check(run(output, error, destination, second, first) == 0, error.toString("UTF-8"));
            check(Arrays.equals(original, Files.readAllBytes(destination)), "Training input order changed the model");
            Path empty = write(directory.resolve("empty.txt"), "7am café 12\n");
            check(run(output, error, destination, empty) == 1, "Expected an empty corpus error");
            check(Arrays.equals(original, Files.readAllBytes(destination)), "Failed training replaced the model");
            check(run(output, error, first, first) == 1, "Expected output/input alias to fail");
            check(run(output, error, destination) == 2, "Expected a usage error");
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
        return TrainWordMarkov.run(args, new PrintStream(output), new PrintStream(error));
    }

    private static void expect(WordMarkov.Next actual, String word, int count, int total, int order) {
        check(word.equals(actual.word) && count == actual.count && total == actual.total && order == actual.order,
                "Unexpected trained continuation for " + word);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
