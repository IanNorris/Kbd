package kbd.words;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class WordText {
    static final int CONTEXT_WORDS = 3;
    private static final int MAXIMUM_WORD_LENGTH = 32;
    private static final Pattern WORD = Pattern.compile("\\p{L}[\\p{L}\\p{M}]*(?:['’][\\p{L}\\p{M}]+)*");
    private static final Pattern BOUNDARIES = Pattern.compile("[\\s\\p{Z}]+");
    private static final Pattern CLAUSE_PUNCTUATION = Pattern.compile("^[\\(\"“]+|[,):;\"”]+$");

    private WordText() {}

    static String fold(String word) {
        return word.toLowerCase(Locale.ROOT).replace('’', '\'');
    }

    static String prefix(String text) {
        int position = text.length();
        while (position > 0) {
            int codePoint = text.codePointBefore(position);
            if (!wordCharacter(codePoint)) {
                break;
            }
            position -= Character.charCount(codePoint);
        }
        return text.substring(position);
    }

    static boolean wordCharacter(int codePoint) {
        int category = Character.getType(codePoint);
        return Character.isLetterOrDigit(codePoint) || category == Character.NON_SPACING_MARK
                || category == Character.COMBINING_SPACING_MARK || codePoint == '\'' || codePoint == '’';
    }

    static boolean learnable(String word) {
        return word.length() <= MAXIMUM_WORD_LENGTH && WORD.matcher(word).matches();
    }

    static boolean ordinaryAsciiCase(String text) {
        if (text == null || text.isEmpty() || text.length() > WordLexicon.MAX_WORD_LENGTH) return false;
        for (int index = 0; index < text.length(); index++) {
            char letter = text.charAt(index);
            if (index == 0 && letter >= 'A' && letter <= 'Z') continue;
            if (letter < 'a' || letter > 'z') return false;
        }
        return true;
    }

    static boolean ordinaryPrefix(String text, String prefix) {
        int start = text.length() - prefix.length();
        if (prefix.isEmpty() || start == 0) {
            return true;
        }
        int previous = text.codePointBefore(start);
        // A field can contain an address or domain even when the host declares plain text.
        return Character.isWhitespace(previous) || previous == '(' || previous == '"' || previous == '“';
    }

    static List<String> context(String text) {
        List<String> context = new ArrayList<>(CONTEXT_WORDS);
        // A line break separates thoughts even without a sentence terminator.
        int start = Math.max(text.lastIndexOf('\n'), text.lastIndexOf('\r')) + 1;
        start = Math.max(start, Math.max(text.lastIndexOf('\u2028'), text.lastIndexOf('\u2029')) + 1);
        for (String chunk : BOUNDARIES.split(text.substring(start))) {
            if (chunk.isEmpty()) {
                continue;
            }
            String word = CLAUSE_PUNCTUATION.matcher(chunk).replaceAll("");
            if (!learnable(word)) {
                context.clear();
                continue;
            }
            context.add(fold(word));
            if (context.size() > CONTEXT_WORDS) {
                context.remove(0);
            }
        }
        return context;
    }

    static String contextKey(List<String> context, int order) {
        return String.join(" ", context.subList(context.size() - order, context.size()));
    }

    static String matchCase(String candidate, String prefix, boolean sentenceStart) {
        if (prefix.isEmpty()) {
            return sentenceStart ? capitalize(candidate) : candidate;
        }
        if (prefix.length() > 1 && prefix.equals(prefix.toUpperCase(Locale.ROOT))) {
            return candidate.toUpperCase(Locale.ROOT);
        }
        return Character.isUpperCase(prefix.codePointAt(0)) ? capitalize(candidate) : candidate;
    }

    static boolean sentenceStart(String text) {
        for (int position = text.length(); position > 0;) {
            int codePoint = text.codePointBefore(position);
            if (codePoint == '\n' || codePoint == '\r') {
                return true;
            }
            if (!Character.isWhitespace(codePoint)) {
                return codePoint == '.' || codePoint == '!' || codePoint == '?';
            }
            position -= Character.charCount(codePoint);
        }
        return true;
    }

    private static String capitalize(String candidate) {
        int firstEnd = candidate.offsetByCodePoints(0, 1);
        return candidate.substring(0, firstEnd).toUpperCase(Locale.ROOT) + candidate.substring(firstEnd);
    }
}
