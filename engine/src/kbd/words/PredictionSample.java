package kbd.words;

import java.util.function.BiConsumer;

/** Track lengths only. The host supplies the confirmed suffix when Space succeeds. */
final class PredictionSample {
    private final BiConsumer<String, String> compare;
    private int letters;
    private int contextLength;

    PredictionSample(BiConsumer<String, String> compare) {
        this.compare = compare;
    }

    void reset() {
        letters = 0;
        contextLength = 0;
    }

    void confirm(Edit edit, boolean physicalLetter, String tail, int owned) {
        if (physicalLetter && edit.event == Edit.Event.NONE && edit.remove == 0) {
            if (edit.insert.length() == 2 && edit.insert.startsWith(" ")) {
                // The first letter after a completed suggestion carries its pending space.
                reset();
            } else if (edit.insert.length() != 1) {
                reset();
                return;
            }
            letters++;
            return;
        }
        if (edit.event != Edit.Event.WORD_COMMIT || edit.remove != 0 || !" ".equals(edit.insert)
                || letters == 0 || letters > WordLexicon.MAX_WORD_LENGTH || owned <= letters) {
            reset();
            return;
        }
        int end = tail.length() - edit.insert.length();
        int start = end - letters;
        if (start > 0 && !Character.isWhitespace(tail.charAt(start - 1))) {
            reset();
            return;
        }
        // Never pass pre-existing field text or a previous literal, pasted or dictated word.
        int contextStart = Math.max(tail.length() - owned, start - contextLength);
        String context = tail.substring(contextStart, start);
        compare.accept(context, tail.substring(start, end));
        contextLength = recentLength(tail, contextStart);
        letters = 0;
    }

    private static int recentLength(String tail, int start) {
        int boundary = tail.length() - 1;
        for (int i = 0; i < WordText.CONTEXT_WORDS; i++) {
            boundary = tail.lastIndexOf(' ', boundary - 1);
            if (boundary < start) return tail.length() - start;
        }
        return tail.length() - boundary - 1;
    }
}
