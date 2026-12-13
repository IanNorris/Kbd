package kbd.words;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

public final class PersonalDictionaryTest {
    private static final String APP = "example.chat";
    private static final int CENTER = 1;

    public static void main(String[] args) {
        explicitSpellings();
        portableHistory();
        rejectedPairs();
        forgetting();
        capacities();
    }

    private static void explicitSpellings() {
        Predictor predictor = new Predictor();
        for (String word : Arrays.asList("Kbd", "Khione", "iOS", "GetWithIt", "D’Arcy", "teh", "dont")) {
            assert predictor.addWord(word) : word;
            assert !predictor.addWord(word) : word;
        }
        assert predictor.addWord("D'Arcy");
        assert predictor.renameWord("d’arcy", "D’Arcy");
        assert !predictor.renameWord("D’Arcy", "iOS");
        assert predictor.renameWord("khione", "KhioneMoon");
        assert !predictor.savedWords().contains("Khione");
        for (String invalid : Arrays.asList(null, "", "too long here", "hello@example.org", "https://example.org",
                "my_token", "a2", "’end", "end'", "word\tshard", "abcdefghijklmnopqrstuvwxyzabcdefg")) {
            assert !Predictor.isPersonalWord(invalid) : invalid;
            assert !predictor.addWord(invalid) : invalid;
        }
        assert completion(predictor, "kb", "Kbd");
        assert completion(predictor, "khion", "KhioneMoon");
        assert completion(predictor, "iO", "iOS");
        assert completion(predictor, "GetW", "GetWithIt");
        assert completion(predictor, "d'ar", "D’Arcy");
        assert predictor.isKnownWord("getwithit", true);
        assert !predictor.isKnownWord("getwithit", false);
        assert !Arrays.asList(offers(predictor, "GetW", false).slots).contains("GetWithIt");
        assert offers(predictor, "teh", true).slots[CENTER].equals("teh");
        assert offers(predictor, "dont", true).slots[CENTER].equals("dont");
        assert offers(predictor, "ios", true).slots[CENTER].equals("ios");
        assert !offers(predictor, "teh", true).repair.automatic;
        assert offers(predictor, "teh", false).repair.automatic;
        assert predictor.addWord("meetAt");
        assert predictor.boundaryRepair(APP, true, "", "meetat", -1, false).isEmpty();
        assert predictor.boundaryRepair(APP, false, "", "meetat", -1, false).equals("meet at");
    }

    private static void portableHistory() {
        String legacy = "kbd-words-1\n\t\tZXhhbXBsZQ==\t1\n";
        Predictor predictor = Predictor.decode(legacy);
        assert predictor.encode().equals(legacy);
        assert predictor.learnedWords().equals(Collections.singletonList("example"));
        predictor.addWord("GetWithIt");
        predictor.addWord("D’Arcy");
        predictor.learn(APP, Collections.emptyList(), "GETWITHIT");
        predictor.learn(APP, Collections.emptyList(), "Forest");
        predictor.learn(APP, Collections.emptyList(), "forest");
        predictor.learn(APP, Collections.emptyList(), "forest");
        predictor.reject("Teh", "The");
        String encoded = predictor.encode();
        Predictor restored = Predictor.decode(encoded);
        assert restored.encode().equals(encoded);
        assert restored.savedWords().equals(Arrays.asList("D’Arcy", "GetWithIt"));
        assert restored.learnedWords().equals(Arrays.asList("example", "forest"));
        assert restored.rejectionCount() == 1;
        assert offers(restored, "teh", true).repair.automatic;
        restored.reject("teh", "the");
        assert !offers(restored, "teh", true).repair.automatic;
        assert Predictor.decode(restored.encode()).encode().equals(restored.encode());

        String invalidCount = "!reject\tdGVo\tdGhl\t3\n";
        String invalidWord = "!word\t\tZXhhbXBsZUB4\t1\n";
        assert Predictor.decode(encoded + invalidCount + invalidWord).encode().equals(encoded);
    }

    private static void rejectedPairs() {
        Predictor predictor = new Predictor();
        predictor.addWord("Khione");
        predictor.learn(APP, Collections.emptyList(), "coast");
        predictor.reject("teh", "ten");
        predictor.reject("Teh", "Ten");
        assert offers(predictor, "teh", true).repair.automatic;

        predictor.reject("Teh", "the");
        assert predictor.rejectionCount() == 2;
        assert offers(predictor, "teh", true).repair.automatic;
        predictor.reject("teh", "The");
        Suggestions demoted = offers(predictor, "teh", true);
        assert demoted.slots[CENTER].equals("teh");
        assert demoted.slots[0].equals("the");
        assert !demoted.repair.automatic;
        assert offers(predictor, "teh", false).repair.automatic;
        assert offers(predictor, "teh", false).slots[CENTER].equals("the");

        predictor.reject("dont", "Don’t");
        predictor.reject("Dont", "don't");
        assert offers(predictor, "dont", true).slots[CENTER].equals("dont");
        assert offers(predictor, "dont", true).slots[0].equals("don't");
        for (String invalid : Arrays.asList(null, "", "teh the", "example.test", "t3h", "TEH", "tEh", "t_eh", "the")) {
            predictor.reject(invalid, "the");
            predictor.reject("the", invalid);
        }
        assert predictor.rejectionCount() == 3;
        predictor.clearRejections();
        assert predictor.rejectionCount() == 0;
        assert offers(predictor, "teh", true).repair.automatic;
        assert predictor.savedWords().equals(Collections.singletonList("Khione"));
        assert predictor.learnedWords().equals(Collections.singletonList("coast"));
    }

    private static void forgetting() {
        Predictor predictor = new Predictor();
        predictor.addWord("Khione");
        predictor.learn(APP, Collections.emptyList(), "Khione");
        predictor.learn("example.notes", WordText.context("where is"), "KHIONE");
        predictor.learn(APP, WordText.context("Khione tracks"), "footsteps");
        predictor.learn("example.notes", WordText.context("where Khione"), "now");
        predictor.learn(APP, WordText.context("where"), "next");
        predictor.reject("khione", "shine");
        predictor.reject("shine", "Khione");
        predictor.reject("teh", "the");
        assert predictor.forgetWord("kHiOnE");
        assert !predictor.forgetWord("khione");
        assert predictor.savedWords().isEmpty();
        assert predictor.rejectionCount() == 1;
        assert predictor.learnedWords().equals(Arrays.asList("footsteps", "next", "now"));
        assert !completion(predictor, "khion", "Khione");
        assert !predictor.isKnownWord("Khione", true);

        String encoded = predictor.encode();
        for (String line : encoded.split("\n")) {
            String[] fields = line.split("\t", -1);
            if (fields.length != 4) continue;
            for (int index = 1; index <= 2; index++) {
                String decoded = new String(Base64.getDecoder().decode(fields[index]), StandardCharsets.UTF_8);
                assert !WordText.fold(decoded).contains("khione") : decoded;
            }
        }
        assert Predictor.decode(encoded).encode().equals(encoded);
        assert predictor.forgetWord("THE");
        assert predictor.rejectionCount() == 0;

        LanguageModel capacity = new LanguageModel(2);
        capacity.set("khione", "one", 1);
        capacity.set("sea", "two", 1);
        capacity.forget("khione");
        capacity.set("sky", "three", 1);
        assert capacity.terms("sea").get("two") == 1;
        assert capacity.terms("sky").get("three") == 1;
    }

    private static void capacities() {
        Predictor predictor = new Predictor();
        int wordBudget = 512;
        int pairBudget = 512;
        for (int index = 0; index < wordBudget; index++) assert predictor.addWord(example(index));
        assert !predictor.addWord(example(wordBudget));
        assert predictor.renameWord(example(0), "D’Arcy");
        assert predictor.savedWords().size() == wordBudget;
        for (int index = 0; index <= pairBudget; index++) predictor.reject(example(index), "example");
        assert predictor.rejectionCount() == pairBudget;
        assert !predictor.forgetWord(example(0));
        assert predictor.forgetWord(example(pairBudget));
        assert predictor.rejectionCount() == pairBudget - 1;
        assert Predictor.decode(predictor.encode()).encode().equals(predictor.encode());
    }

    private static String example(int index) {
        return "example" + (char) ('a' + index / 26) + (char) ('a' + index % 26);
    }

    private static boolean completion(Predictor predictor, String prefix, String full) {
        List<String> slots = Arrays.asList(offers(predictor, prefix, true).slots);
        return slots.contains(full);
    }

    private static Suggestions offers(Predictor predictor, String prefix, boolean personal) {
        return predictor.suggestions(APP, personal, "", prefix, new TouchWord(), false);
    }
}
