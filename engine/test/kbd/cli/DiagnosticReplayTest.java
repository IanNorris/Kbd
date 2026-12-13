package kbd.cli;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import kbd.diagnostics.DiagnosticTrace;

public final class DiagnosticReplayTest {
    private static final String COMPLETE = "kbd-diagnostic-1\tcomplete\n";
    private static final String WEIRD_TEXT = "tab\there\n\r🌱 \"quote\" \\slash\u001B[2J\u009B\u202E";

    public static void main(String[] args) throws Exception {
        roundTripAndTiming();
        limits();
        malformedFiles();
        cli();
        System.out.println("Diagnostic replay tests passed");
    }

    private static void roundTripAndTiming() {
        DiagnosticTrace trace = fixture();
        String exported = trace.export();
        DiagnosticTrace decoded = DiagnosticTrace.decode(exported);
        check(decoded.export().equals(exported), "Trace did not round trip");
        check(DiagnosticTrace.decode(exported.replace("\n", "\r\n")).export().equals(exported),
                "Expected portable line endings");
        check(decoded.size() == 5 && decoded.elapsed(0) == 0 && decoded.elapsed(1) == 20
                && decoded.elapsed(2) == 20 && decoded.elapsed(3) == 900 && decoded.elapsed(4) == 900,
                "Expected elapsed times to stay monotonic");
        String[] fields = exported.split("\n")[3].split("\t", -1);
        check(new String(Base64.getDecoder().decode(fields[4]), StandardCharsets.UTF_8).equals(WEIRD_TEXT),
                "Text did not round trip");
        check(decoded.kind(2).equals("edit") && decoded.field(2, 2).equals(WEIRD_TEXT)
                && decoded.field(2, 8).isEmpty(), "Expected access to raw event fields");
        check(decoded.describe(3).equals("900 ms (+880 ms) Paused"), "Expected pause from previous event");
        check(decoded.describe(4).contains("right=\"\""), "Expected last empty field to remain present");
        DiagnosticTrace overflow = new DiagnosticTrace(Long.MIN_VALUE);
        check(overflow.add(Long.MAX_VALUE, "resume") && overflow.elapsed(0) == Long.MAX_VALUE,
                "Elapsed time must not overflow");
    }

    private static DiagnosticTrace fixture() {
        DiagnosticTrace trace = new DiagnosticTrace(100);
        check(trace.add(90, "map", "synthetic map contents"), "Expected map event");
        check(trace.add(120, "down", "3", "18", "100", "S", "A", "letters"), "Expected touch");
        check(trace.add(119, "edit", "tap", "0", WEIRD_TEXT), "Expected edit");
        check(trace.add(1000, "pause"), "Expected pause");
        check(trace.add(1000, "slots", "a", "b", ""), "Expected suggestions");
        return trace;
    }

    private static void limits() {
        DiagnosticTrace count = new DiagnosticTrace(0);
        for (int i = 0; i < DiagnosticTrace.MAX_EVENTS; i++) {
            check(count.add(i, "key"), "Expected event up to the count limit");
        }
        check(count.full() && !count.add(DiagnosticTrace.MAX_EVENTS, "finish")
                && DiagnosticTrace.decode(count.export()).full(), "Expected persisted event count limit");

        int overhead = "kbd-diagnostic-1\ttruncated\n0\tentry\t\n".length();
        int characters = (DiagnosticTrace.MAX_ENCODED_BYTES - overhead) / 4 * 3;
        DiagnosticTrace exact = new DiagnosticTrace(0);
        check(exact.add(0, "entry", repeat(characters, 'x')) && exact.full(),
                "Expected a record that exactly fills the export");
        check(exact.export().getBytes(StandardCharsets.UTF_8).length == DiagnosticTrace.MAX_ENCODED_BYTES
                && DiagnosticTrace.decode(exact.export()).export().equals(exact.export()),
                "Expected exact byte-cap round trip");

        DiagnosticTrace oversized = new DiagnosticTrace(0);
        check(oversized.add(0, "pause") && !oversized.add(1, "edit", repeat(characters / 2, '界'))
                && oversized.full() && oversized.size() == 1, "Expected whole oversized event to be dropped");
        check(!oversized.add(2, "finish") && DiagnosticTrace.decode(oversized.export()).full(),
                "Expected a stable limit after overflow");
    }

    private static void malformedFiles() {
        check(DiagnosticTrace.decode(COMPLETE).size() == 0, "Expected empty trace");
        reject("kbd-diagnostic-2\tcomplete\n", "unknown version");
        reject(COMPLETE + "0\tkey", "unterminated row");
        reject(COMPLETE + "0\tkey\t%%%\n", "invalid Base64");
        reject(COMPLETE + "0\tkey\twyg=\n", "invalid UTF-8");
        reject(COMPLETE + "2\tkey\n1\tkey\n", "descending timestamp");
        reject(COMPLETE + "0\tkey" + repeat(13, '\t') + "\n", "too many fields");
        reject(COMPLETE + repeat(DiagnosticTrace.MAX_ENCODED_BYTES, 'a'), "too many bytes");
        DiagnosticTrace full = new DiagnosticTrace(0);
        for (int i = 0; i < DiagnosticTrace.MAX_EVENTS; i++) full.add(0, "key");
        reject(full.export() + "0\tkey\n", "too many events");
    }

    private static void cli() throws Exception {
        Path file = Files.createTempFile("synthetic-diagnostic", ".kbd");
        try {
            byte[] original = fixture().export().getBytes(StandardCharsets.UTF_8);
            Files.write(file, original);
            ByteArrayOutputStream outputBytes = new ByteArrayOutputStream();
            ByteArrayOutputStream errorBytes = new ByteArrayOutputStream();
            PrintStream output = new PrintStream(outputBytes, false, "UTF-8");
            PrintStream error = new PrintStream(errorBytes, false, "UTF-8");
            String[] command = {file.toString()};
            check(DiagnosticReplay.run(command, output, error) == 0, "Expected replay to succeed");
            String report = outputBytes.toString("UTF-8");
            check(report.contains("5 events") && report.contains("20 ms (+20 ms) Touch down")
                    && report.contains("900 ms (+880 ms) Paused"), "Expected readable events and gaps");
            check(report.contains("🌱") && report.contains("\\u{1b}[2J") && report.contains("\\u{9b}")
                    && report.contains("\\u{202e}") && !report.contains("\u001B") && !report.contains("\u009B")
                    && !report.contains("\u202E") && !report.contains("synthetic map contents"),
                    "Expected safe previews with no map payload");
            check(Arrays.equals(original, Files.readAllBytes(file)), "Replay altered the file");

            Files.write(file, new byte[DiagnosticTrace.MAX_ENCODED_BYTES + 1]);
            check(DiagnosticReplay.run(command, output, error) == 1
                    && errorBytes.toString("UTF-8").trim().equals("Could not read diagnostic trace."),
                    "Expected generic CLI error for an oversized file");
            check(DiagnosticReplay.run(new String[0], output, error) == 2, "Expected usage error");

            DiagnosticTrace instant = new DiagnosticTrace(0);
            instant.add(0, "finish");
            Files.write(file, instant.export().getBytes(StandardCharsets.UTF_8));
            check(DiagnosticReplay.run(new String[] {"--timed", file.toString()}, output, error) == 0,
                    "Expected timed replay to succeed");
        } finally {
            Files.delete(file);
        }
    }

    private static String repeat(int length, char value) {
        char[] repeated = new char[length];
        Arrays.fill(repeated, value);
        return new String(repeated);
    }

    private static void reject(String text, String problem) {
        try {
            DiagnosticTrace.decode(text);
            throw new AssertionError("Accepted " + problem);
        } catch (IllegalArgumentException failure) {
            check(failure.getMessage().equals("Invalid diagnostic trace"), "Expected generic decode error");
        }
    }

    private static void check(boolean success, String message) {
        if (!success) throw new AssertionError(message);
    }
}
