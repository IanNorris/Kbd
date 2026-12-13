package kbd.cli;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import kbd.words.Edit;
import kbd.words.Editor;
import kbd.words.Predictor;
import kbd.words.RescueCases;
import kbd.words.RescueCases.Kind;
import kbd.words.WordLexicon;

/** Compares suggestions and Space edits without touch input, personal learning or sentence context. */
public final class RescueBenchmark {
    private static final int DEFAULT_PER_LENGTH = 64;
    private static final int CENTRE = 1;
    private static final int USAGE_ERROR = 2;
    private static final int READ_ERROR = 1;

    private RescueBenchmark() {}

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) System.exit(status);
    }

    static int run(String[] args, PrintStream output, PrintStream error) {
        if (args.length < 1 || args.length > 2) return usage(error);
        int perLength = DEFAULT_PER_LENGTH;
        if (args.length == 2) {
            try {
                perLength = Integer.parseInt(args[1]);
            } catch (NumberFormatException failure) {
                return usage(error);
            }
            if (perLength < 1 || perLength > RescueCases.MAX_PER_LENGTH) return usage(error);
        }

        try (InputStream input = Files.newInputStream(Paths.get(args[0]))) {
            evaluate(WordLexicon.read(input), perLength, output);
            return 0;
        } catch (IOException | IllegalArgumentException | SecurityException failure) {
            error.println("Could not benchmark typo rescue: " + failure.getMessage());
            return READ_ERROR;
        }
    }

    private static int usage(PrintStream error) {
        error.println("Usage: kbd.cli.RescueBenchmark LEXICON.kwd [WORDS_PER_LENGTH]");
        return USAGE_ERROR;
    }

    private static void evaluate(WordLexicon words, int perLength, PrintStream output) {
        Predictor predictor = new Predictor();
        predictor.setLanguageTools(null, words);
        Editor editor = new Editor(predictor, "rescue-benchmark", false, false);
        Map<Kind, Counts> summaries = new EnumMap<>(Kind.class);
        for (Kind kind : Kind.values()) summaries.put(kind, new Counts());
        RescueCases.each(words, perLength, (kind, intended, typed) ->
                summaries.get(kind).record(editor, words, intended, typed));

        output.printf(Locale.ROOT,
                "Sample: %d lexicon words (frequency > %d), %d untouched synthetic out-of-lexicon words, lengths %d–%d.%n",
                summaries.get(Kind.TWO_NEIGHBORS).cases, RescueCases.FREQUENCY_FLOOR,
                summaries.get(Kind.UNTOUCHED_UNKNOWN).cases, RescueCases.MIN_LENGTH, RescueCases.MAX_LENGTH);
        output.println("Top 1 is the center slot. Top 3 is any slot. Matches are exact.");
        output.println("Already valid means the input is present in the supplied lexicon.");
        for (Kind kind : Kind.values()) summaries.get(kind).print(output, kind.label);
    }

    private static String apply(String before, Edit edit) {
        return before.substring(0, before.length() - edit.remove) + edit.insert;
    }

    private static final class Counts {
        int cases;
        int top1;
        int top3;
        int correctChanges;
        int incorrectChanges;
        int known;

        void record(Editor editor, WordLexicon words, String intended, String typed) {
            editor.reset();
            String before = apply("", editor.type("", typed));
            String[] slots = editor.suggestions(before);
            if (intended.equals(slots[CENTRE])) top1++;
            for (String slot : slots) {
                if (intended.equals(slot)) {
                    top3++;
                    break;
                }
            }
            String after = apply(before, editor.type(before, " "));
            if (!after.equals(before + " ")) {
                if (after.equals(intended + " ")) correctChanges++;
                else incorrectChanges++;
            }
            if (words.frequency(typed) > 0) known++;
            cases++;
        }

        void print(PrintStream output, String label) {
            output.printf(Locale.ROOT,
                    "%s: %d cases, already valid %d, top 1 %s, top 3 %s; Space correct changes %s, incorrect changes %s, unchanged %d.%n",
                    label, cases, known, rate(top1), rate(top3), rate(correctChanges), rate(incorrectChanges),
                    cases - correctChanges - incorrectChanges);
        }

        private String rate(int count) {
            return cases == 0 ? count + "/" + cases
                    : String.format(Locale.ROOT, "%d/%d (%.1f%%)", count, cases, 100.0 * count / cases);
        }
    }
}
