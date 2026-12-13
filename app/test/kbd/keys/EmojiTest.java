package kbd.keys;

import java.io.StringReader;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public final class EmojiTest {
    public static void main(String[] args) throws Exception {
        catalogueSearch();
        packagedData();
        boundedUsage();
        sessions();
    }

    private static void catalogueSearch() throws Exception {
        String parent = "👩‍👧";
        String flag = "🇵🇪";
        String keycap = "1️⃣";
        String available = "😀\tgrinning face\tjoy\n"
            + parent + "\tfamily: woman, girl\tparent\n"
            + flag + "\tflag: Peru\tPerú South America\n"
            + keycap + "\tkeycap: 1\tone number\n"
            + "🫨\tshaking face\tvibrate\ninvalid\n";
        EmojiCatalogue catalogue = EmojiCatalogue.read(new StringReader(available), glyph -> !glyph.equals("🫨"));
        expect("😀", catalogue.all().get(0).glyph);
        expect(1L, catalogue.all().stream().filter(entry -> entry.glyph.equals("😀")).count());
        expect("😀", glyphs(catalogue.search("  HAPPY ")).get(0));
        expect(Collections.singletonList(parent), glyphs(catalogue.search("girl fam")));
        expect(Collections.singletonList(flag), glyphs(catalogue.search("pERÚ")));
        expect(keycap, glyphs(catalogue.search("1")).get(0));
        expect("❤️", glyphs(catalogue.search("red H")).get(0));
        expect(Collections.emptyList(), glyphs(catalogue.search("vibrate")));
        expect(Collections.emptyList(), glyphs(catalogue.search("zzzz")));
        expect(catalogue.all(), catalogue.search(" "));
    }

    private static void packagedData() throws Exception {
        try (Reader source = Files.newBufferedReader(Paths.get("app/assets/emoji.tsv"))) {
            EmojiCatalogue catalogue = EmojiCatalogue.read(source, glyph -> true);
            expect(3781, catalogue.all().size());
            expect("🇬🇧", catalogue.search("uk").get(0).glyph);
            expect("👩‍💻", catalogue.search("woman technologist").get(0).glyph);
            expect("😂", catalogue.search("tears joy").get(0).glyph);
        }
    }

    private static void boundedUsage() {
        EmojiUsage usage = EmojiUsage.decode("🔥\t8\n❤️\t5\n🐶\t5\nempty\t0\nbad\ttext");
        expect(Arrays.asList("🔥", "❤️", "🐶"), usage.ranked());
        usage.record("🐶");
        expect(Arrays.asList("🔥", "🐶", "❤️"), usage.ranked());
        for (int index = 0; index < EmojiUsage.CAPACITY * 2; index++) {
            usage.record(new String(Character.toChars(0x1F300 + index)));
        }
        expect(EmojiUsage.CAPACITY, usage.ranked().size());
        expect("🔥", usage.ranked().get(0));
        expect(usage.ranked(), EmojiUsage.decode(usage.encode()).ranked());
        expect(usage.encode(), EmojiUsage.decode(usage.encode()).encode());
    }

    private static void sessions() {
        List<String> emitted = new ArrayList<>();
        List<String> saved = new ArrayList<>();
        int[] loads = {0};
        EmojiSession session = new EmojiSession(emitted::add, () -> {
            loads[0]++;
            return saved.isEmpty() ? "❤\t4\n" : saved.get(saved.size() - 1);
        }, saved::add);

        session.open(false);
        expect(false, session.type('x'));
        expect(Collections.emptyList(), session.favourites());
        session.delete();
        session.select("👍🏽");
        session.setSearching(true);
        expect(true, session.type('s'));
        expect(true, session.type('u'));
        expect(true, session.type('n'));
        expect(true, session.delete());
        expect("su", session.query());
        expect(true, session.clearQuery());
        expect(false, session.delete());
        String combined = "👩‍👩‍👦";
        session.select(combined);
        expect(Arrays.asList("Backspace", "👍🏽", combined), emitted);
        expect(Collections.emptyList(), saved);
        expect(0, loads[0]);

        session.setLearning(true);
        expect(Collections.singletonList("❤"), session.favourites());
        session.select(combined);
        expect(1, saved.size());
        expect(1, loads[0]);
        expect(Arrays.asList("❤", combined), session.favourites());
        expect(Arrays.asList("Backspace", "👍🏽", combined, combined), emitted);
        session.setLearning(false);
        expect(Collections.emptyList(), session.favourites());
        session.type('a');
        session.close();
        session.select("🔥");
        session.delete();
        expect(4, emitted.size());
        expect(false, session.opened());
        expect("", session.query());
        session.open(true);
        expect(false, session.searching());
        expect(Arrays.asList("❤", combined), session.favourites());
        expect(2, loads[0]);
    }

    private static List<String> glyphs(List<EmojiCatalogue.Entry> results) {
        return results.stream().map(entry -> entry.glyph).collect(Collectors.toList());
    }

    private static void expect(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + " but got " + actual);
        }
    }
}
