package kbd.words;

import java.util.ArrayDeque;

/** Estimates the difference between manual entry and confirmed Kbd actions. Holds no text. */
public final class KeystrokeSavings {
    private static final int TAP = 1;
    private static final int SPACE = -1; // One manually typed separator at the end of the word.
    private static final int MAX_RETYPE_KEYS = 32;

    private final ArrayDeque<Integer> manualWord = new ArrayDeque<>();
    private int owned;
    private boolean pendingGap;
    private int discardedTaps;
    private int deleteTaps;
    private boolean deletedLetter;
    private boolean countedHold;
    private Undo undo;

    public int type(String before, Edit edit, String key) {
        alignLength(before);
        if (edit.event == Edit.Event.AUTO_CORRECTION) return assist(before, edit);
        if (undo != null) manualWord.clear();
        undo = null;

        // An offered gap counts once a later action uses it. Pressing Space explicitly pays for it.
        boolean addedCharacter = edit.insert.length() == key.length() + 1;
        boolean suppliedGap = addedCharacter && edit.insert.charAt(0) == ' ' && edit.insert.endsWith(key);
        boolean advancesPastGap = pendingGap && edit.remove == 0 && !edit.insert.isEmpty();
        int saved = !" ".equals(key) && (suppliedGap || advancesPastGap) ? TAP : 0;
        pendingGap = addedCharacter && edit.insert.charAt(key.length()) == ' ' && edit.insert.startsWith(key);
        updateOwnership(edit);

        if (letters(key)) {
            if (deletedLetter) saved -= discardedTaps + deleteTaps;
            if (suppliedGap || advancesPastGap || (!manualWord.isEmpty() && manualWord.peekLast() == SPACE)) {
                manualWord.clear();
            }
            if (manualWord.size() == MAX_RETYPE_KEYS) manualWord.removeFirst();
            manualWord.addLast(key.length());
        } else if (" ".equals(key) && edit.insert.equals(key) && !manualWord.isEmpty()
                && manualWord.peekLast() != SPACE) {
            manualWord.addLast(SPACE);
        } else {
            manualWord.clear();
        }
        clearRetype();
        return saved;
    }

    public int accept(String before, Edit edit) {
        alignLength(before);
        return assist(before, edit);
    }

    private int assist(String before, Edit edit) {
        if (undo != null) manualWord.clear();
        boolean eligible = !Punctuation.insideAddress(before, edit.insert);
        int saved = 0;
        if (eligible && edit.remove <= owned) {
            int removed = before.codePointCount(before.length() - edit.remove, before.length());
            saved = edit.insert.codePointCount(0, edit.insert.length()) - removed - TAP;
            if (pendingGap && edit.remove == 0) saved += TAP;
        }
        undo = new Undo(saved, eligible, owned, pendingGap);
        pendingGap = false;
        updateOwnership(edit);
        clearRetype();
        return saved;
    }

    public int backspace(String before, Edit edit) {
        alignLength(before);
        if (edit.event == Edit.Event.SUGGESTION_UNDO || edit.event == Edit.Event.AUTO_OVERRIDE) {
            Undo previous = undo;
            undo = null;
            if (previous == null) {
                resetContext();
                return 0;
            }
            owned = previous.owned;
            pendingGap = previous.pendingGap;
            // The original input is back. Remove the gain and charge the original action and Undo.
            return previous.eligible ? -previous.saved - 2 * TAP : 0;
        }
        remove(edit, false);
        return 0;
    }

    public void deleteWord(String before, Edit edit) {
        alignLength(before);
        remove(edit, true);
    }

    private void remove(Edit edit, boolean held) {
        if (undo != null) manualWord.clear();
        undo = null;
        pendingGap = false;
        updateOwnership(edit);
        if (!edit.insert.isEmpty()) {
            manualWord.clear();
            clearRetype();
            return;
        }
        int remaining = edit.remove;
        while (remaining > 0 && !manualWord.isEmpty()) {
            int units = manualWord.removeLast();
            deletedLetter |= units != SPACE;
            discardedTaps += TAP;
            remaining -= Math.abs(units);
        }
        if (remaining > 0) {
            // Deleting beyond the recent word looks like revision. Ignore it as a typo signal.
            clearRetype();
        } else if (edit.remove != 0 && (!held || !countedHold)) {
            deleteTaps += TAP;
            countedHold = held;
        }
    }

    public void finishDelete() { countedHold = false; }

    public void resetContext() {
        owned = 0;
        pendingGap = false;
        undo = null;
        manualWord.clear();
        clearRetype();
    }

    private void clearRetype() {
        discardedTaps = 0;
        deleteTaps = 0;
        deletedLetter = false;
        countedHold = false;
    }

    private void alignLength(String before) { owned = Math.min(owned, before.length()); }

    private static boolean letters(String key) {
        for (int offset = 0; offset < key.length();) {
            int codePoint = key.codePointAt(offset);
            if (!Character.isLetter(codePoint)) return false;
            offset += Character.charCount(codePoint);
        }
        return !key.isEmpty();
    }

    private void updateOwnership(Edit edit) {
        owned = Math.min(Editor.CONTEXT_LIMIT, Math.max(0, owned - edit.remove) + edit.insert.length());
    }

    private static final class Undo {
        final int saved;
        final boolean eligible;
        final int owned;
        final boolean pendingGap;

        Undo(int saved, boolean eligible, int owned, boolean pendingGap) {
            this.saved = saved;
            this.eligible = eligible;
            this.owned = owned;
            this.pendingGap = pendingGap;
        }
    }
}
