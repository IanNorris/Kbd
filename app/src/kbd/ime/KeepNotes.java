package kbd.ime;

import static android.text.InputType.*;

/** Keep marks prose as NO_SUGGESTIONS even when the same field requests AUTO_CORRECT. */
final class KeepNotes {
    private static final String PACKAGE = "com.google.android.keep";
    private static final int PROSE_FLAGS = TYPE_TEXT_FLAG_AUTO_CORRECT | TYPE_TEXT_FLAG_MULTI_LINE
        | TYPE_TEXT_FLAG_CAP_SENTENCES | TYPE_TEXT_FLAG_CAP_WORDS;

    private KeepNotes() {}

    static boolean needsSuggestions(String app, int type) {
        return PACKAGE.equals(app)
            && (type & TYPE_MASK_CLASS) == TYPE_CLASS_TEXT
            && (type & TYPE_MASK_VARIATION) == TYPE_TEXT_VARIATION_NORMAL
            && (type & TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0
            && (type & PROSE_FLAGS) != 0;
    }
}
