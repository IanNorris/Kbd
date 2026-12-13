package kbd.words;

/** Completion ranges for identifiers and the address under the cursor. */
final class JoinedToken {
    private static final String ADDRESS_MARKS = "_.-+@:/?=&%#~";
    // Rank the common suffixes first when there is no history for this host.
    private static final String[] TLDS = {
            ".com", ".co.uk", ".org", ".net", ".edu", ".gov", ".io", ".co", ".uk", ".de", ".ca",
            ".au", ".me", ".info", ".dev", ".app", ".tech", ".ai", ".us", ".xyz", ".eu",
            ".fr", ".jp", ".in", ".nz"
    };
    private static final int[] RANKED_SLOTS = {1, 0, 2};
    private static final String NON_SENTENCE_CONTEXT = "_";
    private static final String[] NO_MATCHES = {};

    private final String token;
    private final boolean address;
    private final int segmentStart;
    private final int at;
    private final int tldStart;
    private final String[] history;

    private JoinedToken(String token, boolean address, int segmentStart, int at, int tldStart,
                        String[] history) {
        this.token = token;
        this.address = address;
        this.segmentStart = segmentStart;
        this.at = at;
        this.tldStart = tldStart;
        this.history = history;
    }

    static JoinedToken find(String before, boolean addressMode, int shiftedSegment, AddressBook book) {
        String token = before.substring(start(before));
        String folded = WordText.fold(token);
        int at = token.lastIndexOf('@');
        int scheme = token.indexOf("://");
        boolean obviousAddress = at >= 0 || scheme >= 0 || folded.startsWith("www.")
                || folded.startsWith("mailto:");
        String[] history = NO_MATCHES;
        if (book != null && (addressMode || obviousAddress || token.indexOf('.') > 0)) {
            history = book.matches(token);
        }
        if (addressMode || obviousAddress || history.length > 0) {
            int authorityStart = scheme < 0 ? 0 : scheme + 3;
            if (folded.startsWith("mailto:")) authorityStart = "mailto:".length();
            if (hasPathOrQuery(token, authorityStart)) {
                return new JoinedToken(token, true, token.length(), -1, -1, history);
            }
            int hostStart = Math.max(at + 1, authorityStart);
            int labelStart = hostStart;
            if (folded.startsWith("www.", hostStart)) labelStart += "www.".length();
            int dot = token.lastIndexOf('.');
            int tldStart = dot > labelStart ? dot : -1;
            labelStart = Math.max(labelStart, dot + 1);
            int label = Math.max(labelStart, token.lastIndexOf('-') + 1);
            int segment = segmentStart(token, Math.max(label, shiftedSegment));
            return new JoinedToken(token, true, segment, at, tldStart, history);
        }
        if (!identifier(token)) return null;
        int segment = segmentStart(token, Math.max(0, shiftedSegment));
        return segment == 0 ? null : new JoinedToken(token, false, segment, -1, -1, history);
    }

    boolean isKnownWord(Predictor predictor, boolean personal) {
        return !address && predictor.isKnownWord(token, personal);
    }

    static boolean continuesAddressWithDot(String before, String punctuation, AddressBook book) {
        if (!".".equals(punctuation)) return false;
        String token = before.substring(start(before));
        return token.startsWith("@") || (book != null && !token.isEmpty()
                && book.matches(token + punctuation).length > 0);
    }

    static int shiftPosition(String before) {
        String token = before.substring(start(before));
        // Addresses already have their own boundaries. Keep an explicit Shift within their last label.
        int delimiter = Math.max(token.lastIndexOf('.'), Math.max(token.lastIndexOf('@'),
                Math.max(token.lastIndexOf('/'), token.lastIndexOf('-'))));
        return identifier(token.substring(delimiter + 1)) ? token.length() : -1;
    }

    static int start(String before) {
        int position = before.length();
        while (position > 0) {
            int character = before.codePointBefore(position);
            if (!identifierCharacter(character) && ADDRESS_MARKS.indexOf(character) < 0) break;
            position -= Character.charCount(character);
        }
        return position;
    }

    private static boolean identifier(String token) {
        return !token.isEmpty() && token.codePoints().allMatch(JoinedToken::identifierCharacter);
    }

    private static boolean identifierCharacter(int character) {
        return character == '_' || Character.isLetterOrDigit(character)
                || Character.getType(character) == Character.NON_SPACING_MARK
                || Character.getType(character) == Character.COMBINING_SPACING_MARK;
    }

    private static boolean hasPathOrQuery(String token, int start) {
        for (int index = start; index < token.length(); index++) {
            if ("/?#".indexOf(token.charAt(index)) >= 0) return true;
        }
        return false;
    }

    private static int segmentStart(String token, int start) {
        int segment = start;
        int prior = -1;
        for (int index = start; index < token.length();) {
            int character = token.codePointAt(index);
            int next = index + Character.charCount(character);
            if (character == '_') {
                segment = next;
            } else if (index > segment && Character.isUpperCase(character)
                    && (Character.isLowerCase(prior) || Character.isDigit(prior)
                    || (Character.isUpperCase(prior) && next < token.length()
                    && Character.isLowerCase(token.codePointAt(next))))) {
                segment = index;
            }
            prior = character;
            index = next;
        }
        return segment;
    }

    Options options(Predictor predictor, String appId, boolean personal, AddressBook book) {
        Options result = new Options(token);
        int historyStart = tldStart >= 0 ? tldStart : Math.max(at, 0);
        for (String match : history) {
            if (match.regionMatches(true, 0, token, 0, token.length())) {
                result.add(historyStart, match.substring(historyStart));
            }
        }
        if (tldStart >= 0) {
            for (String tld : TLDS) result.add(tldStart, tld);
        }
        String prefix = token.substring(segmentStart);
        if (!prefix.isEmpty() && result.hasRoom()) {
            if (prefix.codePoints().allMatch(Character::isLetter)) {
                // A dismissed repair asks the ordinary ranker for completions only.
                String[] words = predictor.suggestions(appId, personal, NON_SENTENCE_CONTEXT,
                        prefix, new TouchWord(), true).slots;
                for (int slot : RANKED_SLOTS) {
                    String word = words[slot];
                    if (word.length() > prefix.length() && word.codePoints().allMatch(Character::isLetter)) {
                        String candidate = WordText.matchCase(WordText.fold(word), prefix, false);
                        result.add(segmentStart, candidate);
                    }
                }
            }
            if (!address) {
                int exactStart = result.hasOffers() ? segmentStart : 0;
                result.add(exactStart, token.substring(exactStart));
            }
        }
        return result;
    }

    static final class Options {
        final String[] slots = {"", "", ""};
        final int[] remove = new int[RANKED_SLOTS.length];
        private final String token;
        private int count;

        Options(String token) {
            this.token = token;
        }

        boolean hasRoom() { return count < RANKED_SLOTS.length; }
        boolean hasOffers() { return count > 0; }

        void add(int start, String choice) {
            int length = token.length() - start;
            if (!hasRoom() || choice.isEmpty() || !choice.regionMatches(true, 0, token, start, length)) return;
            String extension = choice.substring(length);
            for (int rank = 0; rank < count; rank++) {
                int slot = RANKED_SLOTS[rank];
                if (slots[slot].substring(remove[slot]).equals(extension)) return;
            }
            int index = RANKED_SLOTS[count++];
            slots[index] = token.substring(start) + extension;
            remove[index] = length;
        }
    }
}
