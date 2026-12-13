package kbd.words;

import java.util.Locale;

public final class TypingStatsTest {
    private static final int LEFT = 0;
    private static final int CENTRE = 1;
    private static final String SPACE = " ";
    private static final String ORIGINAL = "dont";
    private static final String CORRECTED = "don't";
    private static final String FIELD_ID = "example.stats";

    public static void main(String[] args) {
        automaticCorrections();
        suggestionTaps();
        resetsAndUntrackedEdits();
    }

    private static void automaticCorrections() {
        TypingStats stats = new TypingStats();
        Editor editor = editor();
        assert stats.correctionRate().equals("—");
        assert stats.overrideRate().equals("—");

        Edit correction = editor.type(ORIGINAL, SPACE);
        assert correction.insert.equals(CORRECTED + SPACE);
        stats.record(correction);
        Edit override = editor.backspace(CORRECTED + SPACE);
        assert override.insert.equals(ORIGINAL);
        stats.record(override);
        // A dismissed repair can be committed as typed without creating a second correction.
        stats.record(editor.type(ORIGINAL, SPACE));
        stats.record(editor.type(ORIGINAL + SPACE, SPACE));

        assert stats.words() == 2;
        assert stats.corrections() == 1;
        assert stats.overrides() == 1;
        assert stats.backspaces() == 0;
        assert stats.suggestionUndos() == 0;
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.FRANCE);
            assert stats.export().equals("kbd-typing-stats-1\n"
                    + "words=2\ncorrections=1\noverrides=1\nsuggestions=0\ntappedRepairs=0\nsuggestionUndos=0\n"
                    + "backspaces=0\nkeptSpellings=0\ncentreTaps=0\n"
                    + "correctionRate=50.0%\npaceProtected=0\noverrideRate=100.0%\n");
        } finally {
            Locale.setDefault(previous);
        }
    }

    private static void suggestionTaps() {
        TypingStats stats = new TypingStats();
        Editor editor = editor();
        Edit correction = editor.accept(ORIGINAL, CENTRE);
        assert correction.insert.equals(CORRECTED);
        stats.record(correction);
        stats.record(editor.backspace(CORRECTED));

        editor = editor();
        Edit kept = editor.accept(ORIGINAL, LEFT);
        assert kept.insert.equals(ORIGINAL);
        stats.record(kept);
        stats.record(editor.type(ORIGINAL, SPACE));

        editor = editor();
        Edit exact = editor.accept("hello", CENTRE);
        assert exact.insert.equals("hello");
        stats.record(exact);

        assert stats.words() == 3;
        assert stats.suggestions() == 3;
        assert stats.tappedRepairs() == 1;
        assert stats.suggestionUndos() == 1;
        assert stats.keptSpellings() == 1;
        assert stats.centreTaps() == 2;
        assert stats.correctionRate().equals("0.0%");
        assert stats.overrideRate().equals("—");
    }

    private static void resetsAndUntrackedEdits() {
        TypingStats stats = new TypingStats();
        Editor editor = editor();
        stats.record(editor.type(ORIGINAL, SPACE));
        editor.reset();
        stats.record(editor.backspace(CORRECTED + SPACE));

        stats.record(editor.type(ORIGINAL, SPACE));
        stats.record(editor.backspace("elsewhere"));
        stats.record(editor.deleteWord("elsewher"));
        stats.record(editor.redo(""));
        stats.record(editor.backspace(""));
        stats.record(editor.accept("", -1));
        stats.record(editor.type("", ""));
        stats.record(editor.type("example.net", SPACE));
        stats.record(editor.type("123", SPACE));

        assert stats.words() == 2;
        assert stats.corrections() == 2;
        assert stats.overrides() == 0;
        assert stats.backspaces() == 2;
        assert stats.suggestions() == 0;
        assert stats.suggestionUndos() == 0;
    }

    private static Editor editor() {
        return new Editor(new Predictor(), FIELD_ID, false, false);
    }
}
