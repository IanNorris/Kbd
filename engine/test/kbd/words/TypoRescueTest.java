package kbd.words;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public final class TypoRescueTest {
    public static void main(String[] args) throws Exception {
        findsCombinedEdits();
        handlesStrongStandaloneThreeEditTypos();
        checksContextAndCompetition();
        leavesWeakOrUnrelatedInputsAlone();
        boundsCorpusPrefixSearch();

        if (args.length == 1) {
            try (InputStream data = Files.newInputStream(Paths.get(args[0]))) {
                checkCorpusExamples(WordLexicon.read(data));
            }
        }
        System.out.println("Typo rescue tests passed");
    }

    private static void findsCombinedEdits() {
        checkCorpusExamples(lexicon("document", 473, "different", 7871,
                "services", 670, "information", 4000));
    }

    private static void checkCorpusExamples(WordLexicon words) {
        expect("document", words, "docunetn");
        expect("different", words, "diffrentt");
        expect("different", words, "diifferentt");
        expect("services", words, "srevixes", "services");
        expect("services", words, "srevixes");
        expect("different", words, "dfiferntt", "different");
        expect("", words, "dfiferntt");
        expect("information", words, "infprnarion");
    }

    private static void handlesStrongStandaloneThreeEditTypos() {
        expect("", lexicon("information", 99), "infprnarion");
        expect("information", lexicon("information", 101), "onfornatiob");
        expect("", lexicon("information", 101, "pnformation", 90), "onfornatiob");
        expect("", lexicon("information", 2000), "infprnariom");
        expect("informarion", lexicon("information", 2000, "informarion", 90),
                "infprnarion", "information");
        expect("", lexicon("information", 2000, "informarion", 90, "infornation", 90),
                "infprnarion");
    }

    private static void checksContextAndCompetition() {
        WordLexicon words = lexicon("document", 300, "docubent", 290);
        expect("", words, "docunentx");
        expect("document", words, "docunentx", "document");
        expect("docubent", words, "docunentx", "docubent");
        expect("", words, "docunentx", "document", "docubent");
        expect("document", words, "docunentx", "document", "document");
    }

    private static void leavesWeakOrUnrelatedInputsAlone() {
        WordLexicon words = lexicon("document", 1000, "services", 59, "different", 119,
                "computer", 1024, "compoter", 30);
        expect("", words, "documaqt", "document");
        expect("", words, "srevixes", "services");
        expect("", words, "dfiferntt", "different");
        expect("", words, "documetn", "document");
        expect("", words, "document", "documents");
        expect("", words, "compoter", "computer");
        expect("", words, "qzxvjk", "document");
        for (String unsuitable : new String[]{null, "", "doct", "docum3nt", "docu_ment", "DOCUNETN", "docûnetn"}) {
            expect("", words, unsuitable, "document");
        }
        expect("", WordLexicon.empty(), "docunetn", "document");
        expect("", lexicon("document", 1000, "docunetm", 90), "docunetn", "document");
    }

    private static void boundsCorpusPrefixSearch() {
        Map<String, Integer> counts = new HashMap<>();
        counts.put("document", 470);
        for (int index = 0; index < 2100; index++) {
            String suffix = new String(new char[]{(char) ('a' + index / (26 * 26)),
                    (char) ('a' + index / 26 % 26), (char) ('a' + index % 26)});
            counts.put("doprefix" + suffix, 3);
        }
        WordLexicon words = WordLexicon.fromCounts(counts);
        expect("", words, "docunetn");
        expect("document", words, "docunetn", "document");
    }

    private static WordLexicon lexicon(Object... pairs) {
        Map<String, Integer> counts = new HashMap<>();
        for (int index = 0; index < pairs.length; index += 2) {
            counts.put((String) pairs[index], (Integer) pairs[index + 1]);
        }
        return WordLexicon.fromCounts(counts);
    }

    private static void expect(String result, WordLexicon words, String source, String... expected) {
        String actual = TypoRescue.find(source, words, Arrays.asList(expected));
        if (!result.equals(actual)) {
            throw new AssertionError(source + ": expected " + result + ", found " + actual);
        }
    }
}
