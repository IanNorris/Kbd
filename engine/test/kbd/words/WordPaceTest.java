package kbd.words;

import java.util.Arrays;

public final class WordPaceTest {
    private static final String APP = "test.chat";
    private static final int CENTER = 1;
    private static final int NORMAL = 120;
    private static final int SLOW = 300;
    private static final String TYPO = "teh";

    public static void main(String[] args) {
        learnedSpeedChangesOnlyAutomaticEdits();
        pausesAndShortWords();
        acceptedPrefixesAndFailedEdits();
        skipInterruptedWords();
        protectedFields();
        repeatedSpelling();
    }

    private static Predictor trained(int gap) {
        Predictor predictor = new Predictor();
        Editor editor = new Editor(predictor, APP, false, true);
        String text = "";
        for (int i = 0; i < Predictor.PACE_WARMUP_WORDS; i++) {
            text = word(editor, text, "time", gap);
            text = apply(editor, text, editor.type(text, " "));
        }
        assert predictor.typicalGapMs() == gap;
        return Predictor.decode(predictor.encode());
    }

    private static void learnedSpeedChangesOnlyAutomaticEdits() {
        Predictor predictor = trained(NORMAL);
        String prior = predictor.encode();
        Editor editor = Editor.withPersonalHistory(predictor, APP);
        String typed = word(editor, "", TYPO, SLOW);
        assert editor.suggestions(typed)[CENTER].equals("the");
        Edit kept = editor.type(typed, " ");
        assert kept.event == Edit.Event.PACE_PROTECTED;
        String after = apply(editor, typed, kept);
        assert after.equals("teh ");
        assert !editor.willUndoCompletion();
        TypingStats stats = new TypingStats();
        stats.record(kept);
        assert stats.words() == 1 && stats.paceProtected() == 1 && stats.corrections() == 0;
        assert stats.export().contains("paceProtected=1\n");
        assert editor.backspace(after).event == Edit.Event.BACKSPACE;

        editor.reset();
        typed = word(editor, "", TYPO, SLOW);
        Edit tapped = editor.accept(typed, CENTER);
        assert tapped.event == Edit.Event.TAPPED_REPAIR;
        assert apply(editor, typed, tapped).equals("the");
        assert apply(editor, "the", editor.backspace("the")).equals(TYPO);
        assert prior.equals(predictor.encode());

        assert commit(predictor, TYPO, NORMAL).event == Edit.Event.AUTO_CORRECTION;
        assert commit(trained(SLOW), TYPO, SLOW).event == Edit.Event.AUTO_CORRECTION;
        assert commit(predictor, "im", SLOW).event == Edit.Event.AUTO_CORRECTION;
        assert commit(predictor, "well", NORMAL).event == Edit.Event.WORD_COMMIT;
        assert commit(new Predictor(), TYPO, SLOW).event == Edit.Event.AUTO_CORRECTION;
        Editor off = new Editor(predictor, APP, false, true);
        off.setAdaptivePace(false);
        typed = word(off, "", TYPO, SLOW);
        assert apply(off, typed, off.type(typed, " ")).equals("the ");
        assert prior.equals(predictor.encode());
    }

    private static void pausesAndShortWords() {
        Predictor predictor = trained(NORMAL);
        Editor editor = Editor.withPersonalHistory(predictor, APP);
        for (long gap : new long[]{10, 650, 5000, Integer.MAX_VALUE + 50L}) {
            editor.reset();
            String text = tap(editor, "", "t", 0);
            text = tap(editor, text, "e", gap);
            text = tap(editor, text, "h", gap + NORMAL);
            Edit edit = editor.type(text, " ", null, Float.NaN, Float.NaN, false, gap + 8000);
            assert edit.event == Edit.Event.AUTO_CORRECTION : gap;
        }
        WordPace pace = new WordPace();
        for (long instant : new long[]{0, 350, 480, 730, 900}) pace.tap("a", instant);
        assert pace.median("aaaaa") == 170;
        pace.clearWord();
        for (long instant : new long[]{0, 100, 100, 200}) pace.tap("a", instant);
        assert pace.median("aaaa") == WordPace.UNKNOWN;
    }

    private static void acceptedPrefixesAndFailedEdits() {
        Predictor predictor = new Predictor();
        predictor.addWord("Khionex");
        Editor editor = new Editor(predictor, APP, false, true);
        String prefix = word(editor, "", "khio", NORMAL);
        assert Arrays.asList(editor.suggestions(prefix)).contains("Khionex");
        Edit completion = editor.accept(prefix, CENTER);
        assert completion.insert.equals("Khionex");
        assert predictor.paceSamples() == 0;
        String text = apply(editor, prefix, completion);
        editor.confirmEdit(completion);
        assert predictor.paceSamples() == 1;
        text = word(editor, text, "time", NORMAL);
        assert text.equals("Khionex time");
        Edit failed = editor.type(text, " ");
        editor.reset();
        editor.confirmEdit(failed);
        assert predictor.paceSamples() == 1;
        String partial = word(editor, "ti", "me", NORMAL);
        apply(editor, partial, editor.type(partial, " "));
        assert predictor.paceSamples() == 1;
        editor.reset();
        apply(editor, "", editor.type("", "untimed"));
        apply(editor, "untimed", editor.type("untimed", " "));
        assert predictor.paceSamples() == 1;
    }

    private static void skipInterruptedWords() {
        Predictor predictor = new Predictor();
        Editor editor = new Editor(predictor, APP, false, true);
        String text = word(editor, "", "time", NORMAL);
        editor.interruptPace();
        apply(editor, text, editor.type(text, " "));
        editor.reset();
        text = word(editor, "", "tims", NORMAL);
        text = apply(editor, text, editor.backspace(text));
        text = tap(editor, text, "e", 500);
        apply(editor, text, editor.type(text, " "));
        editor.reset();
        text = word(editor, "", "time", NORMAL);
        editor.setLiteralWord(true);
        apply(editor, text, editor.type(text, " "));
        assert predictor.paceSamples() == 0;
    }

    private static void protectedFields() {
        Predictor predictor = trained(NORMAL);
        String prior = predictor.encode();
        Editor incognito = new Editor(predictor, APP, false, false);
        Editor address = new Editor(predictor, APP, false, true);
        address.setAddressMode(true);
        Editor literal = new Editor(predictor, APP, true, true);
        for (Editor editor : new Editor[]{incognito, address, literal}) {
            String typed = word(editor, "", TYPO, SLOW);
            Edit edit = editor.type(typed, " ");
            assert edit.event != Edit.Event.PACE_PROTECTED;
            apply(editor, typed, edit);
            assert prior.equals(predictor.encode());
        }
        Editor disabled = new Editor(predictor, APP, false, true);
        disabled.setAutoCorrect(false);
        String typed = word(disabled, "", TYPO, NORMAL);
        assert disabled.type(typed, " ").event == Edit.Event.WORD_COMMIT;
    }

    private static void repeatedSpelling() {
        Predictor predictor = trained(NORMAL);
        Editor editor = new Editor(predictor, APP, false, true);
        String typed = word(editor, "", TYPO, SLOW);
        String first = apply(editor, typed, editor.type(typed, " "));
        assert first.equals("teh ");
        String fast = word(editor, first, TYPO, NORMAL);
        assert editor.type(fast, " ").event == Edit.Event.AUTO_CORRECTION;
        assert predictor.rejectionCount() == 0;
        assert !predictor.learnedWords().contains(TYPO);
    }

    private static Edit commit(Predictor predictor, String spelling, int gap) {
        Editor editor = Editor.withPersonalHistory(predictor, APP);
        return editor.type(word(editor, "", spelling, gap), " ");
    }

    private static String word(Editor editor, String before, String spelling, int gap) {
        for (int i = 0; i < spelling.length(); i++) {
            before = tap(editor, before, spelling.substring(i, i + 1), (long) i * gap);
        }
        return before;
    }

    private static String tap(Editor editor, String before, String letter, long time) {
        return apply(editor, before, editor.type(before, letter, null, Float.NaN, Float.NaN, false, time));
    }

    private static String apply(Editor editor, String before, Edit edit) {
        editor.confirmEdit(edit);
        return before.substring(0, before.length() - edit.remove) + edit.insert;
    }
}
