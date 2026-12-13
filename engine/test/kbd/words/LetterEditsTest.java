package kbd.words;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class LetterEditsTest {
    public static void main(String[] args) {
        searchesBothEditDirections();
        handlesEveryEditPosition();
        countsRepeatedLettersOnce();
        mergesStockAndCorpusCounts();
        ordersEqualCountsDeterministically();
        filtersUnsupportedEntriesAndInputs();
        handlesLengthBounds();
        System.out.println("Letter edit tests passed");
    }

    private static void searchesBothEditDirections() {
        expect("receive", 73, "", 0, 1,
                LetterEdits.find("recive", lexicon("receive", 73), Collections.emptyMap()));
        expect("ready", 81, "", 0, 1,
                LetterEdits.find("readdy", lexicon("ready", 81), Collections.emptyMap()));
        expect("read", 35, "", 0, 1,
                LetterEdits.find("rread", lexicon("read", 35), Collections.emptyMap()));
    }

    private static void handlesEveryEditPosition() {
        String target = "ready";
        WordLexicon lexicon = lexicon(target, 44);
        for (int position = 0; position < target.length(); position++) {
            String missing = target.substring(0, position) + target.substring(position + 1);
            expect(target, 44, "", 0, 1, LetterEdits.find(missing, lexicon, Collections.emptyMap()));
            expect(target, 20, "", 0, 1, LetterEdits.find(missing, WordLexicon.empty(), stock(target)));
        }
        for (int position = 0; position <= target.length(); position++) {
            String extra = target.substring(0, position) + "x" + target.substring(position);
            expect(target, 44, "", 0, 1, LetterEdits.find(extra, lexicon, Collections.emptyMap()));
            expect(target, 20, "", 0, 1, LetterEdits.find(extra, WordLexicon.empty(), stock(target)));
        }
    }

    private static void countsRepeatedLettersOnce() {
        expect("letter", 20, "letttter", 8, 2, LetterEdits.find("lettter",
                lexicon("letter", 10, "letttter", 8, "letttterx", 30), stock("letter")));
    }

    private static void mergesStockAndCorpusCounts() {
        WordLexicon lexicon = lexicon("bread", 13, "tread", 7, "ready", 41, "red", 9);
        expect("ready", 41, "bread", 20, 5,
                LetterEdits.find("read", lexicon, stock("bread", "ready", "rea")));
    }

    private static void ordersEqualCountsDeterministically() {
        WordLexicon lexicon = lexicon("tread", 50, "bread", 50, "ready", 50);
        expect("bread", 50, "ready", 50, 3,
                LetterEdits.find("read", lexicon, Collections.emptyMap()));
        expect("bread", 20, "ready", 20, 3,
                LetterEdits.find("read", WordLexicon.empty(), stock("tread", "ready", "bread")));
    }

    private static void filtersUnsupportedEntriesAndInputs() {
        WordLexicon lexicon = lexicon("word", 35, "ward", 80, "weird", 400);
        Map<String, String> stock = stock("wo'rd", "wo2rd", "woérd", "Word", "wrdx", "waordx");
        expect(null, 0, "", 0, 0, LetterEdits.find("word", lexicon, stock));
        expect(null, 0, "", 0, 0, LetterEdits.find("xyz", WordLexicon.empty(), Collections.emptyMap()));
        for (String invalid : new String[]{null, "", "ab", "WoRd", "wo5rd", "wo'rd", "wørd"}) {
            expect(null, 0, "", 0, 0, LetterEdits.find(invalid, lexicon, stock));
        }
    }

    private static void handlesLengthBounds() {
        expect("at", 20, "", 0, 1, LetterEdits.find("cat", WordLexicon.empty(), stock("at")));
        String max = "abcdefghijklmnopqrstuvwxyzabcdef";
        String shorter = max.substring(0, max.length() - 1);
        WordLexicon lexicon = lexicon(max, 40, shorter, 30);
        expect(max, 40, "", 0, 1, LetterEdits.find(shorter, lexicon, Collections.emptyMap()));
        expect(shorter, 30, "", 0, 1, LetterEdits.find(max, lexicon, Collections.emptyMap()));
        expect(null, 0, "", 0, 0, LetterEdits.find(max + "g", lexicon, Collections.emptyMap()));
    }

    private static Map<String, String> stock(String... words) {
        Map<String, String> stock = new LinkedHashMap<>();
        for (String word : words) stock.put(word, word);
        return stock;
    }

    private static WordLexicon lexicon(Object... pairs) {
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            counts.put((String) pairs[i], (Integer) pairs[i + 1]);
        }
        return WordLexicon.fromCounts(counts);
    }

    private static void expect(String word, int count, String runner, int runnerCount, int matches,
                               LetterEdits.Result actual) {
        if (word == null ? actual != null
                : actual == null || !word.equals(actual.word) || count != actual.count
                || !runner.equals(actual.runnerUp) || runnerCount != actual.runnerCount || matches != actual.matches) {
            String found = actual == null ? "none" : actual.word + " (" + actual.count + ") "
                    + actual.runnerUp + " (" + actual.runnerCount + "), " + actual.matches + " matches";
            throw new AssertionError("Expected " + word + " (" + count + ") " + runner + " ("
                    + runnerCount + "), " + matches + " matches, found " + found);
        }
    }
}
