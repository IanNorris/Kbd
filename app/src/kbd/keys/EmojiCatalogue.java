package kbd.keys;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;

final class EmojiCatalogue {
    // Keep the previous keyboard's emoji at the top of the browsable catalogue.
    private static final String[] DEFAULTS = {
        "😀\tgrinning face\tsmile happy", "😂\tface with tears of joy\tlaugh crying",
        "🥹\tface holding back tears\tproud touched", "😍\tsmiling face with heart-eyes\tlove",
        "🥳\tpartying face\tcelebrate birthday", "😎\tsmiling face with sunglasses\tcool",
        "🤔\tthinking face\thmm", "🙃\tupside-down face\tsarcasm",
        "😅\tgrinning face with sweat\tnervous relief", "😴\tsleeping face\tsleep tired zzz",
        "👍\tthumbs up\tyes like", "👎\tthumbs down\tno dislike", "👏\tclapping hands\tapplause clap",
        "🙌\traising hands\thooray celebrate", "🙏\tfolded hands\tplease thanks pray",
        "👋\twaving hand\twave hello goodbye", "✌️\tvictory hand\tpeace",
        "💪\tflexed biceps\tstrong muscle", "🤝\thandshake\tagreement deal", "🫶\theart hands\tlove",
        "❤️\tred heart\tlove", "🧡\torange heart\tlove", "💛\tyellow heart\tlove",
        "💚\tgreen heart\tlove", "💙\tblue heart\tlove", "💜\tpurple heart\tlove",
        "🔥\tfire\tflame hot", "✨\tsparkles\tstars shiny", "🎉\tparty popper\tcelebrate birthday",
        "💯\thundred points\t100 perfect", "⭐\tstar\tfavourite", "☀️\tsun\tsunny weather",
        "🌙\tcrescent moon\tnight", "🌈\trainbow\tweather pride", "🐱\tcat face\tkitten",
        "🐶\tdog face\tpuppy", "🍕\tpizza\tfood slice"
    };
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SEPARATORS = Pattern.compile("[^\\p{L}\\p{N}]+");

    static final class Entry {
        final String glyph;
        final String name;
        final String nameWords;
        final String keywords;

        Entry(String glyph, String name, String keywords) {
            this.glyph = glyph;
            this.name = name;
            nameWords = folded(name);
            this.keywords = " " + folded(name + " " + keywords) + " ";
        }
    }

    private final Map<String, Entry> entries;
    private final List<Entry> catalogue;

    private EmojiCatalogue(Map<String, Entry> entries) {
        this.entries = entries;
        catalogue = Collections.unmodifiableList(new ArrayList<>(entries.values()));
    }

    static EmojiCatalogue defaults(Predicate<String> supported) {
        Map<String, Entry> entries = defaults();
        entries.keySet().removeIf(glyph -> !supported.test(glyph));
        return new EmojiCatalogue(entries);
    }

    static EmojiCatalogue read(Reader source, Predicate<String> supported) throws IOException {
        Map<String, Entry> entries = defaults();
        BufferedReader lines = new BufferedReader(source);
        String line;
        while ((line = lines.readLine()) != null) {
            put(entries, line);
        }
        entries.keySet().removeIf(glyph -> !supported.test(glyph));
        return new EmojiCatalogue(entries);
    }

    private static Map<String, Entry> defaults() {
        Map<String, Entry> entries = new LinkedHashMap<>();
        for (String line : DEFAULTS) put(entries, line);
        return entries;
    }

    private static void put(Map<String, Entry> entries, String line) {
        String[] columns = line.split("\t", 3);
        if (columns.length < 2 || columns[0].isEmpty() || columns[1].isEmpty()) return;
        String glyph = columns[0];
        Entry previous = entries.get(glyph);
        String keywords = columns.length == 3 ? columns[2] : "";
        if (previous != null) keywords += " " + previous.keywords;
        entries.put(glyph, new Entry(glyph, columns[1], keywords));
    }

    List<Entry> all() {
        return catalogue;
    }

    Entry find(String glyph) {
        return entries.get(glyph);
    }

    List<Entry> search(String query) {
        String text = folded(query);
        if (text.isEmpty()) return catalogue;
        String[] words = text.split(" ");
        String prefix = text + " ";
        String whole = " " + prefix;
        List<Entry> phrase = new ArrayList<>();
        List<Entry> exactTerms = new ArrayList<>();
        List<Entry> names = new ArrayList<>();
        List<Entry> aliases = new ArrayList<>();
        for (Entry entry : catalogue) {
            if (entry.nameWords.equals(text) || entry.nameWords.startsWith(prefix)) {
                phrase.add(entry);
            } else if (entry.keywords.contains(whole)) {
                // A complete alias such as UK should beat a partial name such as Ukraine.
                exactTerms.add(entry);
            } else if (matches(entry.nameWords, words)) {
                names.add(entry);
            } else if (matches(entry.keywords, words)) {
                aliases.add(entry);
            }
        }
        phrase.addAll(exactTerms);
        phrase.addAll(names);
        phrase.addAll(aliases);
        return phrase;
    }

    private static boolean matches(String keywords, String[] words) {
        for (String word : words) {
            int start = keywords.indexOf(word);
            while (start > 0 && keywords.charAt(start - 1) != ' ') {
                start = keywords.indexOf(word, start + 1);
            }
            if (start < 0) return false;
        }
        return true;
    }

    private static String folded(String text) {
        String lower = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return SEPARATORS.matcher(MARKS.matcher(lower).replaceAll("")).replaceAll(" ").trim();
    }
}
