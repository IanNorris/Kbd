package kbd.words;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Restores apostrophes in a fixed list of English contractions. */
final class Contractions {
    private static final int MIN_NEARBY_LENGTH = 4;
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

    static String canonical(String word) {
        String candidate = offer(word);
        return candidate.isEmpty() || ambiguous(word) ? word : candidate;
    }

    static String nearby(String source) {
        if (!WordText.ordinaryAsciiCase(source) || source.length() < MIN_NEARBY_LENGTH
                || Character.isUpperCase(source.charAt(0)) || OFFERS.containsKey(source)) {
            return "";
        }
        String result = "";
        for (Map.Entry<String, String> entry : OFFERS.entrySet()) {
            String bare = entry.getKey();
            if (bare.length() != source.length() || !nearbySpelling(source, bare)) continue;
            // A literal reading of a competing contraction is enough to make the repair uncertain.
            if (!result.isEmpty() || LITERAL_FORMS.contains(bare)) return "";
            result = entry.getValue();
        }
        return result;
    }

    private static boolean nearbySpelling(String source, String bare) {
        int first = -1;
        int second = -1;
        for (int index = 0; index < source.length(); index++) {
            if (source.charAt(index) == bare.charAt(index)) continue;
            if (first < 0) first = index;
            else if (second < 0) second = index;
            else return false;
        }
        if (first < 0) return false;
        if (second < 0) return KeyNeighbors.adjacent(source.charAt(first), bare.charAt(first));
        if (second != first + 1) return false;
        char left = source.charAt(first);
        char right = source.charAt(second);
        char swappedLeft = bare.charAt(second);
        char swappedRight = bare.charAt(first);
        if (left == swappedLeft && right == swappedRight) return true;
        // Allow a second error only inside the word and with one correctly swapped letter.
        if (first == 0 || second == source.length() - 1) return false;
        return (left == swappedLeft && KeyNeighbors.adjacent(right, swappedRight))
                || (right == swappedRight && KeyNeighbors.adjacent(left, swappedLeft));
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
