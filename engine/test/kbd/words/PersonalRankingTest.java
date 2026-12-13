package kbd.words;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class PersonalRankingTest {
    private static final String APP = "example.chat";
    private static final int CENTER = 1;
    private static final int REPETITIONS = 4;

    public static void main(String[] args) {
        budgetAndRecency();
        openingsAndInitials();
        repeatedContext();
        frozenHistory();
    }

    private static void budgetAndRecency() {
        LanguageModel model = new LanguageModel(2);
        model.set("", "red", 1);
        model.set("", "green", 1);
        model.observe(Collections.singletonList("sun"), "red");
        model.observe(Collections.singletonList("sky"), "blue");
        assert model.terms("").size() == 2;
        assert !model.terms("").containsKey("green");
        assert model.terms("sun").containsKey("red");
        assert model.terms("sky").containsKey("blue");
        model.terms("sun");
        model.observe(Collections.singletonList("sea"), "green");
        assert model.terms("sun").isEmpty();
        assert model.terms("sky").containsKey("blue");
        assert model.terms("sea").containsKey("green");
    }

    private static void openingsAndInitials() {
        Predictor predictor = new Predictor();
        for (int i = 0; i < REPETITIONS; i++) predictor.learn(APP, Collections.emptyList(), "zernap");
        predictor.learn(APP, Collections.emptyList(), "z");
        Predictor restored = Predictor.decode(predictor.encode());
        assert restored.encode().equals(predictor.encode());
        Editor reader = Editor.withPersonalHistory(restored, APP);
        assert Arrays.asList(reader.suggestions("")).contains("Zernap");
        assert reader.suggestions("z")[CENTER].equals("zernap");
        assert !Arrays.asList(new Editor(restored, APP, false, false).suggestions("")).contains("Zernap");
    }

    private static void repeatedContext() {
        Predictor predictor = new Predictor();
        List<String> context = Collections.singletonList("quiet");
        Editor reader = Editor.withPersonalHistory(predictor, APP);
        predictor.learn(APP, context, "orchard");
        assert !reader.suggestions("quiet ")[CENTER].equals("orchard");
        for (int i = 1; i < REPETITIONS; i++) predictor.learn(APP, context, "orchard");
        assert reader.suggestions("quiet ")[CENTER].equals("orchard");
        assert reader.suggestions("quiet or")[CENTER].equals("or");
    }

    private static void frozenHistory() {
        Predictor predictor = new Predictor();
        predictor.learn(APP, Collections.emptyList(), "teh");
        String prior = predictor.encode();
        Editor reader = Editor.withPersonalHistory(predictor, APP);
        assert reader.type("teh", " ").insert.equals(" ");
        reader.type("teh ", "privateexample");
        reader.type("teh privateexample", " ");
        reader.type("teh privateexample ", "x");
        assert predictor.encode().equals(prior);
        assert new Editor(predictor, APP, false, false).type("teh", " ").insert.equals("the ");
    }
}
