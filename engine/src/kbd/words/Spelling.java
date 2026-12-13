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
    // Without a close boundary tap, require a much stronger dictionary lead to commit.
    private static final int NEIGHBOR_AUTO_COUNT = 100;
    private static final int NEIGHBOR_AUTO_RATIO = 8;
    final String word;
    final boolean automatic;
    final boolean literalFirst;

    private Spelling(String word, boolean automatic) {
        this(word, automatic, false);
    }

    private Spelling(String word, boolean automatic, boolean literalFirst) {
        this.word = word;
        this.automatic = automatic;
        this.literalFirst = literalFirst;
    }

    Spelling forLearnedWord() {
        // Earlier builds learned unpunctuated contractions before they could offer them.
        return new Spelling(word, false, literalFirst || !word.contains("'"));
    }

    static Spelling choose(String prefix, Map<String, String> stock, WordLexicon lexicon,
                           TouchWord touches, TouchDecoder decoder) {
        if (!WordText.ordinaryAsciiCase(prefix)) {
            NumberRowRepair.Result repair = NumberRowRepair.find(prefix, lexicon);
            return repair == null ? NONE : new Spelling(repair.word, repair.automatic);
        }
        String contraction = Contractions.offer(prefix);
        if (!contraction.isEmpty()) {
            boolean ambiguous = Contractions.ambiguous(prefix);
            return new Spelling(contraction, !ambiguous, ambiguous);
        }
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
        if (candidate.isEmpty() || frequency.applyAsInt(candidate) < COMMON_COUNT) {
            Spelling neighbor = adjacentLetter(source, lexicon);
            if (neighbor != NONE) return neighbor;
        }
        if (candidate.isEmpty()) return NONE;
        // A touch hypothesis can be useful even for a word missing from the dictionary.
        boolean automatic = source.length() >= MIN_AUTOMATIC_LENGTH
                && frequency.applyAsInt(candidate) >= COMMON_COUNT;
        return new Spelling(candidate, automatic);
    }

    private static Spelling adjacentLetter(String source, WordLexicon lexicon) {
        if (source.length() < MIN_AUTOMATIC_LENGTH || lexicon.size() == 0 || lexicon.hasPrefix(source)) {
            return NONE;
        }
        char[] letters = source.toCharArray();
        String best = "";
        int bestCount = 0;
        int runnerUp = 0;
        for (int index = 0; index < letters.length; index++) {
            String neighbors = KeyNeighbors.letters(source.charAt(index));
            for (int i = 0; i < neighbors.length(); i++) {
                letters[index] = neighbors.charAt(i);
                String alternate = new String(letters);
                int count = lexicon.frequency(alternate);
                if (count > bestCount) {
                    runnerUp = bestCount;
                    bestCount = count;
                    best = alternate;
                } else {
                    runnerUp = Math.max(runnerUp, count);
                }
            }
            letters[index] = source.charAt(index);
        }
        if (bestCount < COMMON_COUNT || bestCount == runnerUp) return NONE;
        return new Spelling(best, bestCount >= NEIGHBOR_AUTO_COUNT
                && bestCount >= runnerUp * NEIGHBOR_AUTO_RATIO);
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
}
