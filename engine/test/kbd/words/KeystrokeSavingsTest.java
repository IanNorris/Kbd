package kbd.words;

import java.util.Map;

public final class KeystrokeSavingsTest {
    public static void main(String[] args) {
        completionsAndUndo();
        automaticCorrections();
        confirmedEditorActions();
        suppliedSpaces();
        manualMistypes();
        unrelatedDeletion();
        savedAppTotals();
    }

    private static void completionsAndUndo() {
        KeystrokeSavings meter = new KeystrokeSavings();
        letter(meter, "", "g");
        int completion = meter.accept("g", new Edit(1, "good morning", Edit.Event.SUGGESTION));
        assert completion == 10;
        int undo = meter.backspace("good morning", new Edit(12, "g", Edit.Event.SUGGESTION_UNDO));
        assert completion + undo == -2;
        assert meter.backspace("g", new Edit(1, "", Edit.Event.SUGGESTION_UNDO)) == 0;

        meter = new KeystrokeSavings();
        assert meter.accept("", new Edit(0, "🌿\nNew day", Edit.Event.SUGGESTION)) == 8;
        assert meter.type("🌿\nNew day", new Edit(0, " a"), "a") == 1;

        meter = new KeystrokeSavings();
        assert meter.accept("pre-existing", new Edit(8, "existing content", Edit.Event.SUGGESTION)) == 0;
        assert meter.accept("https://ex", new Edit(0, "ample.com", Edit.Event.SUGGESTION)) == 0;
    }

    private static void automaticCorrections() {
        KeystrokeSavings meter = new KeystrokeSavings();
        letter(meter, "", "a");
        letter(meter, "a", "c");
        letter(meter, "ac", "u");
        assert meter.type("acu", new Edit(3, "anew ", Edit.Event.AUTO_CORRECTION), " ") == 1;
        assert meter.backspace("anew ", new Edit(5, "acu", Edit.Event.AUTO_OVERRIDE)) == -3;
        assert meter.backspace("acu", new Edit(1, "", Edit.Event.BACKSPACE)) == 0;
        assert meter.type("ac", new Edit(0, "t"), "t") == -2;
    }

    private static void confirmedEditorActions() {
        Editor editor = new Editor(new Predictor(), "test.ime", false, true);
        KeystrokeSavings meter = new KeystrokeSavings();
        assert meter.type("", editor.type("", "i"), "i") == 0;
        assert editor.followsEdit("i");
        assert meter.type("i", editor.type("i", "m"), "m") == 0;
        Edit correction = editor.type("im", " ");
        assert correction.insert.equals("I'm ");
        assert meter.type("im", correction, " ") == 1;
        assert meter.backspace("I'm ", editor.backspace("I'm ")) == -3;
        assert !editor.followsEdit("external edit");
    }

    private static void suppliedSpaces() {
        KeystrokeSavings meter = new KeystrokeSavings();
        assert meter.type("Okay", new Edit(0, ". "), ".") == 0;
        assert meter.type("Okay. ", new Edit(1, "! "), "!") == 0;
        assert meter.type("Okay! ", new Edit(0, "N"), "N") == 1;
        assert meter.type("Okay! N", new Edit(0, ", "), ",") == 0;
        assert meter.type("Okay! N, ", Edit.NONE, " ") == 0;
        letter(meter, "Okay! N, ", "y");

        assert meter.type("Okay! N, y", new Edit(0, ". "), ".") == 0;
        assert meter.type("Okay! N, y. ", new Edit(1, "\n"), "\n") == 0;
        letter(meter, "Okay! N, y.\n", "N");
    }

    private static void manualMistypes() {
        KeystrokeSavings meter = new KeystrokeSavings();
        letter(meter, "", "h");
        letter(meter, "h", "t");
        letter(meter, "ht", "e");
        assert meter.backspace("hte", new Edit(1, "", Edit.Event.BACKSPACE)) == 0;
        assert meter.backspace("ht", new Edit(1, "", Edit.Event.BACKSPACE)) == 0;
        assert meter.type("h", new Edit(0, "e"), "e") == -4;
        letter(meter, "he", "r");

        meter = new KeystrokeSavings();
        letter(meter, "", "h");
        letter(meter, "h", "t");
        letter(meter, "ht", "e");
        meter.deleteWord("hte", new Edit(1, "", Edit.Event.DELETE_WORD));
        meter.deleteWord("ht", new Edit(1, "", Edit.Event.DELETE_WORD));
        meter.finishDelete();
        assert meter.type("h", new Edit(0, "e"), "e") == -3;

        meter = new KeystrokeSavings();
        letter(meter, "", "x");
        assert meter.type("x", new Edit(0, " ", Edit.Event.WORD_COMMIT), " ") == 0;
        assert meter.backspace("x ", new Edit(1, "", Edit.Event.BACKSPACE)) == 0;
        assert meter.backspace("x", new Edit(1, "", Edit.Event.BACKSPACE)) == 0;
        assert meter.type("", new Edit(0, "a"), "a") == -4;
    }

    private static void unrelatedDeletion() {
        KeystrokeSavings meter = new KeystrokeSavings();
        assert meter.backspace("external", new Edit(1, "", Edit.Event.BACKSPACE)) == 0;
        letter(meter, "externa", "l");
        assert meter.backspace("external", new Edit(1, "", Edit.Event.BACKSPACE)) == 0;
        assert meter.backspace("externa", new Edit(1, "", Edit.Event.BACKSPACE)) == 0;
        letter(meter, "extern", "a");
        assert meter.backspace("externa", new Edit(1, "", Edit.Event.BACKSPACE)) == 0;
        meter.resetContext();
        letter(meter, "other ", "l");
    }

    private static void savedAppTotals() {
        AppSavings apps = new AppSavings();
        apps.add(null, 10);
        apps.add("invalid app", 20);
        apps.add("test.one", -7);
        apps.add("test.one", 2);
        apps.add("test.two", 6);
        Map<String, Long> saved = AppSavings.decode(apps.encode()).snapshot();
        assert saved.size() == 2;
        assert saved.get("test.one") == -5;
        assert saved.get("test.two") == 6;
        for (int index = 0; index < InsightCounts.MAX_APPS; index++) apps.add("test.item" + index, index);
        assert apps.snapshot().size() == InsightCounts.MAX_APPS;
        assert !apps.snapshot().containsKey("test.one");
    }

    private static void letter(KeystrokeSavings meter, String before, String key) {
        assert meter.type(before, new Edit(0, key), key) == 0;
    }
}
