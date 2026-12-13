package kbd.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kbd.words.Editor;
import kbd.words.Predictor;
import kbd.words.WordLexicon;
import kbd.words.WordMarkov;

/** Counts first exact offers before a word is complete. Input is one submitted message per line. */
public final class KeystrokeBenchmark {
    private static final int MAX_TYPED = 3;
    private static final int CENTER = 1;
    private static final Pattern WORD = Pattern.compile(
            "(?<![\\p{L}\\p{N}_'’@./-])[a-zA-Z]+(?:['’][a-zA-Z]+)*(?![\\p{L}\\p{N}_'’@/-]|\\.\\w)");
    private final Editor editor;
    private final Counts all = new Counts();
    private final Counts longer = new Counts();

    KeystrokeBenchmark(Predictor predictor) {
        this(predictor, "", false);
    }

    KeystrokeBenchmark(Predictor predictor, String appId, boolean personal) {
        editor = new Editor(predictor, appId, false, personal);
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
            total.all.add(sample.all);
            total.longer.add(sample.longer);
        }
        total.report(System.out, "Pooled");
    }

    void observe(String message) {
        Matcher matcher = WORD.matcher(message.replace('’', '\''));
        while (matcher.find()) {
            String target = matcher.group();
            if (target.length() > WordLexicon.MAX_WORD_LENGTH) continue;
            int firstCenter = -1;
            int firstAny = -1;
            for (int typed = 0; typed <= MAX_TYPED && typed < target.length(); typed++) {
                int end = matcher.start() + typed;
                String before = message.substring(Math.max(0, end - Editor.CONTEXT_LIMIT), end);
                String[] slots = editor.suggestions(before);
                if (firstAny < 0) {
                    for (String slot : slots) if (target.equalsIgnoreCase(slot)) firstAny = typed;
                }
                if (target.equalsIgnoreCase(slots[CENTER])) {
                    firstCenter = typed;
                    break;
                }
            }
            all.record(firstCenter, firstAny);
            if (target.length() > MAX_TYPED) longer.record(firstCenter, firstAny);
        }
    }

    void report(PrintStream output, String group) {
        all.print(output, group + " all");
        longer.print(output, group + " 4+");
    }

    private static final class Counts {
        int words;
        final int[] center = new int[MAX_TYPED + 1];
        final int[] any = new int[MAX_TYPED + 1];

        void record(int firstCenter, int firstAny) {
            words++;
            if (firstCenter >= 0) center[firstCenter]++;
            if (firstAny >= 0) any[firstAny]++;
        }

        void add(Counts other) {
            words += other.words;
            for (int i = 0; i <= MAX_TYPED; i++) {
                center[i] += other.center[i];
                any[i] += other.any[i];
            }
        }

        void print(PrintStream output, String label) {
            if (words == 0) return;
            int middle = 0;
            int shown = 0;
            for (int i = 0; i <= MAX_TYPED; i++) {
                middle += center[i];
                shown += any[i];
                output.printf(Locale.ROOT, "%s by %d, center %d/%d (%.1f%%), any %d/%d (%.1f%%)%n",
                        label, i, middle, words, 100.0 * middle / words, shown, words, 100.0 * shown / words);
            }
        }
    }
}
