package kbd.cli;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import kbd.spatial.Evaluation;
import kbd.spatial.KeyLayout;
import kbd.spatial.ReplayFile;
import kbd.spatial.SpatialModel;
import kbd.spatial.Trial;

public final class ReplayTest {
    private static final float EDGE_DISTANCE = 0.05f;

    public static void main(String[] args) throws Exception {
        SpatialModel model = new SpatialModel();
        for (int i = 0; i < 15; i++) {
            model.learn("Space", 7, 3.88f);
        }
        Trial missed = new Trial("n n");
        missed.tap("N", 7, 3.5f, 50);
        missed.tap("N", 7, 3.88f, 100);
        missed.tap("N", 7, 3.5f, 150);
        Trial correct = new Trial("n");
        correct.tap("N", 7, 3.5f, 50);
        String trials = missed.encode() + "\n" + correct.encode();
        String text = ReplayFile.encode(model, trials);
        String oldHeader = "kbd-replay-1\t"
                + Base64.getEncoder().encodeToString(model.encode().getBytes(StandardCharsets.UTF_8));
        check((oldHeader + "\n" + trials).equals(text), "Standard export format changed");
        check(text.equals(ReplayFile.encode(model, trials, null)), "Null previous model must use version one");
        ReplayFile decoded = ReplayFile.decode(text.replace("\n", "\r\n") + "\r\n");
        check(decoded.trialCount() == 2, "Expected two decoded trials");
        check(decoded.model().encode().equals(model.encode()), "Decoded model differs");
        check(decoded.previousModel() == null, "Standard replay should have no previous model");
        decoded.trialAt(0).tap("N", 7, 3.5f, 200);
        check(decoded.trialAt(0).tapCount() == 3, "Decoded replay changed");
        Path file = Files.createTempFile("keyboard-replay", ".txt");
        try {
            byte[] original = text.getBytes(StandardCharsets.UTF_8);
            Files.write(file, original);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ByteArrayOutputStream error = new ByteArrayOutputStream();
            String[] command = {file.toString()};
            check(Replay.run(command, new PrintStream(output), new PrintStream(error)) == 0,
                    "Expected replay command to succeed");
            String report = output.toString("UTF-8");
            check(report.contains("2 held-out phrases, 15 training samples"), report);
            check(report.contains("1. n n") && report.contains("2. n"), report);
            check(!report.contains("Previous:"), report);
            String totals = report.substring(report.indexOf("Totals"));
            check(totals.contains("Stock: 1 errors across 4 intended actions"), totals);
            check(totals.contains("Personalized: 0 errors across 4 intended actions"), totals);
            check(totals.contains("Spaces missed 1/1 (100.0%)") && totals.contains("Space→N 1"), totals);
            check(Arrays.equals(original, Files.readAllBytes(file)), "Replay file was changed");
            compareRefinement(file, model, trials);
            directionalConfusions(file);
            Files.write(file, "malformed".getBytes(StandardCharsets.UTF_8));
            check(Replay.run(command, new PrintStream(output), new PrintStream(error)) == 1,
                    "Expected invalid replay to fail");
            check(Replay.run(new String[0], new PrintStream(output), new PrintStream(error)) == 2,
                    "Expected a usage error");
        } finally {
            Files.delete(file);
        }
        System.out.println("Replay CLI tests passed");
    }

    private static void compareRefinement(Path file, SpatialModel previous, String trials) throws Exception {
        SpatialModel refined = SpatialModel.decode(previous.encode());
        KeyLayout.Key f = KeyLayout.key("F");
        float leftMiss = f.left - EDGE_DISTANCE;
        for (int i = 0; i < 15; i++) {
            refined.learn("F", leftMiss, f.centerY());
        }
        Trial missedF = new Trial("f");
        missedF.tap("D", leftMiss, f.centerY(), 50);
        String text = ReplayFile.encode(refined, trials + "\n" + missedF.encode(), previous);
        ReplayFile decoded = ReplayFile.decode(text.replace("\n", "\r\n") + "\r\n");
        check(decoded.trialCount() == 3, "Refinement should share all its trial lines");
        check(refined.encode().equals(decoded.model().encode()), "Refined map differs");
        check(previous.encode().equals(decoded.previousModel().encode()), "Previous map differs");
        decoded.previousModel().learn("F", leftMiss, f.centerY());
        check(previous.encode().equals(decoded.previousModel().encode()), "Exported previous map changed");

        byte[] original = text.getBytes(StandardCharsets.UTF_8);
        Files.write(file, original);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        check(Replay.run(new String[] {file.toString()}, new PrintStream(output), System.err) == 0,
                "Expected focused replay to succeed");
        String report = output.toString("UTF-8");
        String firstPhrase = report.substring(report.indexOf("1. n n"), report.indexOf("2. n"));
        check(firstPhrase.contains("Previous: 0 errors across 3 intended actions"), firstPhrase);
        String totals = report.substring(report.indexOf("Totals"));
        check(totals.contains("Stock: 2 errors across 5 intended actions"), totals);
        check(totals.contains("Previous: 1 errors across 5 intended actions"), totals);
        check(totals.contains("Personalized: 0 errors across 5 intended actions"), totals);
        check(Arrays.equals(original, Files.readAllBytes(file)), "Focused replay file was changed");
    }

    private static void directionalConfusions(Path file) throws Exception {
        Trial neighboringLetters = new Trial("fd");
        KeyLayout.Key f = KeyLayout.key("F");
        neighboringLetters.tap("D", f.left - EDGE_DISTANCE, f.centerY(), 50);
        neighboringLetters.tap("F", f.left + EDGE_DISTANCE, f.centerY(), 100);

        Trial shiftAsA = new Trial("F");
        KeyLayout.Key shift = KeyLayout.key("Shift");
        shiftAsA.tap("A", KeyLayout.key("A").centerX(), shift.top - EDGE_DISTANCE, 50);
        center(shiftAsA, "F", 100);
        Trial omittedShift = new Trial("D");
        center(omittedShift, "D", 50);
        Trial aAsShift = new Trial("a");
        aAsShift.tap("Shift", KeyLayout.key("A").centerX(), shift.top + EDGE_DISTANCE, 50);

        Evaluation counts = Evaluation.combine(Arrays.asList(neighboringLetters.evaluate(null),
                shiftAsA.evaluate(null), omittedShift.evaluate(null), aAsShift.evaluate(null)));
        check(counts.confusions("F", "D") == 1 && counts.confusions("D", "F") == 1,
                "Expected both directions of the neighboring letter substitution");
        check(counts.missed("F") == 1 && counts.falseHits("F") == 1,
                "Expected one missed and one false F");
        check(counts.intended("Shift") == 2 && counts.omissions("Shift") == 1
                && counts.missed("Shift") == 2 && counts.falseHits("Shift") == 1,
                "Expected one Shift omission and one substitution in each direction");
        check(counts.missed("Q") == 0 && counts.falseHits("Q") == 0, "Absent keys should have zero counts");

        String trials = String.join("\n", neighboringLetters.encode(), shiftAsA.encode(),
                omittedShift.encode(), aAsShift.encode());
        Files.write(file, ReplayFile.encode(new SpatialModel(), trials).getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        check(Replay.run(new String[] {file.toString()}, new PrintStream(output), System.err) == 0,
                "Expected directional replay to succeed");
        String report = output.toString("UTF-8");
        check(report.contains("F→D 1, D→F 1 (intended F 1, D 1)"), report);
        String totals = report.substring(report.indexOf("Totals"));
        check(totals.contains("Shift→A 1, A→Shift 1"), totals);
        check(totals.contains("F→D 1, D→F 1 (intended F 2, D 2), Shift missed 2/2, false 1/5"), totals);
    }

    private static void center(Trial trial, String name, long time) {
        KeyLayout.Key key = KeyLayout.key(name);
        trial.tap(name, key.centerX(), key.centerY(), time);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
