package kbd.words;

import java.util.NavigableMap;

/** Chooses a dictionary fallback when the tap decoder has no strong answer. */
final class DictionaryRepair {
    private static final int MIN_AUTO_COUNT = 100;
    // Unfamiliar names and inflections may be just one letter away from a dictionary word.
    private static final int MIN_UNCURATED_COUNT = 500;
    private static final int MIN_TWO_MISS_COUNT = 1000;
    private static final int AUTO_LEAD = 8;
    // At similar frequencies a single adjacent key is more plausible than a stray tap.
    private static final int SINGLE_NEIGHBOR_WEIGHT = 2;
    private static final int REPEAT_WEIGHT = 2;

    private DictionaryRepair() {}

    static Spelling choose(String source, WordLexicon lexicon, NavigableMap<String, String> stock) {
        if (source.length() < WordLexicon.MIN_WORD_LENGTH || lexicon.hasPrefix(source)) return Spelling.NONE;
        String completion = stock.ceilingKey(source);
        if (completion != null && completion.startsWith(source)) return Spelling.NONE;

        LetterEdits.Result edit = LetterEdits.find(source, lexicon, stock);
        int editCount = edit == null ? 0 : edit.count;
        boolean weakEdit = editCount < Spelling.COMMON_COUNT;
        NearbyWords.Result nearby = NearbyWords.find(source, lexicon, weakEdit);
        int nearbyCount = nearby == null ? 0 : nearby.count;
        if (nearbyCount >= Spelling.COMMON_COUNT && (weakEdit || nearbyCount * SINGLE_NEIGHBOR_WEIGHT >= editCount)) {
            int rival = Math.max(nearby.runnerCount, editCount);
            int minimum = nearby.changes == 1 ? MIN_AUTO_COUNT : MIN_TWO_MISS_COUNT;
            boolean automatic = weakEdit && nearbyCount >= minimum && nearbyCount >= rival * AUTO_LEAD;
            return new Spelling(nearby.word, automatic, false, weakEdit ? "" : edit.word);
        }
        // A combined miss and swap is only a tap suggestion, ahead of rare fragments.
        if (editCount < MIN_AUTO_COUNT) {
            String contraction = Contractions.nearby(source);
            if (!contraction.isEmpty()) {
                String other = edit == null ? "" : Contractions.canonical(edit.word);
                return new Spelling(contraction, false, false, contraction.equals(other) ? "" : other);
            }
        }
        if (edit == null) return Spelling.NONE;
        int rival = Math.max(edit.runnerCount, nearbyCount);
        // A missed double such as acount is more likely than an extra initial on count.
        if (edit.runnerCount >= Spelling.COMMON_COUNT && edit.runnerCount * REPEAT_WEIGHT >= editCount
                && repeatedLetter(source, edit.runnerUp) && !repeatedLetter(source, edit.word)) {
            return new Spelling(edit.runnerUp, false, false, edit.word);
        }
        boolean automatic = canResize(source, edit, rival, stock.containsKey(edit.word));
        String alternative = nearbyCount > edit.runnerCount && nearbyCount >= Spelling.COMMON_COUNT
                ? nearby.word : edit.runnerUp;
        return new Spelling(edit.word, automatic, false, alternative);
    }

    private static boolean canResize(String source, LetterEdits.Result edit, int rival, boolean curated) {
        if (source.length() < Spelling.MIN_AUTOMATIC_LENGTH || rival >= Spelling.COMMON_COUNT
                || edit.count < rival * AUTO_LEAD) return false;
        // Dropping an initial or plural suffix can silently change a name or its meaning.
        String word = edit.word;
        if (source.charAt(0) != word.charAt(0)
                || source.charAt(source.length() - 1) != word.charAt(word.length() - 1)) return false;
        return edit.count >= (curated || repeatedLetter(source, word) ? MIN_AUTO_COUNT : MIN_UNCURATED_COUNT);
    }

    private static boolean repeatedLetter(String source, String target) {
        String longer = source.length() > target.length() ? source : target;
        int position = 0;
        while (position < longer.length() - 1 && source.charAt(position) == target.charAt(position)) position++;
        return position > 0 && longer.charAt(position - 1) == longer.charAt(position);
    }
}
