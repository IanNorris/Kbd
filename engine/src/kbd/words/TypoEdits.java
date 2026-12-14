package kbd.words;

import java.util.function.BiConsumer;

/** Recognizes a manual correction of the last word typed in this editor. */
final class TypoEdits {
    private static final String SPACE = " ";
    private String word = "";
    private String original = "";
    private boolean separated;
    private boolean emptyContext;
    private Edit pending;
    private String observedOriginal = "";

    void type(String before, String text, Edit edit) {
        align(before);
        if (SPACE.equals(text)) {
            if (edit.event != Edit.Event.WORD_COMMIT || edit.remove != 0 || !SPACE.equals(edit.insert)
                    || separated || word.isEmpty() || !matchesWord(before)) {
                reset();
                return;
            }
            if (PersonalTypos.validPair(original, word)) observedOriginal = original;
            original = "";
            separated = true;
            pending = edit;
            return;
        }
        if (text.length() != 1 || !WordText.ordinaryAsciiCase(text) || edit.remove != 0
                || (!edit.insert.equals(text) && !edit.insert.equals(SPACE + text))) {
            reset();
            return;
        }
        if (separated || edit.insert.length() > text.length()) reset();
        String typed = word + text;
        String result = before + edit.insert;
        // A token can start in host text or in a suggestion. Track only fully typed words.
        if (!WordText.ordinaryAsciiCase(typed) || !WordText.prefix(result).equals(typed)
                || !WordText.ordinaryPrefix(result, typed)) {
            reset();
            return;
        }
        word = typed;
        pending = edit;
    }

    void delete(String before, Edit edit) {
        align(before);
        int spaces = separated ? SPACE.length() : 0;
        if (word.isEmpty() || edit.remove > word.length() + spaces || !matchesWord(before)) {
            reset();
            return;
        }
        int letters = edit.remove - spaces;
        if (letters > 0) {
            if (original.isEmpty()) original = word;
            word = word.substring(0, word.length() - letters);
        }
        separated = false;
        emptyContext = before.length() == edit.remove;
        pending = edit;
    }

    private boolean matchesWord(String before) {
        if (separated && !before.endsWith(SPACE)) return false;
        String context = separated ? before.substring(0, before.length() - SPACE.length()) : before;
        return WordText.prefix(context).equals(word) && WordText.ordinaryPrefix(context, word);
    }

    private void align(String before) {
        if (pending != null || (emptyContext && !before.isEmpty())) reset();
        emptyContext = false;
    }

    void confirm(Edit edit, BiConsumer<String, String> observe) {
        if (pending != edit) return;
        pending = null;
        if (!observedOriginal.isEmpty()) {
            observe.accept(observedOriginal, word);
            observedOriginal = "";
        }
    }

    void reset() {
        word = "";
        original = "";
        separated = false;
        emptyContext = false;
        pending = null;
        observedOriginal = "";
    }
}
