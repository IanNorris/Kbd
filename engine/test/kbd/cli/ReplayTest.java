package kbd.cli;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import kbd.spatial.ReplayFile;
import kbd.spatial.SpatialModel;
import kbd.spatial.Trial;

public final class ReplayTest {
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
        String text = ReplayFile.encode(model, missed.encode() + "\n" + correct.encode());
        ReplayFile decoded = ReplayFile.decode(text.replace("\n", "\r\n") + "\r\n");
        check(decoded.trialCount() == 2, "Expected two decoded trials");
        check(decoded.model().encode().equals(model.encode()), "Decoded model differs");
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
            String totals = report.substring(report.indexOf("Totals"));
            check(totals.contains("Stock: 1 errors across 4 intended actions"), totals);
            check(totals.contains("Personalized: 0 errors across 4 intended actions"), totals);
            check(totals.contains("Spaces missed 1/1 (100.0%)") && totals.contains("Space→N 1"), totals);
            check(java.util.Arrays.equals(original, Files.readAllBytes(file)), "Replay file was changed");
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

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
