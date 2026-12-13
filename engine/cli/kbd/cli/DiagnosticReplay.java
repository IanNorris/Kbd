package kbd.cli;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import kbd.diagnostics.DiagnosticTrace;

/** Prints an exported diagnostic timeline and optionally reproduces its elapsed time. */
public final class DiagnosticReplay {
    private DiagnosticReplay() {}

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) System.exit(status);
    }

    static int run(String[] args, PrintStream output, PrintStream error) {
        boolean timed = args.length == 2 && args[0].equals("--timed");
        if (!timed && (args.length != 1 || args[0].startsWith("--"))) {
            error.println("Usage: replay-diagnostic.sh [--timed] FILE.kbd");
            return 2;
        }
        try {
            DiagnosticTrace trace = DiagnosticTrace.decode(read(args[timed ? 1 : 0]));
            output.println("Diagnostic timeline (" + trace.size() + " events"
                    + (trace.full() ? ", recording limit reached" : "") + ")");
            long previous = 0;
            for (int i = 0; i < trace.size(); i++) {
                long elapsed = trace.elapsed(i);
                if (timed && elapsed > previous) Thread.sleep(elapsed - previous);
                output.println(trace.describe(i));
                previous = elapsed;
            }
            return 0;
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            error.println("Diagnostic replay interrupted.");
            return 130;
        } catch (IOException | IllegalArgumentException failure) {
            error.println("Could not read diagnostic trace.");
            return 1;
        }
    }

    private static String read(String path) throws IOException {
        try (InputStream input = Files.newInputStream(Paths.get(path))) {
            ByteArrayOutputStream copy = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int count; (count = input.read(buffer)) != -1; ) {
                if (count > DiagnosticTrace.MAX_ENCODED_BYTES - copy.size()) {
                    throw new IOException("Diagnostic trace exceeds its size limit");
                }
                copy.write(buffer, 0, count);
            }
            return new String(copy.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
