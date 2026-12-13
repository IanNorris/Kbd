package kbd.words;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class DictionaryCompletionsTest {
    public static void main(String[] args) {
        WordLexicon words = sampleWords();
        completionOrder(words);
        prefixBoundaries(words);
        largeRange();
    }

    private static void completionOrder(WordLexicon words) {
        expect(words, "cat", 8, "catwalk", "cater", "catty", "cattle");
        expect(words, "cat", 2, "catwalk", "cater");
        expect(words, "ca", 4, "cat", "catwalk", "can", "car");
        expect(words, "c", 1, "cat");
        expect(words, "catwa", 1, "catwalk");
        expect(words, "z", 8, "zzz", "zzza");
        expect(words, "zz", 8, "zzz", "zzza");
        expect(words, "zzz", 8, "zzza");
    }

    private static void prefixBoundaries(WordLexicon words) {
        for (String invalid : new String[]{"", null, "CAT", "ca1", "café", "x", "catwalk"}) {
            expect(words, invalid, 8);
        }
        expect(words, "cat", 0);
        expect(words, "cat", -1);
        expect(WordLexicon.empty(), "c", 8);

        for (String present : new String[]{"", "c", "ca", "cat", "catwa", "catwalk", "z"}) {
            if (!words.hasPrefix(present)) throw new AssertionError("Missed prefix " + present);
        }
        for (String absent : new String[]{null, "CAT", "café", "catx", "zzy", "zzzz"}) {
            if (words.hasPrefix(absent)) throw new AssertionError("Accepted prefix " + absent);
        }
        if (WordLexicon.empty().hasPrefix("")) throw new AssertionError("Empty lexicon has no words");
    }

    private static void largeRange() {
        Map<String, Integer> counts = new HashMap<>();
        for (char middle = 'a'; middle <= 'z'; middle++) {
            for (char end = 'a'; end <= 'z'; end++) {
                counts.put("q" + middle + end, (middle - 'a' + 1) * (end - 'a' + 1) + 3);
            }
        }
        counts.put("apple", 800);
        counts.put("river", 900);

        WordLexicon words = WordLexicon.fromCounts(counts);
        expect(words, "q", 4, "qzz", "qyz", "qzy", "qyy");
        expect(words, "qy", 3, "qyz", "qyy", "qyx");
        expect(words, "r", Integer.MAX_VALUE, "river");
    }

    private static WordLexicon sampleWords() {
        Map<String, Integer> counts = new HashMap<>();
        counts.put("cat", 200);
        counts.put("catwalk", 100);
        counts.put("cater", 80);
        counts.put("catty", 80);
        counts.put("cattle", 80);
        counts.put("can", 80);
        counts.put("car", 80);
        counts.put("dog", 900);
        counts.put("zzz", 20);
        counts.put("zzza", 20);
        return WordLexicon.fromCounts(counts);
    }

    private static void expect(WordLexicon words, String prefix, int limit, String... expected) {
        List<String> actual = DictionaryCompletions.best(words, prefix, limit);
        if (!actual.equals(Arrays.asList(expected))) {
            throw new AssertionError(prefix + ": expected " + Arrays.toString(expected) + ", got " + actual);
        }
    }
}
