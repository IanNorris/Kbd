package kbd.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import kbd.words.Editor;
import kbd.words.Predictor;
import kbd.words.WordLexicon;
import kbd.words.WordMarkov;

/** Compares stock and personalized offers on held-out submitted messages. */
public final class PersonalBenchmark {
    private static final String APP_ID = "benchmark";
    private static final String SPACE = " ";

    private PersonalBenchmark() {}

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) System.exit(status);
    }

    static int run(String[] args, PrintStream output, PrintStream errors) {
        if (args.length != 4) {
            errors.println("Usage: kbd.cli.PersonalBenchmark LEXICON MODEL TRAIN.txt TEST.txt");
            return 2;
        }
        try (InputStream words = Files.newInputStream(Paths.get(args[0]));
             InputStream model = Files.newInputStream(Paths.get(args[1]));
             BufferedReader train = Files.newBufferedReader(Paths.get(args[2]), StandardCharsets.UTF_8);
             BufferedReader test = Files.newBufferedReader(Paths.get(args[3]), StandardCharsets.UTF_8)) {
            evaluate(WordLexicon.read(words), WordMarkov.read(model), train, test, output);
            return 0;
        } catch (IOException | RuntimeException failure) {
            // Exceptions may include input paths or text.
            errors.println("Personal benchmark failed. Check the stock model files and UTF-8 message inputs.");
            return 1;
        }
    }

    private static void evaluate(WordLexicon lexicon, WordMarkov model, BufferedReader train,
                                 BufferedReader test, PrintStream output) throws IOException {
        Predictor predictor = new Predictor();
        predictor.setLanguageTools(null, lexicon, model);
        Editor trainer = new Editor(predictor, APP_ID, false, true);
        trainer.setAutoCorrect(false);
        String message;
        while ((message = train.readLine()) != null) learn(trainer, message);

        // KeystrokeBenchmark only asks for offers, so the learned counts are frozen.
        KeystrokeBenchmark stock = new KeystrokeBenchmark(predictor, APP_ID, false);
        KeystrokeBenchmark personal = new KeystrokeBenchmark(predictor, APP_ID, true);
        while ((message = test.readLine()) != null) {
            stock.observe(message);
            personal.observe(message);
        }
        stock.report(output, "Stock");
        personal.report(output, "Personalized");
    }

    private static void learn(Editor editor, String message) {
        editor.reset();
        int start = 0;
        int space;
        while ((space = message.indexOf(SPACE, start)) >= 0) {
            typeRun(editor, message, start, space);
            editor.type(context(message, space), SPACE);
            start = space + 1;
        }
        typeRun(editor, message, start, message.length());
        String before = context(message, message.length());
        // A submitted line may end without a space. Stage its final word and confirm it.
        editor.type(before, SPACE);
        editor.type(before + SPACE, "\n");
    }

    private static void typeRun(Editor editor, String message, int start, int end) {
        if (start < end) editor.type(context(message, start), message.substring(start, end));
    }

    private static String context(String message, int end) {
        return message.substring(Math.max(0, end - Editor.CONTEXT_LIMIT), end);
    }
}
