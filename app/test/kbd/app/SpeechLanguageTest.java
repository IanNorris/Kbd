package kbd.app;

import java.util.List;
import java.util.Locale;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static kbd.app.SpeechLanguage.*;

public final class SpeechLanguageTest {
    public static void main(String[] args) {
        List<String> uk = asList("en-GB");
        List<String> none = emptyList();
        assert find(Locale.UK, asList("en_gb"), uk, uk) == READY;
        assert find(Locale.UK, asList("en-US"), uk, uk) == PENDING;
        assert find(Locale.UK, asList("fr-FR"), none, uk) == AVAILABLE;
        assert find(Locale.UK, none, none, asList("en-US")) == UNKNOWN;
        assert find(Locale.UK, asList("en"), none, none) == READY;
        assert find(Locale.UK, none, none, none) == UNKNOWN;
    }
}
