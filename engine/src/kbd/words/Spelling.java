package kbd.words;

import java.util.Map;
import java.util.function.ToIntFunction;
import kbd.chars.TouchDecoder;

/** One policy shared by centre suggestions and reversible Space edits. */
final class Spelling {
    static final Spelling NONE = new Spelling("", false);
    private static final int MIN_SWAP_LENGTH = 4;
    private static final int MIN_AUTOMATIC_LENGTH = 5;
    // Rare corpus spellings include names, abbreviations and mistakes in source articles.
    private static final int COMMON_COUNT = 20;
    private static final int MIN_SWAP_COUNT = 5;
    private static final int CURATED_COUNT = COMMON_COUNT;
    final String word;
    final boolean automatic;

    private Spelling(String word, boolean automatic) {
        this.word = word;
        this.automatic = automatic;
    }

    static Spelling choose(String prefix, Map<String, String> stock, WordLexicon lexicon,
                           TouchWord touches, TouchDecoder decoder) {
        if (!ordinaryCase(prefix)) return NONE;
        String source = WordText.fold(prefix);
        if (stock.containsKey(source)) return NONE;
        String commonError = LanguageSeed.CORRECTIONS.get(source);
        if (commonError != null) return new Spelling(commonError, true);
        if (lexicon.frequency(source) > 0) return NONE;

        ToIntFunction<String> frequency = word -> Math.max(lexicon.frequency(word),
                stock.containsKey(word) ? CURATED_COUNT : 0);
        Spelling swap = transposition(source, frequency);
        if (swap != NONE) return swap;
        String candidate = touches.candidate(prefix, decoder);
        if (candidate.isEmpty()) return NONE;
        // A touch hypothesis can be useful even for a word missing from the dictionary.
        boolean automatic = source.length() >= MIN_AUTOMATIC_LENGTH
                && frequency.applyAsInt(candidate) >= COMMON_COUNT;
        return new Spelling(candidate, automatic);
    }

    static Spelling transposition(String source, ToIntFunction<String> frequency) {
        if (source.length() < MIN_SWAP_LENGTH || source.length() > WordLexicon.MAX_WORD_LENGTH) return NONE;
        char[] letters = source.toCharArray();
        int bestCount = 0;
        int matches = 0;
        String best = "";
        for (int i = 1; i < letters.length; i++) {
            if (letters[i] == letters[i - 1]) continue;
            letters[i - 1] = source.charAt(i);
            letters[i] = source.charAt(i - 1);
            String candidate = new String(letters);
            letters[i - 1] = source.charAt(i - 1);
            letters[i] = source.charAt(i);
            int count = frequency.applyAsInt(candidate);
            if (count == 0) continue;
            matches++;
            if (count > bestCount) {
                best = candidate;
                bestCount = count;
            }
        }
        if (bestCount < MIN_SWAP_COUNT) return NONE;
        // A second valid spelling makes the intended order uncertain.
        return new Spelling(best, matches == 1 && bestCount >= COMMON_COUNT
                && source.length() >= MIN_AUTOMATIC_LENGTH);
    }

    private static boolean ordinaryCase(String text) {
        if (text.isEmpty() || text.length() > WordLexicon.MAX_WORD_LENGTH) return false;
        for (int index = 0; index < text.length(); index++) {
            char letter = text.charAt(index);
            if (index == 0 && letter >= 'A' && letter <= 'Z') continue;
            if (letter < 'a' || letter > 'z') return false;
        }
        return true;
    }
}
