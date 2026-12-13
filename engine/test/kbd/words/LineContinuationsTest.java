package kbd.words;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;

public final class LineContinuationsTest {
    private static final String APP = "example.chat";
    private static final String PROMPT = "Cheers,";
    private static final String SIGN_OFF = "Ava";

    public static void main(String[] args) {
        confidence();
        eligibility();
        canonicalHistory();
        boundedHistory();
        forgetting();
    }

    private static void confidence() {
        Predictor predictor = new Predictor();
        repeat(predictor, 2, APP, "  " + PROMPT + "  ", "  " + SIGN_OFF + "  ");
        assert predictor.lineContinuation(APP, PROMPT).isEmpty();
        repeat(predictor, 1, APP, PROMPT, SIGN_OFF);
        assert predictor.lineContinuation(APP, " " + PROMPT + " ").equals(SIGN_OFF);
        assert predictor.lineContinuation(APP, "cheers,").isEmpty();
        assert predictor.lineContinuation(APP, "Cheers").isEmpty();
        assert predictor.lineContinuation("example.mail", PROMPT).isEmpty();
        repeat(predictor, 3, "example.mail", PROMPT, "Élodie");
        assert predictor.lineContinuation("example.mail", PROMPT).equals("Élodie");

        repeat(predictor, 1, APP, PROMPT, "ava");
        assert predictor.lineContinuation(APP, PROMPT).isEmpty();
        repeat(predictor, 5, APP, PROMPT, SIGN_OFF);
        assert predictor.lineContinuation(APP, PROMPT).isEmpty();
        repeat(predictor, 1, APP, PROMPT, SIGN_OFF);
        assert predictor.lineContinuation(APP, PROMPT).equals(SIGN_OFF);
    }

    private static void eligibility() {
        Predictor predictor = new Predictor();
        for (String valid : new String[] {PROMPT, "Cordialement,", "À très bientôt!", "D’Arcy O'Neill",
                "Mary-Jane de la Cruz", "Ame\u0301lie", letters(48)}) {
            assert LineContinuations.eligible(valid) : valid;
        }
        for (String invalid : new String[] {null, "", "Some  words", "One\tline", "First\nSecond", "One\u2028line",
                "Dear Ava, hello", "Ava 2", "ava@example.com", "www.example.com", "https://example.com",
                "@ava", "#ava", "Ada_Example", "(Ada)", "Ava😀", "-Ava", "Ava'", "Ava--Marie", "one two three four five",
                letters(49)}) {
            assert !LineContinuations.eligible(invalid) : invalid;
            assert !predictor.observeLines(APP, PROMPT, invalid) : invalid;
            assert !predictor.observeLines(APP, invalid, SIGN_OFF) : invalid;
        }
        assert !predictor.observeLines(null, PROMPT, SIGN_OFF);
        assert !predictor.observeLines("", PROMPT, SIGN_OFF);
        assert predictor.lineContinuation(null, PROMPT).isEmpty();
        assert predictor.lineContinuation(APP, null).isEmpty();
        assert predictor.encode().equals("kbd-words-1\n");
    }

    private static void canonicalHistory() {
        String legacy = "kbd-words-1\n\t\tZXhhbXBsZQ==\t1\n";
        Predictor predictor = Predictor.decode(legacy);
        assert predictor.encode().equals(legacy);
        repeat(predictor, 1, APP, PROMPT, "Élodie");
        repeat(predictor, 3, APP, PROMPT, SIGN_OFF);
        repeat(predictor, 2, APP, "Best wishes,", "Ava-Marie");
        String encoded = predictor.encode();
        assert encoded.startsWith(legacy);
        assert !encoded.contains(APP) && !encoded.contains(PROMPT);
        assert !encoded.contains(base64(APP)) && !encoded.contains(base64(PROMPT));
        Predictor restored = Predictor.decode(encoded);
        assert restored.encode().equals(encoded);
        assert restored.lineContinuation(APP, PROMPT).isEmpty();
        repeat(restored, 6, APP, PROMPT, SIGN_OFF);
        assert restored.lineContinuation(APP, PROMPT).equals(SIGN_OFF);
        assert restored.lineContinuation(APP, "Best wishes,").isEmpty();
        repeat(restored, 1, APP, "Best wishes,", "Ava-Marie");
        assert restored.lineContinuation(APP, "Best wishes,").equals("Ava-Marie");

        String key = encoded.split("\n")[2].split("\t")[1];
        String invalid = row("notakey", "Andrea", "3", "3") + row(key, "Andrea", "3", "4")
                + row(key, "Élodie", "1", "4") + row(key, "New choice", "1", "5")
                + row(key, "@ Andrea", "3", "3") + row(key, "Andrea", "4", "3")
                + row(key, "Andrea", "0", "3") + row(key, "Andrea", "2147483648", "3")
                + "!line\t" + key + "\t#\t3\t3\n";
        assert Predictor.decode(encoded + invalid).encode().equals(encoded);
    }

    private static void boundedHistory() {
        Predictor predictor = new Predictor();
        repeat(predictor, 3, APP, PROMPT, SIGN_OFF);
        for (int index = 0; index < 200; index++) {
            repeat(predictor, 1, APP, "From " + name(index), SIGN_OFF);
        }
        assert predictor.lineContinuation(APP, PROMPT).equals(SIGN_OFF);
        assert predictor.encode().split("\n").length == 18;

        for (int index = 0; index < 8; index++) repeat(predictor, 1, APP, PROMPT, name(index));
        repeat(predictor, 30, APP, PROMPT, SIGN_OFF);
        assert predictor.lineContinuation(APP, PROMPT).isEmpty();
        String encoded = predictor.encode();
        assert encoded.split("\n").length == 21;
        predictor = Predictor.decode(encoded);
        assert predictor.encode().equals(encoded);
        assert predictor.lineContinuation(APP, PROMPT).isEmpty();
        repeat(predictor, 39, APP, PROMPT, SIGN_OFF);
        assert predictor.lineContinuation(APP, PROMPT).equals(SIGN_OFF);

        for (int index = 0; index < 200; index++) repeat(predictor, 3, APP, "From " + name(index), SIGN_OFF);
        encoded = predictor.encode();
        assert encoded.split("\n").length <= 65;
        assert Predictor.decode(encoded).encode().equals(encoded);
        assert predictor.lineContinuation(APP, "From " + name(199)).equals(SIGN_OFF);
    }

    private static void forgetting() {
        Predictor predictor = new Predictor();
        predictor.learn(APP, Collections.emptyList(), "cove");
        repeat(predictor, 3, APP, PROMPT, "Ava-Marie!");
        repeat(predictor, 3, APP, "Sincerely,", "D’Arcy");
        assert predictor.forgetWord("marie");
        assert !predictor.forgetWord("Marie");
        assert predictor.lineContinuation(APP, PROMPT).isEmpty();
        assert predictor.lineContinuation(APP, "Sincerely,").equals("D’Arcy");
        predictor.clearLineContinuations();
        assert predictor.lineContinuation(APP, "Sincerely,").isEmpty();
        assert predictor.learnedWords().equals(Collections.singletonList("cove"));
        assert !predictor.encode().contains("!line");
    }

    private static void repeat(Predictor predictor, int count, String app, String prompt, String following) {
        for (int index = 0; index < count; index++) assert predictor.observeLines(app, prompt, following);
    }

    private static String row(String key, String following, String count, String total) {
        return "!line\t" + key + "\t" + base64(following) + "\t" + count + "\t" + total + "\n";
    }

    private static String base64(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String name(int index) {
        return "name" + (char) ('a' + index / 26) + (char) ('a' + index % 26);
    }

    private static String letters(int size) {
        return String.join("", Collections.nCopies(size, "a"));
    }
}
