package kbd.ime;

import static android.text.InputType.*;

public final class KeepNotesTest {
    private static final String KEEP = "com.google.android.keep";
    private static final int PLAIN = TYPE_CLASS_TEXT | TYPE_TEXT_FLAG_NO_SUGGESTIONS;
    private static final int BODY = PLAIN | TYPE_TEXT_FLAG_AUTO_CORRECT | TYPE_TEXT_FLAG_MULTI_LINE
        | TYPE_TEXT_FLAG_CAP_SENTENCES;

    public static void main(String[] args) {
        assert KeepNotes.needsSuggestions(KEEP, BODY);
        assert KeepNotes.needsSuggestions(KEEP, PLAIN | TYPE_TEXT_FLAG_CAP_SENTENCES);
        assert !KeepNotes.needsSuggestions(KEEP, PLAIN);
        assert !KeepNotes.needsSuggestions(KEEP, BODY & ~TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        assert !KeepNotes.needsSuggestions(null, BODY);
        assert !KeepNotes.needsSuggestions(KEEP + ".other", BODY);
        assert !KeepNotes.needsSuggestions(KEEP, (BODY & ~TYPE_MASK_CLASS) | TYPE_CLASS_NUMBER);
        for (int variation : new int[]{TYPE_TEXT_VARIATION_PASSWORD, TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            TYPE_TEXT_VARIATION_WEB_PASSWORD, TYPE_TEXT_VARIATION_EMAIL_ADDRESS, TYPE_TEXT_VARIATION_URI,
            TYPE_TEXT_VARIATION_FILTER}) {
            assert !KeepNotes.needsSuggestions(KEEP, BODY | variation);
        }
    }
}
