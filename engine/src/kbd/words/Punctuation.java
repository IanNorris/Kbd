package kbd.words;

import java.util.Locale;

/** Context rules for the gap following a punctuation key. */
final class Punctuation {
    private static final String SPACING = ".,?!:;…";
    private static final String NUMERIC = ".,:";
    private static final String CLOSING = ")]}”’»";
    private static final String OPENING = "([{“‘«\"'";
    private static final String NEWLINES = "\n\r\u2028\u2029";

    private Punctuation() {}

    static boolean spacesAfter(String text) {
        return text != null && text.length() == 1 && SPACING.indexOf(text.charAt(0)) >= 0;
    }

    static boolean closes(String before, String text) {
        if (text.length() != 1) {
            return false;
        }
        char mark = text.charAt(0);
        return CLOSING.indexOf(mark) >= 0 || ((mark == '"' || mark == '\'') && hasOpenQuote(before, mark));
    }

    static boolean startsNewline(String text) {
        return NEWLINES.indexOf(text.charAt(0)) >= 0;
    }

    static boolean continuesNumber(String before, String text) {
        int punctuation = before.length() - 1;
        return punctuation > 0 && NUMERIC.indexOf(before.charAt(punctuation)) >= 0
                && Character.isDigit(before.codePointBefore(punctuation))
                && Character.isDigit(text.codePointAt(0));
    }

    static boolean insideAddress(String before, String text) {
        String token = lastToken(before).toLowerCase(Locale.ROOT);
        if (token.indexOf('@') > 0 || token.contains("://") || token.startsWith("www.")
                || token.startsWith("mailto:") || token.startsWith("tel:")) {
            return true;
        }
        // These markers identify an address before any of its later punctuation arrives.
        if (".".equals(text)) {
            return "www".equals(token);
        }
        return ":".equals(text) && ("http".equals(token) || "https".equals(token)
                || "ftp".equals(token) || "file".equals(token) || "mailto".equals(token) || "tel".equals(token));
    }

    private static String lastToken(String text) {
        int start = text.length();
        while (start > 0) {
            int codePoint = text.codePointBefore(start);
            if (Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint)) {
                break;
            }
            start -= Character.charCount(codePoint);
        }
        while (start < text.length() && OPENING.indexOf(text.charAt(start)) >= 0) {
            start++;
        }
        return text.substring(start);
    }

    private static boolean hasOpenQuote(String before, char quote) {
        boolean open = false;
        for (int index = 0; index < before.length(); index++) {
            char letter = before.charAt(index);
            if (NEWLINES.indexOf(letter) >= 0) {
                open = false;
            } else if (letter == quote && (quote == '"' || isSingleQuote(before, index, open))) {
                open = !open;
            }
        }
        return open;
    }

    private static boolean isSingleQuote(String text, int index, boolean open) {
        // A quote can open at a word boundary. Within a word it is an apostrophe.
        boolean afterWord = index > 0 && WordText.wordCharacter(text.codePointBefore(index));
        int next = index + 1;
        return !afterWord || (open && (next == text.length() || !WordText.wordCharacter(text.codePointAt(next))));
    }
}
