package kbd.words;

public final class CompletionStepsTest {
    public static void main(String[] args) {
        assert steps("comp", "computer") == 4;
        assert steps("we", "we can go") == 7;
        assert steps("", " go") == 3;
        assert steps("hello", "hello") == 1;
        assert steps("a", "a😀") == 1;
        assert new Edit(4, "Tom", Edit.Event.TAPPED_REPAIR).completionSteps("call atom") == 1;
        assert new Edit(0, "x").completionSteps("") == 0;
        assert Edit.NONE.completionSteps("") == 0;
    }

    private static int steps(String replaced, String insert) {
        return new Edit(replaced.length(), insert, Edit.Event.SUGGESTION).completionSteps(replaced);
    }
}
