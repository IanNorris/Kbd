package kbd.cli;

/** Finds ordinary ASCII word spans in locally extracted prose. */
final class EnglishTokens {
    private static final int MAX_WORD_LENGTH = 48;

    private EnglishTokens() {}

    interface Consumer {
        void accept(String text, int start, int end);
    }

    static void each(String line, Consumer consumer) {
        int start = -1;
        boolean ordinary = true;
        for (int index = 0; index < line.length();) {
            int codePoint = line.codePointAt(index);
            int next = index + Character.charCount(codePoint);
            if (asciiLetter(codePoint)) {
                if (start < 0) start = index;
            } else if (wordPart(codePoint) || (start >= 0 && joined(line, codePoint, next))) {
                if (start < 0) start = index;
                ordinary = false;
            } else if (start >= 0) {
                observeWord(line, start, index, ordinary, consumer);
                start = -1;
                ordinary = true;
            }
            index = next;
        }
        if (start >= 0) observeWord(line, start, line.length(), ordinary, consumer);
    }

    private static void observeWord(String line, int start, int end, boolean ordinary,
                                    Consumer consumer) {
        int length = end - start;
        if (!ordinary || length > MAX_WORD_LENGTH) return;
        // Single-letter English words are useful. Isolated initials and algebraic labels are not.
        int first = line.charAt(start) | 0x20;
        if (length > 1 || first == 'a' || first == 'i') consumer.accept(line, start, end);
    }

    private static boolean asciiLetter(int codePoint) {
        int folded = codePoint | 0x20;
        return folded >= 'a' && folded <= 'z';
    }

    private static boolean wordPart(int codePoint) {
        if (codePoint < 128) {
            return asciiLetter(codePoint) || (codePoint >= '0' && codePoint <= '9') || codePoint == '_';
        }
        int type = Character.getType(codePoint);
        return Character.isLetterOrDigit(codePoint) || type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK || type == Character.ENCLOSING_MARK;
    }

    private static boolean joined(String line, int codePoint, int next) {
        if (next >= line.length()) return false;
        switch (codePoint) {
            case '\'':
            case '’':
            case '-':
            case '‐':
            case '‑':
            case '.':
            case '@':
            case '\\':
                return wordPart(line.codePointAt(next));
            case '/':
                return line.charAt(next) == '/' || wordPart(line.codePointAt(next));
            case ':':
                return line.startsWith("//", next);
            default:
                return false;
        }
    }
}
