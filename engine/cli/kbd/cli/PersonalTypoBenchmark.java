package kbd.cli;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Locale;
import kbd.words.Edit;
import kbd.words.Editor;
import kbd.words.Predictor;
import kbd.words.WordLexicon;
import kbd.words.WordMarkov;

/** Replays synthetic repeat errors with identical ordinary training in both conditions. */
public final class PersonalTypoBenchmark {
    private static final String APP = "example.typing";
    private static final int CENTRE = 1;
    private static final int DEMONSTRATIONS = 3;
    private static final String[] TARGETS = {
        "ambient", "account", "already", "local", "tomorrow", "kitchen", "message", "family",
        "holiday", "breakfast", "station", "meeting", "shopping", "evening", "lovely", "whipped",
        "compiler", "kernel", "syscall", "driver", "firmware", "terminal", "mutex", "thread"
    };

    private static final String[] PROJECT_NAMES = {
        "quorvite", "velnora", "brintalo", "mavixor", "rendulo", "tavrix", "deltavo", "zorplin"
    };

    private PersonalTypoBenchmark() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 2) throw new IllegalArgumentException("Expected a .kwd lexicon and .kwm model");
        Predictor model = new Predictor();
        try (InputStream words = Files.newInputStream(Paths.get(args[0]));
             InputStream markov = Files.newInputStream(Paths.get(args[1]))) {
            model.setLanguageTools(null, WordLexicon.read(words), WordMarkov.read(markov));
        }
        compare(model, "Everyday and technical", TARGETS);
        compare(model, "Invented project names", PROJECT_NAMES);
    }

    private static void compare(Predictor model, String group, String[] targets) {
        model.clearTypos();
        model.setPersonalTypos(false);
        for (String target : targets) {
            for (String error : errors(target)) {
                for (int n = 0; n < DEMONSTRATIONS; n++) demonstrate(model, error, target);
            }
        }
        System.out.println(group + " pairs captured " + model.typoCount());
        for (boolean enabled : new boolean[]{false, true}) {
            model.setPersonalTypos(enabled);
            int cases = 0;
            int hits = 0;
            int changedControls = 0;
            for (String target : targets) {
                for (String error : errors(target)) {
                    cases++;
                    if (centre(model, error).equals(target)) hits++;
                }
                if (!centre(model, target).equals(target)) changedControls++;
            }
            System.out.printf(Locale.ROOT, "Rules %s, centre hits %d/%d, changed clean spellings %d/%d%n",
                    enabled ? "on" : "off", hits, cases, changedControls, targets.length);
        }
    }

    private static String[] errors(String word) {
        int middle = word.length() / 2;
        while (word.charAt(middle) == word.charAt(middle + 1)) middle--;
        String head = word.substring(0, middle);
        String tail = word.substring(middle + 1);
        char letter = word.charAt(middle);
        return new String[]{head + tail, head + letter + letter + tail,
                head + tail.charAt(0) + letter + tail.substring(1)};
    }

    private static void demonstrate(Predictor model, String error, String target) {
        Editor editor = new Editor(model, APP, false, true);
        editor.setAutoCorrect(false);
        editor.setLearnTypos(true);
        type(editor, error);
        Edit removal = editor.deleteWord(error);
        editor.confirmEdit(removal);
        editor.finishDelete();
        // Starting another word confirms the pending ordinary vocabulary lesson in both conditions.
        type(editor, target + " x");
    }

    private static void type(Editor editor, String text) {
        for (int index = 0; index < text.length(); index++) {
            editor.confirmEdit(editor.type(text.substring(0, index), text.substring(index, index + 1)));
        }
    }

    private static String centre(Predictor model, String word) {
        return Editor.withPersonalHistory(model, APP).suggestions(word)[CENTRE];
    }
}
