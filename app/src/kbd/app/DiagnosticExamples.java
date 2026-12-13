package kbd.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import kbd.diagnostics.RetypeExamples;

/** Only the individual words the tester explicitly keeps survive the review. */
final class DiagnosticExamples {
    private static final String WORDS = "examples";
    private static final int MAX_SAVED = RetypeExamples.MAX_EXAMPLES;
    private final SharedPreferences store;
    private final Ui ui;

    DiagnosticExamples(Setup activity) {
        store = activity.getSharedPreferences("diagnostic-examples", Context.MODE_PRIVATE);
        ui = new Ui(activity);
    }

    private List<String> saved() {
        List<String> words = new ArrayList<>();
        for (String word : store.getString(WORDS, "").split("\n")) {
            if (RetypeExamples.valid(word) && words.size() < MAX_SAVED) words.add(word);
        }
        return words;
    }

    void prompts(LinearLayout body, Consumer<String> start, Runnable refresh) {
        List<String> words = saved();
        if (words.isEmpty()) return;
        ui.add(body, ui.label("Try a saved word", 20, Ui.TEXT), 20);
        ui.add(body, ui.label("Choose a word to start recording. That prompt is included in the export.", 14, Ui.MUTED), 6);
        for (String word : words) {
            ui.add(body, ui.button("Record  ·  " + word, false, () -> start.accept(word)), 6);
        }
        ui.add(body, ui.button("Clear saved words", false, () -> {
            store.edit().remove(WORDS).apply();
            refresh.run();
        }), 12);
    }

    void choices(LinearLayout body, List<String> candidates) {
        if (candidates.isEmpty()) return;
        ui.add(body, ui.label("Possible retries", 19, Ui.TEXT), 12);
        ui.add(body, ui.label("Tap to save a word for another test. Only the last " + MAX_SAVED
            + " you choose stay on this device.", 14, Ui.MUTED), 4);
        for (String word : candidates) {
            if (!RetypeExamples.valid(word)) continue;
            String label = (saved().contains(word) ? "Forget" : "Keep") + "  ·  " + word;
            ui.add(body, ui.button(label, false, () -> {
                toggle(word);
                body.removeAllViews();
                choices(body, candidates);
            }), 4);
        }
    }

    private void toggle(String word) {
        List<String> words = saved();
        if (!words.remove(word)) words.add(0, word);
        if (words.size() > MAX_SAVED) words.remove(words.size() - 1);
        store.edit().putString(WORDS, String.join("\n", words)).apply();
    }
}
