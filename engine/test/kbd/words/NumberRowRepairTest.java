package kbd.words;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

public final class NumberRowRepairTest {
    public static void main(String[] args) throws Exception {
        restoresStrongDictionaryWinner();
        allowsOffersWithoutAutomaticRepair();
        rejectsAmbiguityAndUnsupportedForms();
        preservesDigitOnlyReading();
        checksGeometryAndLookupBounds();

        if (args.length == 1) {
            try (InputStream data = Files.newInputStream(Paths.get(args[0]))) {
                expect("whipped", true, NumberRowRepair.find("whupp3e", WordLexicon.read(data)));
            }
        }
        System.out.println("Number-row repair tests passed");
    }

    private static void restoresStrongDictionaryWinner() {
        WordLexicon lexicon = sampleLexicon(113, 16);
        expect("whipped", true, NumberRowRepair.find("whupp3e", lexicon));
        expect("whipped", true, NumberRowRepair.find("Whupp3e", lexicon));
    }

    private static void allowsOffersWithoutAutomaticRepair() {
        expect("whipped", false, NumberRowRepair.find("whupp3e", sampleLexicon(40, 10)));
        expect("whipped", false, NumberRowRepair.find("whupp3e", sampleLexicon(80, 30)));
    }

    private static void rejectsAmbiguityAndUnsupportedForms() {
        expect(null, false, NumberRowRepair.find("whupp3e", sampleLexicon(60, 55)));
        expect(null, false, NumberRowRepair.find("whupp3e", sampleLexicon(40, 40)));
        expect(null, false, NumberRowRepair.find("whupp3e", sampleLexicon(7, 3)));

        WordLexicon lexicon = sampleLexicon(113, 16);
        for (String prefix : new String[]{null, "wh3p", "whupped", "whupp3", "w3upped", "whu993e",
                "WHUPP3E", "whuPp3e", "whüpp3e", "whupp3é", "whupp3e_",
                "wgupp3e", "whupp4e", "whapp3e", "whupo3e"}) {
            expect(null, false, NumberRowRepair.find(prefix, lexicon));
        }
        expect(null, false, NumberRowRepair.find("whupp3e", WordLexicon.empty()));
    }

    private static void preservesDigitOnlyReading() {
        Map<String, Integer> counts = new HashMap<>();
        counts.put("password", 1200);
        counts.put("theory", 900);
        expect(null, false, NumberRowRepair.find("passw0rd", WordLexicon.fromCounts(counts)));
        expect("theory", false, NumberRowRepair.find("th3ory", WordLexicon.fromCounts(counts)));
        counts.put("pasawprd", 100);
        expect("pasawprd", false, NumberRowRepair.find("passw0rd", WordLexicon.fromCounts(counts)));

        counts.put("whipped", 113);
        counts.put("whuppee", 8);
        expect("whipped", false, NumberRowRepair.find("whupp3e", WordLexicon.fromCounts(counts)));
    }

    private static void checksGeometryAndLookupBounds() {
        require(KeyNeighbors.adjacent('u', 'i'), "Expected nearby letters in the same row");
        require(KeyNeighbors.adjacent('e', 'd'), "Expected a nearby letter on a staggered row");
        require(KeyNeighbors.adjacent('s', 'd'), "Shared geometry should cover S and D");
        require(!KeyNeighbors.adjacent('e', 't'), "Skip two key jumps");
        require(!KeyNeighbors.adjacent('e', 'e'), "A key is not its own neighbor");
        require(KeyNeighbors.letters('9').isEmpty(), "Only letters have a neighborhood");

        Map<String, Integer> counts = new HashMap<>();
        counts.put("whipped", 113);
        for (int i = 0; i < 2100; i++) {
            String suffix = new String(new char[]{(char) ('a' + i / (26 * 26)),
                    (char) ('a' + i / 26 % 26), (char) ('a' + i % 26)});
            counts.put("whlookup" + suffix, 3);
        }
        expect(null, false, NumberRowRepair.find("whupp3e", WordLexicon.fromCounts(counts)));
    }

    private static WordLexicon sampleLexicon(int whipped, int whipper) {
        Map<String, Integer> counts = new HashMap<>();
        counts.put("whipped", whipped);
        counts.put("whipper", whipper);
        counts.put("whippet", 3);
        counts.put("whipple", 3);
        return WordLexicon.fromCounts(counts);
    }

    private static void expect(String word, boolean automatic, NumberRowRepair.Result result) {
        boolean matches = word == null ? result == null
                : result != null && word.equals(result.word) && automatic == result.automatic;
        if (!matches) {
            String actual = result == null ? "no repair" : result.word + "/" + result.automatic;
            throw new AssertionError("Expected " + word + "/" + automatic + ", got " + actual);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
