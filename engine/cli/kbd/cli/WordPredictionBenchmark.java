package kbd.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import kbd.words.Editor;
import kbd.words.Predictor;
import kbd.words.WordLexicon;
import kbd.words.WordMarkov;

/** Paired editor comparison on the same held-out next words, with learning disabled. */
public final class WordPredictionBenchmark {
    private static final int SAMPLE_INTERVAL = 64;
    private static final int CONTEXT_WORDS = 3;
    private static final int PREFIX_LENGTH = 2;
    private static final int CENTER = 1;
    private final Editor baseline;
    private final Editor contextual;
    private final Comparison next = new Comparison();
    private final Comparison partial = new Comparison();
    private int transitions;

    private WordPredictionBenchmark(WordLexicon lexicon, WordMarkov markov) {
        baseline = editor(lexicon, WordMarkov.empty());
        contextual = editor(lexicon, markov);
    }

    private static Editor editor(WordLexicon lexicon, WordMarkov markov) {
        Predictor predictor = new Predictor();
        predictor.setLanguageTools(null, lexicon, markov);
        return new Editor(predictor, "", false, false);
    }

    public static void main(String[] args) throws IOException {
        if (args.length < 3) throw new IllegalArgumentException(
                "Usage: kbd.cli.WordPredictionBenchmark LEXICON MODEL HOLDOUT [HOLDOUT...]");
        try (InputStream words = Files.newInputStream(Paths.get(args[0]));
             InputStream model = Files.newInputStream(Paths.get(args[1]))) {
            evaluate(WordLexicon.read(words), WordMarkov.read(model), Arrays.copyOfRange(args, 2, args.length), System.out);
        }
    }

    static void evaluate(WordLexicon lexicon, WordMarkov model, String[] files, PrintStream out) throws IOException {
        WordPredictionBenchmark pooled = new WordPredictionBenchmark(lexicon, model);
        for (String file : files) {
            WordPredictionBenchmark sample = new WordPredictionBenchmark(lexicon, model);
            try (BufferedReader reader = Files.newBufferedReader(Paths.get(file), StandardCharsets.UTF_8)) {
                String line;
                while ((line = reader.readLine()) != null) WordSequences.each(line, sample::sequence);
            }
            sample.report(out, Paths.get(file).getFileName().toString());
            pooled.next.add(sample.next);
            pooled.partial.add(sample.partial);
        }
        pooled.report(out, "Pooled");
    }

    private void sequence(List<String> words) {
        for (int i = 1; i < words.size(); i++) {
            if (transitions++ % SAMPLE_INTERVAL != 0) continue;
            String previous = String.join(" ", words.subList(Math.max(0, i - CONTEXT_WORDS), i)) + " ";
            String target = words.get(i);
            compare(next, previous, target);
            if (target.length() > PREFIX_LENGTH) compare(partial, previous + target.substring(0, PREFIX_LENGTH), target);
        }
    }

    private void compare(Comparison counts, String text, String target) {
        counts.baseline.record(baseline.suggestions(text), target);
        counts.contextual.record(contextual.suggestions(text), target);
    }

    private void report(PrintStream out, String label) {
        next.print(out, label + " next word");
        partial.print(out, label + " after two letters");
    }

    private static final class Comparison {
        final Accuracy baseline = new Accuracy();
        final Accuracy contextual = new Accuracy();

        void add(Comparison other) {
            baseline.add(other.baseline);
            contextual.add(other.contextual);
        }

        void print(PrintStream out, String label) {
            out.printf(Locale.ROOT, "%s (%d) center / any slot, baseline %s, Markov %s%n",
                    label, baseline.count, baseline.rates(), contextual.rates());
        }
    }

    private static final class Accuracy {
        int count;
        int center;
        int any;

        void record(String[] slots, String target) {
            count++;
            if (target.equalsIgnoreCase(slots[CENTER])) center++;
            for (String slot : slots) {
                if (target.equalsIgnoreCase(slot)) {
                    any++;
                    return;
                }
            }
        }

        void add(Accuracy other) {
            count += other.count;
            center += other.center;
            any += other.any;
        }

        String rates() {
            return count == 0 ? "n/a" : String.format(Locale.ROOT, "%.2f%% / %.2f%%",
                    100.0 * center / count, 100.0 * any / count);
        }
    }
}
