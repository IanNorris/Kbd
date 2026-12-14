package kbd.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Locale;
import kbd.words.PredictionComparison;
import kbd.words.Predictor;
import kbd.words.WordLexicon;
import kbd.words.WordMarkov;

/** Counts first exact offers before a word is complete. Input is one submitted message per line. */
public final class KeystrokeBenchmark {
    private final PredictionComparison.Tally tally;

    KeystrokeBenchmark(Predictor predictor) {
        this(predictor, "", false);
    }

    KeystrokeBenchmark(Predictor predictor, String appId, boolean personal) {
        tally = new PredictionComparison.Tally(predictor, appId, personal);
    }

    public static void main(String[] args) throws IOException {
        if (args.length < 3) throw new IllegalArgumentException(
                "Usage: kbd.cli.KeystrokeBenchmark LEXICON MODEL MESSAGES [MESSAGES...]");
        Predictor predictor = new Predictor();
        try (InputStream words = Files.newInputStream(Paths.get(args[0]));
             InputStream model = Files.newInputStream(Paths.get(args[1]))) {
            predictor.setLanguageTools(null, WordLexicon.read(words), WordMarkov.read(model));
        }
        KeystrokeBenchmark total = new KeystrokeBenchmark(predictor);
        for (int i = 2; i < args.length; i++) {
            KeystrokeBenchmark sample = new KeystrokeBenchmark(predictor);
            try (BufferedReader reader = Files.newBufferedReader(Paths.get(args[i]), StandardCharsets.UTF_8)) {
                String message;
                while ((message = reader.readLine()) != null) sample.observe(message);
            }
            sample.report(System.out, Paths.get(args[i]).getFileName().toString());
            total.tally.add(sample.tally);
        }
        total.report(System.out, "Pooled");
    }

    void observe(String message) {
        tally.observeLine(message);
    }

    void report(PrintStream output, String group) {
        print(output, group + " all", false);
        print(output, group + " 4+", true);
    }

    private void print(PrintStream output, String label, boolean longerOnly) {
        int words = tally.words(longerOnly);
        if (words == 0) return;
        for (int i = 0; i <= PredictionComparison.MAX_TYPED; i++) {
            PredictionComparison.Counts counts = tally.countsBy(i, longerOnly);
            output.printf(Locale.ROOT, "%s by %d, center %d/%d (%.1f%%), any %d/%d (%.1f%%)%n",
                    label, i, counts.centre, words, 100.0 * counts.centre / words,
                    counts.any, words, 100.0 * counts.any / words);
        }
    }
}
