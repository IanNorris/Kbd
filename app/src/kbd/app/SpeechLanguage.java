package kbd.app;

import java.util.List;
import java.util.Locale;

enum SpeechLanguage {
    READY("This language is installed for offline dictation."),
    PENDING("Android has scheduled the language download."),
    AVAILABLE("Android can download this offline language. The download may use mobile data."),
    UNKNOWN("The service does not list this language for offline dictation.");

    final String message;

    SpeechLanguage(String message) { this.message = message; }

    static SpeechLanguage find(Locale target, List<String> installed, List<String> pending, List<String> available) {
        if (includes(installed, target)) return READY;
        if (includes(pending, target)) return PENDING;
        if (includes(available, target)) return AVAILABLE;
        return UNKNOWN;
    }

    private static boolean includes(List<String> languages, Locale target) {
        for (String language : languages) {
            Locale other = Locale.forLanguageTag(language.replace('_', '-'));
            if (other.getLanguage().isEmpty()) continue;
            if (other.equals(target.stripExtensions()) || other.toLanguageTag().equals(target.getLanguage())) return true;
        }
        return false;
    }
}
