package kbd.words;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Restores apostrophes in a fixed list of English contractions. */
final class Contractions {
    private static final String ENGLISH_FORMS =
            "I'm I'll I've I'd you're you'll you've you'd he's he'll he'd she's she'll she'd "
            + "it's it'll it'd we're we'll we've we'd they're they'll they've they'd "
            + "aren't isn't wasn't weren't don't doesn't didn't haven't hasn't hadn't "
            + "can't won't couldn't wouldn't shouldn't mustn't needn't ain't "
            + "could've would've should've might've must've "
            + "that's that'll that'd there's there'll there'd here's where's where'd "
            + "who's who'll who'd who've what's what'll what'd when's how's how'd why's why'd "
            + "let's y'all o'clock";
    private static final Map<String, String> OFFERS = offers();
    private static final Set<String> LITERAL_FORMS = literalForms();

    private Contractions() {}

    static String offer(String prefix) {
        String candidate = OFFERS.get(key(prefix));
        if (candidate == null) return "";
        if (Character.isUpperCase(prefix.charAt(0)) && !Character.isUpperCase(candidate.charAt(0))) {
            return Character.toUpperCase(candidate.charAt(0)) + candidate.substring(1);
        }
        return candidate;
    }

    static boolean ambiguous(String prefix) {
        return LITERAL_FORMS.contains(key(prefix));
    }

    private static Map<String, String> offers() {
        Map<String, String> result = new HashMap<>();
        for (String contraction : ENGLISH_FORMS.split(" ")) {
            result.put(contraction.replace("'", "").toLowerCase(Locale.ROOT), contraction);
        }
        return result;
    }

    private static Set<String> literalForms() {
        Set<String> result = new HashSet<>(Arrays.asList(
                "cant", "hell", "hows", "id", "ill", "lets", "shed", "shell", "wed", "whys", "wont"));
        for (String word : LanguageSeed.GENERAL_WORDS.split(" ")) {
            if (OFFERS.containsKey(word)) result.add(word);
        }
        return result;
    }

    private static String key(String prefix) {
        return WordText.ordinaryAsciiCase(prefix) ? WordText.fold(prefix) : "";
    }
}
