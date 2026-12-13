package kbd.words;

import java.util.HashMap;
import java.util.Map;

public final class NearbyWordsTest {
    public static void main(String[] args) {
        singleAndDoubleExchanges();
        prefersNearbyCommonWord();
        preservesRunnerUp();
        boundsSearch();
        rejectsPartialSearch();
    }

    private static NearbyWords.Result find(String source, WordLexicon words) {
        return NearbyWords.find(source, words, true);
    }

    private static void singleAndDoubleExchanges() {
        WordLexicon words = lexicon("local", 520, "mocal", 40, "ocals", 800);
        expect(find("lpcal", words), "local", 520, 0, 1);
        expect(find("kocal", words), "local", 520, 40, 1);
        expect(find("lpcsl", words), "local", 520, 0, 2);
        expect(NearbyWords.find("lpcsl", words, false), null, 0, 0, 0);
        expect(find("kocsl", words), "local", 520, 40, 2);
        expect(find("tocal", words), null, 0, 0, 0);
    }

    private static void prefersNearbyCommonWord() {
        WordLexicon words = lexicon("locsl", 20, "lpcal", 19, "local", 4300);
        expect(find("lpcsl", words), "locsl", 20, 19, 1);

        words = lexicon("locsl", 19, "local", 4300);
        expect(find("lpcsl", words), "local", 4300, 19, 2);

        words = lexicon("locsl", 17, "local", 10);
        expect(find("lpcsl", words), "locsl", 17, 0, 1);
    }

    private static void preservesRunnerUp() {
        WordLexicon words = lexicon("local", 100, "locdl", 60, "locwl", 55);
        expect(find("lpcsl", words), "local", 100, 60, 2);

        words = lexicon("local", 100, "locdl", 100, "lpcsl", 450);
        expect(find("lpcsl", words), "local", 100, 100, 2);
    }

    private static void boundsSearch() {
        WordLexicon words = lexicon("aaaaa", 88);
        for (String source : new String[]{null, "", "aaaa", "aaaaa", "sssaa", "Aaaaa", "aaa0a", "áaaaa"}) {
            expect(find(source, words), null, 0, 0, 0);
        }
        expect(find("aaaaa", WordLexicon.empty()), null, 0, 0, 0);

        String longWord = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
        String middle = longWord.substring(1, longWord.length() - 1);
        words = lexicon(longWord, 120);
        expect(find("s" + middle + "s", words), longWord, 120, 0, 2);
        expect(find("s" + longWord, words), null, 0, 0, 0);
    }

    private static void rejectsPartialSearch() {
        String source = "ssssssssssssssssssssssssssssssss";
        String match = source.substring(0, source.length() - 2) + "aa";
        expect(find(source, lexicon(match, 1024)), match, 1024, 0, 2);

        Map<String, Integer> counts = new HashMap<>();
        counts.put(match, 1024);
        char[] candidate = source.toCharArray();
        candidate[candidate.length - 1] = 'p';
        String neighbors = KeyNeighbors.letters('s');
        for (int offset = 0; offset < candidate.length - 1; offset++) {
            for (int index = 0; index < neighbors.length(); index++) {
                candidate[offset] = neighbors.charAt(index);
                counts.put(new String(candidate), 100);
            }
            candidate[offset] = 's';
        }
        expect(find(source, WordLexicon.fromCounts(counts)), null, 0, 0, 0);
    }

    private static WordLexicon lexicon(Object... entries) {
        Map<String, Integer> counts = new HashMap<>();
        for (int index = 0; index < entries.length; index += 2) {
            counts.put((String) entries[index], (Integer) entries[index + 1]);
        }
        return WordLexicon.fromCounts(counts);
    }

    private static void expect(NearbyWords.Result result, String word, int count, int runner, int changes) {
        if (word == null ? result != null
                : result == null || !word.equals(result.word) || count != result.count
                    || runner != result.runnerCount || changes != result.changes) {
            throw new AssertionError("Nearby word result differs from expectation for " + word);
        }
    }
}
