package kbd.words;

import java.nio.CharBuffer;
import java.util.Map;

/** Dictionary matches reachable by inserting or deleting one ASCII letter. */
final class LetterEdits {
    private LetterEdits() {}

    static Result find(String source, WordLexicon lexicon, Map<String, String> stock) {
        if (!WordLexicon.validPrefix(source) || source.length() < WordLexicon.MIN_WORD_LENGTH) {
            return null;
        }
        Ranking ranking = new Ranking(lexicon, stock);
        if (lexicon.size() != 0) {
            if (source.length() < WordLexicon.MAX_WORD_LENGTH) {
                insertions(source, lexicon, ranking);
            }
            if (source.length() > WordLexicon.MIN_WORD_LENGTH) {
                deletions(source, lexicon, ranking);
            }
        }
        // The curated vocabulary is small. Testing its spellings avoids allocating a String
        // for every possible edit merely to query the stock map.
        for (String word : stock.keySet()) {
            if (word != null && isOneEdit(source, word) && lexicon.frequency(word) == 0) {
                ranking.consider(word, Spelling.COMMON_COUNT);
            }
        }
        return ranking.result();
    }

    private static void insertions(String source, WordLexicon lexicon, Ranking ranking) {
        int length = source.length();
        char[] edited = new char[length + 1];
        source.getChars(0, length, edited, 1);
        CharBuffer query = CharBuffer.wrap(edited);
        int first = 0;
        int after = lexicon.size();
        for (int position = 0; position <= length && first < after; position++) {
            char prior = position == 0 ? 0 : source.charAt(position - 1);
            for (char letter = 'a'; letter <= 'z'; letter++) {
                // Inserting a repeated letter after its run duplicates an earlier variant.
                if (letter == prior) continue;
                edited[position] = letter;
                ranking.considerLexicon(query, first, after);
            }
            if (position == length) break;

            // Edits farther to the right must retain the next literal prefix letter.
            char literal = source.charAt(position);
            query.limit(position + 1);
            edited[position] = literal;
            first = lexicon.lowerBound(query, first, after);
            edited[position] = (char) (literal + 1);
            after = lexicon.lowerBound(query, first, after);
            edited[position] = literal;
            query.limit(edited.length);
        }
    }

    private static void deletions(String source, WordLexicon lexicon, Ranking ranking) {
        int length = source.length();
        char[] edited = new char[length - 1];
        source.getChars(1, length, edited, 0);
        CharBuffer query = CharBuffer.wrap(edited);
        for (int position = 0; position < length; position++) {
            if (position == 0 || source.charAt(position) != source.charAt(position - 1)) {
                ranking.considerLexicon(query, 0, lexicon.size());
            }
            if (position < edited.length) edited[position] = source.charAt(position);
        }
    }

    private static boolean isOneEdit(String source, String word) {
        if (word.length() == source.length() + 1) {
            return oneExtraLetter(word, source);
        }
        return source.length() == word.length() + 1 && oneExtraLetter(source, word);
    }

    private static boolean oneExtraLetter(String longer, String shorter) {
        int position = 0;
        while (position < shorter.length() && longer.charAt(position) == shorter.charAt(position)) {
            position++;
        }
        char extra = longer.charAt(position);
        return extra >= 'a' && extra <= 'z'
                && longer.regionMatches(position + 1, shorter, position, shorter.length() - position);
    }

    static final class Result {
        final String word;
        final int count;
        final String runnerUp;
        final int runnerCount;
        final int matches;

        private Result(String word, int count, String runnerUp, int runnerCount, int matches) {
            this.word = word;
            this.count = count;
            this.runnerUp = runnerUp;
            this.runnerCount = runnerCount;
            this.matches = matches;
        }
    }

    private static final class Ranking {
        private final WordLexicon lexicon;
        private final Map<String, String> stock;
        private String bestWord = "";
        private int bestCount;
        private String secondWord = "";
        private int secondCount;
        private int matches;

        Ranking(WordLexicon lexicon, Map<String, String> stock) {
            this.lexicon = lexicon;
            this.stock = stock;
        }

        void considerLexicon(CharBuffer query, int first, int after) {
            int count = lexicon.frequencyOf(query, first, after);
            if (count == 0) return;
            String word = query.toString();
            int stockCount = stock.containsKey(word) ? Spelling.COMMON_COUNT : 0;
            consider(word, Math.max(count, stockCount));
        }

        void consider(String word, int count) {
            matches++;
            if (outranks(word, count, bestWord, bestCount)) {
                secondWord = bestWord;
                secondCount = bestCount;
                bestWord = word;
                bestCount = count;
            } else if (outranks(word, count, secondWord, secondCount)) {
                secondWord = word;
                secondCount = count;
            }
        }

        Result result() {
            return matches == 0 ? null : new Result(bestWord, bestCount, secondWord, secondCount, matches);
        }

        private static boolean outranks(String candidate, int count, String current, int currentCount) {
            return count > currentCount || count == currentCount && candidate.compareTo(current) < 0;
        }
    }
}
