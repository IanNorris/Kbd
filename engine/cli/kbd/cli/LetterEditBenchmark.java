package kbd.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.TreeSet;
import kbd.words.Edit;
import kbd.words.Editor;
import kbd.words.Predictor;
import kbd.words.WordLexicon;

/** Exercises the shipped word editor on repeatable single-letter errors. */
public final class LetterEditBenchmark {
    private static final int MIN_LENGTH = 5;
    private static final int MAX_LENGTH = 12;
    private static final int MIN_FREQUENCY = 20;
    private static final int WORDS_PER_LENGTH = 64;
    private static final int UNKNOWN_PER_LENGTH = 32;
    private static final int CENTER = 1;
    private static final int ALPHABET_SIZE = 26;
    private static final int USAGE_ERROR = 2;
    private static final int READ_ERROR = 1;
    private static final long HASH_SEED = 0xcbf29ce484222325L;
    private static final long HASH_MULTIPLIER = 0x100000001b3L;
    private static final Comparator<SampleWord> SAMPLE_ORDER =
            Comparator.comparingLong((SampleWord word) -> word.rank).thenComparing(word -> word.text);

    private LetterEditBenchmark() {}

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) System.exit(status);
    }

    static int run(String[] args, PrintStream output, PrintStream error) {
        if (args.length < 2) {
            error.println("Usage: kbd.cli.LetterEditBenchmark LEXICON.kwd HOLDOUT1 [HOLDOUT2...]");
            return USAGE_ERROR;
        }
        try {
            WordLexicon lexicon;
            try (InputStream stream = Files.newInputStream(Paths.get(args[0]))) {
                lexicon = WordLexicon.read(stream);
            }
            Sample sample = new Sample(lexicon);
            for (int index = 1; index < args.length; index++) sample.read(Paths.get(args[index]));
            evaluate(sample, output);
            return 0;
        } catch (IOException | IllegalArgumentException | SecurityException failure) {
            error.println("Could not benchmark letter edits: " + failure.getMessage());
            return READ_ERROR;
        }
    }

    private static void evaluate(Sample sample, PrintStream output) {
        Predictor predictor = new Predictor();
        predictor.setLanguageTools(null, sample.lexicon);
        Editor editor = new Editor(predictor, "letter-edit-benchmark", false, false);
        Counts omission = new Counts();
        Counts insertion = new Counts();
        Counts doubling = new Counts();
        Counts untouched = new Counts();
        Counts first = new Counts();
        Counts interior = new Counts();
        Counts last = new Counts();
        int knownWords = 0;
        int unknownWords = 0;
        for (int length = 0; length < sample.known.size(); length++) {
            for (SampleWord word : sample.known.get(length)) {
                knownWords++;
                Random random = new Random(word.rank);
                int end = word.text.length() - 1;
                int middle = 1 + random.nextInt(end - 1);
                simulate(editor, sample.lexicon, word.text, 0, 0, random, first, omission, insertion, doubling);
                simulate(editor, sample.lexicon, word.text, middle, middle, random, interior, omission, insertion, doubling);
                simulate(editor, sample.lexicon, word.text, end, end + 1, random, last, omission, insertion, doubling);
            }
            for (SampleWord word : sample.unknown.get(length)) {
                unknownWords++;
                untouched.record(runCase(editor, sample.lexicon, word.text, word.text));
            }
        }
        output.printf(Locale.ROOT,
                "Sample: %d distinct lexicon words (frequency >= %d), %d untouched out-of-lexicon words, lengths %d–%d.%n",
                knownWords, MIN_FREQUENCY, unknownWords, MIN_LENGTH, MAX_LENGTH);
        output.println("Top 1 is the center slot. Top 3 is any slot. Matches are exact.");
        output.println("Each edit includes first, interior and last positions. Extra letters exclude adjacent duplicates.");
        output.println("Already valid means the input is present in the supplied lexicon.");
        omission.print(output, "Omission");
        insertion.print(output, "Extra insertion");
        doubling.print(output, "Doubling");
        first.print(output, "First position");
        interior.print(output, "Interior position");
        last.print(output, "Last position");
        untouched.print(output, "Untouched out-of-lexicon");
    }

    private static void simulate(Editor editor, WordLexicon lexicon, String intended, int letter, int gap,
                                 Random random, Counts position, Counts omission, Counts insertion,
                                 Counts doubling) {
        LetterCase missing = runCase(editor, lexicon, intended,
                intended.substring(0, letter) + intended.substring(letter + 1));
        omission.record(missing);
        position.record(missing);

        LetterCase extra = runCase(editor, lexicon, intended,
                insert(intended, gap, extraLetter(intended, gap, random)));
        insertion.record(extra);
        position.record(extra);

        LetterCase doubled = runCase(editor, lexicon, intended,
                insert(intended, letter, intended.charAt(letter)));
        doubling.record(doubled);
        position.record(doubled);
    }

    private static char extraLetter(String word, int gap, Random random) {
        char previous = gap == 0 ? '\0' : word.charAt(gap - 1);
        char next = gap == word.length() ? '\0' : word.charAt(gap);
        char extra;
        do {
            extra = (char) ('a' + random.nextInt(ALPHABET_SIZE));
        } while (extra == previous || extra == next);
        return extra;
    }

    private static String insert(String word, int gap, char letter) {
        return word.substring(0, gap) + letter + word.substring(gap);
    }

    private static LetterCase runCase(Editor editor, WordLexicon lexicon, String intended, String typed) {
        editor.reset();
        String before = apply("", editor.type("", typed));
        String[] slots = editor.suggestions(before);
        boolean top1 = intended.equals(slots[CENTER]);
        boolean top3 = false;
        for (String slot : slots) top3 |= intended.equals(slot);
        String after = apply(before, editor.type(before, " "));
        boolean changed = !after.equals(before + " ");
        return new LetterCase(top1, top3, changed, after.equals(intended + " "), lexicon.frequency(typed) > 0);
    }

    private static String apply(String before, Edit edit) {
        return before.substring(0, before.length() - edit.remove) + edit.insert;
    }

    private static long rank(String word) {
        long hash = HASH_SEED;
        for (int index = 0; index < word.length(); index++) hash = (hash ^ word.charAt(index)) * HASH_MULTIPLIER;
        // Use a stable ordering that does not favor the first document or repeated holdout tokens.
        return hash ^ (hash >>> 32);
    }

    private static final class Sample {
        final WordLexicon lexicon;
        final List<TreeSet<SampleWord>> known = buckets();
        final List<TreeSet<SampleWord>> unknown = buckets();

        Sample(WordLexicon lexicon) {
            this.lexicon = lexicon;
        }

        void read(Path path) throws IOException {
            try (BufferedReader input = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                String line;
                while ((line = input.readLine()) != null) EnglishTokens.each(line, this::observe);
            }
        }

        private void observe(String text, int start, int end) {
            int length = end - start;
            if (length < MIN_LENGTH || length > MAX_LENGTH) return;
            String word = text.substring(start, end).toLowerCase(Locale.ROOT);
            int frequency = lexicon.frequency(word);
            int bucket = length - MIN_LENGTH;
            if (frequency >= MIN_FREQUENCY) retain(known.get(bucket), WORDS_PER_LENGTH, word);
            else if (frequency == 0) retain(unknown.get(bucket), UNKNOWN_PER_LENGTH, word);
        }

        private static List<TreeSet<SampleWord>> buckets() {
            List<TreeSet<SampleWord>> result = new ArrayList<>();
            for (int length = MIN_LENGTH; length <= MAX_LENGTH; length++) result.add(new TreeSet<>(SAMPLE_ORDER));
            return result;
        }

        private static void retain(TreeSet<SampleWord> bucket, int limit, String text) {
            SampleWord word = new SampleWord(text);
            if (bucket.size() < limit || SAMPLE_ORDER.compare(word, bucket.last()) < 0) {
                bucket.add(word);
                if (bucket.size() > limit) bucket.pollLast();
            }
        }
    }

    private static final class SampleWord {
        final String text;
        final long rank;

        SampleWord(String text) {
            this.text = text;
            rank = rank(text);
        }
    }

    private static final class LetterCase {
        final boolean top1;
        final boolean top3;
        final boolean changed;
        final boolean correct;
        final boolean known;

        LetterCase(boolean top1, boolean top3, boolean changed, boolean correct, boolean known) {
            this.top1 = top1;
            this.top3 = top3;
            this.changed = changed;
            this.correct = correct;
            this.known = known;
        }
    }

    private static final class Counts {
        int cases;
        int top1;
        int top3;
        int correctChanges;
        int incorrectChanges;
        int known;

        void record(LetterCase result) {
            cases++;
            if (result.top1) top1++;
            if (result.top3) top3++;
            if (result.known) known++;
            if (result.changed && result.correct) correctChanges++;
            if (result.changed && !result.correct) incorrectChanges++;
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
