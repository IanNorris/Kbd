package kbd.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import kbd.words.WordLexicon;

/** Counts ordinary words in locally extracted UTF-8 prose. */
public final class TrainLexicon {
    private static final int USAGE_ERROR = 2;
    private static final int TRAINING_ERROR = 1;

    private TrainLexicon() {}

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) System.exit(status);
    }

    static int run(String[] args, PrintStream output, PrintStream error) {
        if (args.length < 2) {
            error.println("Usage: kbd.cli.TrainLexicon OUTPUT INPUT [INPUT...]");
            return USAGE_ERROR;
        }
        try {
            Path destination = Paths.get(args[0]).toAbsolutePath().normalize();
            Corpus corpus = new Corpus();
            for (int index = 1; index < args.length; index++) {
                Path source = Paths.get(args[index]);
                if (Files.exists(destination) && Files.isSameFile(destination, source)) {
                    throw new IOException("Output must differ from input: " + source);
                }
                long before = corpus.tokens;
                train(source, corpus);
                output.printf(Locale.ROOT, "%s: %d word tokens%n", source, corpus.tokens - before);
            }
            if (corpus.tokens == 0) throw new IOException("No word tokens found in the input");
            WordLexicon lexicon = WordLexicon.fromCounts(corpus.counts);
            TrainingFiles.save(destination, lexicon::write);
            output.printf(Locale.ROOT, "Wrote %s with %d terms from %d word tokens%n",
                    destination, lexicon.size(), corpus.tokens);
            return 0;
        } catch (IOException | IllegalArgumentException | SecurityException failure) {
            error.println("Could not train word lexicon: " + failure.getMessage());
            return TRAINING_ERROR;
        }
    }

    private static void train(Path source, Corpus corpus) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(source, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) EnglishTokens.each(line, corpus::observe);
        }
    }

    private static final class Corpus {
        final Map<String, Integer> counts = new HashMap<>();
        long tokens;

        void observe(String text, int start, int end) {
            int length = end - start;
            if (length < WordLexicon.MIN_WORD_LENGTH || length > WordLexicon.MAX_WORD_LENGTH) return;
            String word = text.substring(start, end).toLowerCase(Locale.ROOT);
            counts.compute(word, (key, previous) -> previous == null ? 1
                    : Math.min(previous + 1, WordLexicon.MAX_FREQUENCY));
            tokens++;
        }
    }
}
