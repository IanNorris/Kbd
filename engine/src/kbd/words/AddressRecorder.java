package kbd.words;

/** Tracks only the current token from successful keyboard edits, never the host's existing text. */
public final class AddressRecorder {
    private static final String TERMINATORS = ",;!()[]{}<>\"";
    private final AddressBook book;
    private final StringBuilder token = new StringBuilder();
    private boolean skip;
    private boolean inPath;

    public AddressRecorder(AddressBook book) {
        this.book = book;
    }

    public void reset() {
        token.setLength(0);
        skip = false;
        inPath = false;
    }

    public void finish() {
        if (!skip && (token.indexOf(".") >= 0 || token.indexOf("@") >= 0)) {
            book.remember(token.toString());
        }
        reset();
    }

    public void record(String before, Edit edit) {
        if (!inPath) align(before, edit.remove);
        for (int i = 0; i < edit.insert.length(); i++) append(edit.insert.charAt(i));
    }

    private void align(String before, int removed) {
        if (removed > token.length() || !before.endsWith(token.toString())) reset();
        else token.setLength(token.length() - removed);
        int start = before.length() - removed;
        if (token.length() == 0 && start > 0 && !separator(before.charAt(start - 1))) skip = true;
    }

    private void append(char c) {
        if (inPath) {
            // A mailbox in a query parameter is not a new typed address.
            if (Character.isWhitespace(c)) reset();
        } else if (startsPath(c)) {
            finish();
            inPath = true;
        } else if (separator(c)) {
            finish();
        } else if (token.length() >= Editor.CONTEXT_LIMIT) {
            skip = true;
        } else if (!skip) {
            token.append(c);
        }
    }

    private boolean startsPath(char c) {
        if (c == '?' || c == '#') return true;
        if (c != '/') return false;
        return token.indexOf(".") >= 0 || token.indexOf("@") >= 0;
    }

    private static boolean separator(char c) {
        return Character.isWhitespace(c) || TERMINATORS.indexOf(c) >= 0;
    }
}
