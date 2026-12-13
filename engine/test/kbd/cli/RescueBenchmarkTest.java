package kbd.cli;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import kbd.spatial.KeyLayout;
import kbd.words.RescueCases;
import kbd.words.RescueCases.Kind;
import kbd.words.WordLexicon;

public final class RescueBenchmarkTest {
    public static void main(String[] args) throws IOException {
        WordLexicon words = fixture();
        casesHaveExpectedEdits(words);
        cliReportsSameCases(words);
    }

    private static WordLexicon fixture() {
        Map<String, Integer> counts = new HashMap<>();
        counts.put("information", 300);
        counts.put("through", 101);
        counts.put("towards", 200);
        counts.put("elevator", 400);
        counts.put("sharpness", 100);
        counts.put("quiz", 200);
        counts.put("extravagantly", 200);
        return WordLexicon.fromCounts(counts);
    }

    private static void casesHaveExpectedEdits(WordLexicon words) {
        EnumMap<Kind, Integer> seen = new EnumMap<>(Kind.class);
        RescueCases.each(words, 1, (kind, intended, typed) -> {
            seen.merge(kind, 1, Integer::sum);
            check(intended.length() >= 7 && intended.length() <= 12, "Unexpected sample length");
            switch (kind) {
                case UNTOUCHED_UNKNOWN:
                    check(intended.equals(typed), "A control was edited");
                    check(words.frequency(intended) == 0, "Control exists in the dictionary");
                    break;
                case DELETION_AND_NEIGHBOR:
                    check(words.frequency(intended) > 100 && oneDeletionAndSubstitution(intended, typed),
                            "Deletion case has incorrect geometry or source");
                    break;
                case FOUR_NEIGHBORS:
                case FIVE_NEIGHBORS:
                    check(intended.length() >= 10 && substitutions(intended, typed)
                            == (kind == Kind.FOUR_NEIGHBORS ? 4 : 5), "Wrong long-word example");
                    break;
                case TWO_NEIGHBORS:
                case THREE_NEIGHBORS:
                    int expected = kind == Kind.TWO_NEIGHBORS ? 2 : 3;
                    check(words.frequency(intended) > 100 && substitutions(intended, typed) == expected,
                            "Substitution case has incorrect geometry or source");
                    break;
                default:
                    throw new AssertionError(kind);
            }
        });
        for (Kind kind : Kind.values()) {
            int expected = expectedCases(kind);
            check(seen.get(kind) == expected, "Incorrect case count for " + kind);
        }
    }

    private static int expectedCases(Kind kind) {
        if (kind == Kind.FOUR_NEIGHBORS || kind == Kind.FIVE_NEIGHBORS) return 1;
        return kind == Kind.UNTOUCHED_UNKNOWN ? 6 : 3;
    }

    private static boolean oneDeletionAndSubstitution(String intended, String typed) {
        for (int cut = 0; cut < intended.length(); cut++) {
            if (substitutions(intended.substring(0, cut) + intended.substring(cut + 1), typed) == 1) return true;
        }
        return false;
    }

    private static int substitutions(String intended, String typed) {
        if (intended.length() != typed.length()) return -1;
        int changes = 0;
        for (int index = 0; index < intended.length(); index++) {
            if (intended.charAt(index) == typed.charAt(index)) continue;
            KeyLayout.Key correct = letter(intended.charAt(index));
            KeyLayout.Key wrong = letter(typed.charAt(index));
            if (Math.abs(correct.centerX() - wrong.centerX()) > 1
                    || Math.abs(correct.top - wrong.top) > 1) return -1;
            changes++;
        }
        return changes;
    }

    private static KeyLayout.Key letter(char lower) {
        return KeyLayout.key(String.valueOf(Character.toUpperCase(lower)));
    }

    private static void cliReportsSameCases(WordLexicon words) throws IOException {
        Path file = Files.createTempFile("rescue-test-", ".kwd");
        try {
            try (OutputStream output = Files.newOutputStream(file)) {
                words.write(output);
            }
            String[] arguments = {file.toString(), "1"};
            String first = run(arguments);
            check(first.equals(run(arguments)), "Benchmark reports differ between runs");
            check(first.contains("3 lexicon words (frequency > 100), 6 untouched"), "Missing sample sizes");
            for (Kind kind : Kind.values()) {
                int expected = expectedCases(kind);
                check(first.contains(kind.label + ": " + expected + " cases"), "Missing row for " + kind);
            }
            check(first.contains("incorrect changes"), "Missing wrong Space-edit metric");
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static String run(String[] args) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        try (PrintStream text = new PrintStream(output, true, "UTF-8");
             PrintStream failures = new PrintStream(error, true, "UTF-8")) {
            check(RescueBenchmark.run(args, text, failures) == 0, error.toString("UTF-8"));
        }
        return output.toString("UTF-8");
    }

    private static void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}
