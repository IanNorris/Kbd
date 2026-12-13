package kbd.words;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.function.ObjIntConsumer;

/** Gives familiar messaging shorthand a literal spelling and a small completion score. */
final class MessagingTerms {
    private static final int MIN_PREFIX_LENGTH = 2;
    private static final int COMPLETION_SCORE = 14;
    private static final Set<String> TERMS = new HashSet<>(Arrays.asList(
            "afaik", "afk", "asap", "atm", "bc", "brb", "btw", "fwiw", "fyi", "gg", "gtg", "hmu",
            "idc", "idk", "iirc", "ikr", "ily", "imho", "imo", "irl", "jk", "lmao", "lmk", "lol",
            "nbd", "ngl", "np", "nvm", "omg", "omw", "pls", "plz", "rn", "rofl", "smh", "tbh",
            "thx", "tldr", "ttyl", "wdym", "wtf", "wyd", "yw"));

    private MessagingTerms() {}

    static boolean contains(String folded) {
        return TERMS.contains(folded);
    }

    static void complete(String folded, ObjIntConsumer<String> scorer) {
        // Wait for two letters so ordinary next-word and single-letter offers keep their space.
        if (folded.length() < MIN_PREFIX_LENGTH) return;
        for (String term : TERMS) {
            if (term.startsWith(folded)) scorer.accept(term, COMPLETION_SCORE);
        }
    }
}
