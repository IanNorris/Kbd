package kbd.cli;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import kbd.words.WordLexicon;
import kbd.words.WordMarkov;

public final class WordPredictionBenchmarkTest {
    public static void main(String[] args) throws Exception {
        WordMarkov model = WordMarkov.pack(Arrays.asList("ozone", "stratosphere"),
                new int[]{WordMarkov.contextKey(0, 2)}, new int[]{20}, new int[]{0, 1},
                new int[]{1}, new int[]{20});
        Path file = Files.createTempFile("word-prediction", ".test");
        try {
            Files.write(file, "Stop. Stratosphere ozone.".getBytes(StandardCharsets.UTF_8));
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            try (PrintStream out = new PrintStream(data, true, "UTF-8")) {
                WordPredictionBenchmark.evaluate(WordLexicon.empty(), model,
                        new String[]{file.toString(), file.toString()}, out);
            }
            String report = data.toString("UTF-8");
            assert report.contains("Pooled next word (2) center / any slot, baseline 0.00% / 0.00%, Markov 100.00% / 100.00%") : report;
            assert report.contains("Pooled after two letters (2)") : report;
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
