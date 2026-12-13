package kbd.spatial;

import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;

public final class SpatialTest {
    public static void main(String[] args) {
        stockGeometry();
        anchorFit();
        personalizedRecognition();
        visibleProgress();
        omissionsDoNotShiftLabels();
        duplicateTapRemainsAmbiguous();
        backspaceRepairs();
        immediateRepairDuringNormalTyping();
        replayIsReadOnly();
        questionMarkPreservesPickerAction();
        practiceUsesHeldOutPrompts();
        focusedPracticePreservesPreviousLearning();
        System.out.println("Spatial tests passed");
    }

    private static void stockGeometry() {
        SpatialModel clean = new SpatialModel();
        for (KeyLayout.Key key : KeyLayout.keys()) {
            equal(key.name, clean.predict(key.centerX(), key.centerY()));
        }
        equal(null, SpatialModel.baseline(0, 2.9f));
        equal(null, SpatialModel.baseline(9.8f, 2.9f));
        equal("N", SpatialModel.baseline(7, 3.88f));
        equal("?123", SpatialModel.baseline(0.99f, 4.5f));
        equal("Space", SpatialModel.baseline(1, 4.5f));
        equal("Space", SpatialModel.baseline(7.9f, 4.5f));
        equal(".", SpatialModel.baseline(8, 4.5f));
        equal("Enter", SpatialModel.baseline(9, 4.5f));
        equal(null, SpatialModel.baseline(5, -0.01f));
        equal(null, SpatialModel.baseline(5, 5));
        equal(null, SpatialModel.baseline(Float.NaN, 1));
        clean.learn("T", 4.5f, 1.5f);
        equal(null, clean.predict(0, 2.9f));
        equal(null, clean.predict(9.8f, 2.9f));
    }

    private static void anchorFit() {
        for (float height : new float[]{74, 88.8f}) {
            for (float gap : new float[]{0, 60}) {
                AnchorFit fit = new AnchorFit();
                for (String key : new String[]{"T", "P", "A", "Shift", "Enter", "Space"}) {
                    float center = KeyLayout.ROWS - KeyLayout.key(key).centerY();
                    float distance = gap + height * center;
                    fit.add(key, distance - 1);
                    fit.add(key, distance);
                    fit.add(key, distance + 120);
                }
                check(fit.valid(), "Expected a fit for three or more consistent rows");
                close(height, fit.rowHeight());
                close(gap, fit.gap());
            }
        }

        AnchorFit invalid = new AnchorFit();
        invalid.add("Space", 60);
        invalid.add("Enter", 70);
        check(!invalid.valid(), "One row cannot establish height and gap");
        invalid.add("Shift", 50);
        invalid.add("A", 80);
        invalid.add("T", 120);
        check(!invalid.valid(), "Reversed rows should trigger a retry");
        close(0, invalid.rowHeight());

        AnchorFit balanced = new AnchorFit();
        for (int i = 0; i < 30; i++) {
            balanced.add("Space", 75);
        }
        balanced.add("Enter", 45);
        balanced.add("Shift", 160);
        balanced.add("A", 260);
        balanced.add("T", 360);
        check(balanced.valid(), "Repeated Space cannot drown out the other landmarks");
        close(100, balanced.rowHeight());
        close(10, balanced.gap());
    }

    private static void personalizedRecognition() {
        SpatialModel model = new SpatialModel();
        for (int i = 0; i < 20; i++) {
            model.learn("Space", 7, 3.88f);
            model.learn("Space", 2.5f, 4.5f);
            model.learn("N", 7, 3.5f);
            model.learn("Shift", 0.9f, 2.90f);
            model.learn("A", 1, 2.5f);
        }
        model.learn("Z", 9.5f, 4.5f);
        model.learn("Other", 0, 0);
        equal(100, model.samples());
        equal("Space", model.predict(7, 3.88f));
        equal("N", model.predict(7, 3.5f));
        equal("Space", model.predict(2.5f, 4.5f));
        equal("Space", model.predict(4.5f, 4.5f));
        equal(".", model.predict(8.5f, 4.5f));
        equal("Shift", model.predict(0.9f, 2.90f));
        equal("A", model.predict(1, 2.5f));
        equal(null, model.predict(7, 5.1f));
        SpatialModel restored = SpatialModel.decode(model.encode());
        equal(model.encode(), restored.encode());
        equal("Space", restored.predict(7, 3.88f));
        expectInvalid(() -> SpatialModel.decode("spatial-1\tnan"));
    }

    private static void visibleProgress() {
        Trial trial = new Trial("Can Nina meet Tom at noon.");
        equal(0, trial.progress());
        center(trial, "P");
        equal(0, trial.progress());
        center(trial, "Backspace");

        center(trial, "Shift");
        equal(0, trial.progress());
        center(trial, "C");
        equal(1, trial.progress());
        center(trial, "A");
        equal(2, trial.progress());
        center(trial, "Backspace");
        equal(1, trial.progress());
        type(trial, "an Nina meet Tom at noon.");
        equal(trial.prompt().length(), trial.progress());
        equal(0, trial.errors(null));
        equal(29, trial.evaluate(null).intendedActions());
    }

    private static void omissionsDoNotShiftLabels() {
        Trial trial = new Trial("can nina");
        type(trial, "cannina");
        equal(trial.prompt().length(), trial.progress());
        Evaluation result = trial.evaluate(new SpatialModel());
        equal(1, result.omissions("Space"));
        equal(1, result.missedSpaces());
        equal(0, result.falseSpaces());
        equal(1, result.errors());
        close(1, result.missedSpaceRate());
        SpatialModel trained = new SpatialModel();
        trial.train(trained);
        equal(7, trained.samples());
    }

    private static void duplicateTapRemainsAmbiguous() {
        Trial trial = new Trial("cat");
        type(trial, "caat");
        Evaluation result = trial.evaluate(null);
        equal(1, result.ambiguous());
        equal(1, result.insertions());
        equal(1, result.errors());
        SpatialModel trained = new SpatialModel();
        trial.train(trained);
        equal(2, trained.samples());
    }

    private static void backspaceRepairs() {
        Trial trial = new Trial("n n");
        center(trial, "N");
        trial.tap("N", 7, 3.9f, 25);
        center(trial, "Backspace");
        center(trial, "Space");
        center(trial, "N");
        equal(3, trial.progress());
        Evaluation result = trial.evaluate(null);
        equal(0, result.errors());
        equal(1, result.correctedAttempts());
        equal(1, result.correctedMisses());
        SpatialModel trained = new SpatialModel();
        trial.train(trained);
        equal(4, trained.samples());
        close(1.30, encodedWeight(trained, "Space"));

        Trial distant = new Trial("a");
        center(distant, "P");
        center(distant, "Backspace");
        center(distant, "A");
        SpatialModel distantModel = new SpatialModel();
        distant.train(distantModel);
        equal(1, distantModel.samples());
        equal(0, distant.evaluate(null).correctedAttempts());

        Trial reorder = new Trial("the");
        type(reorder, "teh");
        center(reorder, "Backspace");
        center(reorder, "Backspace");
        type(reorder, "he");
        SpatialModel reordered = new SpatialModel();
        reorder.train(reordered);
        equal(3, reordered.samples());
        equal(0, reorder.errors(null));
    }

    private static void immediateRepairDuringNormalTyping() {
        RepairTracker tracker = new RepairTracker();
        SpatialModel pending = new SpatialModel();
        check(!tracker.tap(pending, "N", 7, 3.90f, 100), "A raw touch is insufficient");
        check(!tracker.tap(pending, "Backspace", 9, 3.5f, 200), "A deletion needs a retry");
        check(tracker.tap(pending, "Space", 7, 4.5f, 300), "A nearby manual fix should teach");
        equal(2, pending.samples());
        close(0.80, encodedWeight(pending, "Space"));

        tracker.reset();
        tracker.tap(pending, "P", 9.5f, 1.5f, 400);
        tracker.tap(pending, "Backspace", 9, 3.5f, 500);
        check(!tracker.tap(pending, "Space", 7, 4.5f, 600), "Skip distant replacements");
        tracker.reset();
        tracker.tap(pending, "N", 7, 3.90f, 700);
        tracker.tap(pending, "Backspace", 9, 3.5f, 800);
        tracker.tap(pending, "Backspace", 9, 3.5f, 900);
        check(!tracker.tap(pending, "Space", 7, 4.5f, 1000), "Skip multiple deletions");
        tracker.reset();
        tracker.tap(pending, "N", 7, 3.90f, 1100);
        tracker.tap(pending, "Backspace", 9, 3.5f, 1200);
        check(!tracker.tap(pending, "Space", Float.NaN, Float.NaN, 1300), "Skip synthetic keys");
        tracker.reset();
        tracker.tap(pending, "N", 7, 3.90f, 1400);
        tracker.tap(pending, "Backspace", 9, 3.5f, 1500);
        check(!tracker.tap(pending, "Space", 7, 4.5f, 2500), "Skip slow replacements");
        equal(2, pending.samples());
    }

    private static void replayIsReadOnly() {
        Trial trial = new Trial("n n");
        center(trial, "N");
        trial.tap("N", 7, 3.88f, 23);
        center(trial, "N");
        Evaluation baseline = trial.evaluate(null);
        equal(1, baseline.errors());
        equal(1, baseline.confusions("Space", "N"));
        equal(1, baseline.intended("Space"));

        SpatialModel trained = new SpatialModel();
        for (int i = 0; i < 20; i++) {
            trained.learn("Space", 7, 3.88f);
        }
        String trainedBefore = trained.encode();
        String replay = trial.encode();
        check(!replay.contains("\n"), "Replay should occupy one line");
        Trial restored = Trial.decode(replay);
        equal(replay, restored.encode());
        equal(23L, restored.tapAt(1).timeMillis);
        equal(3, restored.tapCount());
        equal(1, restored.errors(new SpatialModel()));
        equal(0, restored.errors(trained));
        equal(0, restored.errors(trained));
        equal(trainedBefore, trained.encode());

        Trial falseSpace = new Trial("n");
        falseSpace.tap("N", 7, 3.88f, 30);
        Evaluation evaluated = falseSpace.evaluate(trained);
        equal(1, evaluated.confusions("N", "Space"));
        close(1, evaluated.falseSpaceRate());

        Trial gap = new Trial("n n");
        center(gap, "N");
        gap.tap("Gap", 6, 5.05f, 31);
        center(gap, "N");
        equal(1, gap.evaluate(trained).confusions("Space", "Gap"));
        equal("Gap", Trial.decode(gap.encode()).tapAt(1).key);
        expectInvalid(() -> Trial.decode("trial-unknown"));
    }

    private static void practiceUsesHeldOutPrompts() {
        Practice practice = new Practice();
        equal(1, practice.number());
        equal(0, practice.model().samples());
        equal(null, practice.previousModel());
        Trial first = practice.current();
        center(first, "Shift");
        practice.retry();
        equal(first.prompt(), practice.current().prompt());
        equal(0, practice.current().tapCount());

        Set<String> training = new HashSet<>();
        while (!practice.evaluating()) {
            Trial trial = practice.current();
            training.add(trial.prompt());
            type(trial, trial.prompt());
            equal(trial.prompt().length(), trial.progress());
            practice.next();
        }
        int samples = practice.model().samples();
        check(samples > 100, "Training should use confirmed touches");
        equal(practice.total() - 6, practice.number());

        int count = 0;
        Set<String> heldOut = new HashSet<>();
        while (!practice.complete()) {
            Trial trial = practice.current();
            check(!training.contains(trial.prompt()), "Held-out phrase leaked into training");
            heldOut.add(trial.prompt());
            type(trial, trial.prompt());
            practice.next();
            center(trial, "X");
            count++;
        }
        equal(7, count);
        check(heldOut.contains("What time is it Mr. Wolf?"), "Missing the exact question prompt");
        equal(null, practice.current());
        equal(samples, practice.model().samples());
        equal(0, practice.stockErrors());
        equal(practice.stockErrors(), practice.previousErrors());
        equal(0, practice.trainedErrors());
        String[] replays = practice.replay().split("\n");
        equal(7, replays.length);
        for (String replay : replays) {
            equal(0, Trial.decode(replay).errors(null));
        }
        practice.next();
        practice.retry();
        equal(null, practice.current());
    }

    private static void questionMarkPreservesPickerAction() {
        Trial exact = new Trial("What time is it Mr. Wolf?");
        type(exact, exact.prompt());
        equal(exact.prompt().length(), exact.progress());
        Trial replay = Trial.decode(exact.encode());
        equal("?", replay.tapAt(replay.tapCount() - 1).key);
        equal(0, replay.errors(null));
        Trial wrong = new Trial("What time is it Mr. Wolf?");
        type(wrong, "What time is it Mr. Wolf.");
        equal(1, wrong.evaluate(null).confusions("?", "."));
        equal(1, wrong.errors(null));
        Trial omitted = new Trial("What time is it Mr. Wolf?");
        type(omitted, "What time is it Mr. Wolf");
        equal(1, omitted.evaluate(null).omissions("?"));

        Trial literalOnly = new Trial("?");
        center(literalOnly, "?");
        SpatialModel model = new SpatialModel();
        literalOnly.train(model);
        equal(0, model.samples());

        Trial wrongLiteral = new Trial(".");
        center(wrongLiteral, "?");
        equal(1, wrongLiteral.evaluate(model).confusions(".", "?"));
        wrongLiteral.train(model);
        equal(0, model.samples());
    }

    private static void focusedPracticePreservesPreviousLearning() {
        SpatialModel existing = new SpatialModel();
        for (int i = 0; i < 18; i++) {
            existing.learn("Space", 7, 3.88f);
            existing.learn("Space", 2.5f, 4.5f);
            existing.learn("N", 7, 3.5f);
            existing.learn(".", 8.5f, 4.5f);
        }
        String previous = existing.encode();
        Practice practice = Practice.refine(existing);
        equal(previous, practice.model().encode());
        SpatialModel previousCopy = practice.previousModel();
        equal(previous, previousCopy.encode());
        previousCopy.learn("N", 7, 3.5f);
        equal(previous, practice.previousModel().encode());

        Set<String> training = new HashSet<>();
        StringBuilder trainingText = new StringBuilder();
        while (!practice.evaluating()) {
            Trial trial = practice.current();
            training.add(trial.prompt());
            trainingText.append(trial.prompt());
            type(trial, trial.prompt(), SpatialTest::nearbyFMiss);
            practice.next();
        }
        equal(8, training.size());
        checkTrainingCoverage(trainingText.toString());
        String refined = practice.model().encode();
        for (String key : new String[]{"Space", "leftSpace", "rightSpace", "N", ".", "Z", "Enter"}) {
            equal(encodedLanding(previous, key), encodedLanding(refined, key));
        }
        check(practice.model().samples() > existing.samples(), "Expected new focused samples");

        StringBuilder heldOutText = new StringBuilder();
        Set<String> heldOut = new HashSet<>();
        int previousErrors = 0;
        while (!practice.complete()) {
            Trial trial = practice.current();
            check(!training.contains(trial.prompt()), "Focused prompt appeared in training and evaluation");
            heldOut.add(trial.prompt());
            heldOutText.append(trial.prompt());
            type(trial, trial.prompt(), (target, key) -> {
                if ("Space".equals(key)) {
                    target.tap("N", 7, 3.88f, target.tapCount() * 50L);
                } else {
                    nearbyFMiss(target, key);
                }
            });
            previousErrors += trial.errors(existing);
            practice.next();
        }
        check(occurrences(heldOutText, 'f') >= 4 && occurrences(heldOutText, 'd') >= 4,
                "Hold-out needs multiple F and D strikes");
        equal(4, practice.replay().split("\n").length);
        check(heldOut.contains("What time is it Mr. Wolf?"), "Missing the focused question prompt");
        equal(previousErrors, practice.previousErrors());
        check(practice.previousErrors() < practice.stockErrors(), "Previous Space learning should score");
        check(practice.trainedErrors() < practice.previousErrors(), "Refinement should improve F recognition");
        equal(previous, existing.encode());
        equal(refined, practice.model().encode());
    }

    private static void checkTrainingCoverage(String text) {
        check(occurrences(text, 'f') >= 12 && occurrences(text, 'd') >= 12,
                "Training needs repeated F and D strikes");
        check(text.contains(" F") && text.contains(" D") && text.contains(" A"),
                "Include mid-sentence Shift taps and genuine A");
        for (char letter : "ghjkrtyuvb".toCharArray()) {
            check(occurrences(text, letter) >= 2, "Missing nearby letter coverage for " + letter);
        }
    }

    private static int occurrences(CharSequence text, char letter) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (Character.toLowerCase(text.charAt(i)) == letter) count++;
        }
        return count;
    }

    private static void nearbyFMiss(Trial trial, String key) {
        if ("F".equals(key)) {
            trial.tap("D", 3.45f, 2.5f, trial.tapCount() * 50L);
        } else {
            center(trial, key);
        }
    }

    private static void type(Trial trial, String text) {
        type(trial, text, SpatialTest::center);
    }

    private static void type(Trial trial, String text, BiConsumer<Trial, String> tap) {
        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            if (Character.isUpperCase(character)) {
                tap.accept(trial, "Shift");
            }
            String key = character == ' ' ? "Space" : String.valueOf(Character.toUpperCase(character));
            tap.accept(trial, key);
        }
    }

    private static void center(Trial trial, String name) {
        KeyLayout.Key key = KeyLayout.key("?".equals(name) ? "." : name);
        trial.tap(name, key.centerX(), key.centerY(), trial.tapCount() * 50L);
    }

    private static double encodedWeight(SpatialModel model, String key) {
        String landing = encodedLanding(model.encode(), key);
        if (landing == null) {
            throw new AssertionError("Missing encoded weight for " + key);
        }
        return Double.parseDouble(landing.split("\t")[1]);
    }

    private static String encodedLanding(String model, String key) {
        for (String line : model.split("\n")) {
            if (line.startsWith(key + "\t")) return line;
        }
        return null;
    }

    private static void expectInvalid(Runnable runnable) {
        try {
            runnable.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected invalid input to be rejected");
    }

    private static void equal(Object expected, Object actual) {
        check(java.util.Objects.equals(expected, actual),
                "Expected " + expected + ", got " + actual);
    }

    private static void close(double expected, double actual) {
        check(Math.abs(expected - actual) < 0.01, "Expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
