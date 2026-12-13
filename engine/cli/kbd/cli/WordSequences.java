package kbd.cli;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import kbd.words.WordMarkov;

/** Emits runs of supported words between punctuation, unsupported tokens and line breaks. */
final class WordSequences {
    private WordSequences() {}

    static void each(String line, Consumer<List<String>> sentence) {
        List<String> run = new ArrayList<>();
        int index = 0;
        while (index < line.length()) {
            int point = line.codePointAt(index);
            if (!EnglishTokens.wordPart(point)) {
                index += Character.charCount(point);
                if (wordSpace(point)) continue;
                run = emit(run, sentence);
                continue;
            }
            int start = index;
            boolean ordinary = true;
            do {
                ordinary &= EnglishTokens.asciiLetter(point) || apostrophe(point);
                index += Character.charCount(point);
                if (index == line.length()) break;
                point = line.codePointAt(index);
            } while (EnglishTokens.wordPart(point) || joined(line, index, point));
            if (ordinary && index - start <= WordMarkov.MAX_WORD_LENGTH) {
                run.add(line.substring(start, index).toLowerCase(Locale.ROOT).replace('’', '\''));
            } else {
                run = emit(run, sentence);
            }
        }
        if (!run.isEmpty()) sentence.accept(run);
    }

    private static List<String> emit(List<String> run, Consumer<List<String>> sentence) {
        if (run.isEmpty()) return run;
        sentence.accept(run);
        return new ArrayList<>();
    }

    private static boolean joined(String line, int index, int point) {
        int next = index + Character.charCount(point);
        if (next >= line.length()) return false;
        // The word model retains apostrophes inside a word. The letter model skips it entirely.
        if (apostrophe(point) && !EnglishTokens.wordPart(line.codePointBefore(index))) return false;
        return EnglishTokens.joined(line, point, next);
    }

    private static boolean apostrophe(int point) {
        return point == '\'' || point == '’';
    }

    private static boolean wordSpace(int point) {
        if (point == '\n' || point == '\r' || point == 0x2028 || point == 0x2029) return false;
        return Character.isWhitespace(point) || Character.isSpaceChar(point);
    }
}
