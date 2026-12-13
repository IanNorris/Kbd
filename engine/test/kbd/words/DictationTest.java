package kbd.words;

public final class DictationTest {
    public static void main(String[] args) {
        Predictor predictor = new Predictor();
        String initial = predictor.encode();
        Editor editor = new Editor(predictor, "example", false, true);
        assert editor.dictate("", "  Hello world  ").insert.equals("Hello world");
        assert editor.type("Hello world", "a").insert.equals(" a");
        assert editor.dictate("Hello", "world").insert.equals(" world");
        assert editor.type("Hello world", ",").insert.equals(", ");
        assert editor.dictate("Hello world, ", "friend").insert.equals("friend");
        assert editor.type("Hello world, friend", "\n").insert.equals("\n");
        assert editor.dictate("Hello\n", "Second line").insert.equals("Second line");
        assert editor.dictate("Hello", "!").insert.equals("!");
        assert editor.dictate("(", "test").insert.equals("test");
        assert editor.dictate("", " ").insert.isEmpty();
        assert editor.dictate("Hello", "there").event == Edit.Event.NONE;
        assert !editor.willUndoCompletion();
        assert editor.backspace("Hello there").remove == 1;
        assert predictor.encode().equals(initial);
        Editor literal = new Editor(predictor, "example", true, true);
        assert literal.dictate("", "secret").insert.isEmpty();
    }
}
