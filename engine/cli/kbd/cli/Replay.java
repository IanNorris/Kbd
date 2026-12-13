package kbd.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import kbd.spatial.Evaluation;
import kbd.spatial.ReplayFile;
import kbd.spatial.SpatialModel;
import kbd.spatial.Trial;

/** Replays a calibration export through stock, previous and personalized recognition. */
public final class Replay {
    private static final String SHIFT = "Shift";
    private static final String F = "F";
    private static final String D = "D";

    private Replay() {}

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) {
            System.exit(status);
        }
    }

    static int run(String[] args, PrintStream output, PrintStream error) {
        if (args.length != 1) {
            error.println("Usage: kbd.cli.Replay FILE");
            return 2;
        }
        try {
            String text = new String(Files.readAllBytes(Paths.get(args[0])), StandardCharsets.UTF_8);
            report(ReplayFile.decode(text), output);
            return 0;
        } catch (IOException | IllegalArgumentException failure) {
            error.println("Could not read calibration replay: " + failure.getMessage());
            return 1;
        }
    }

    private static void report(ReplayFile replay, PrintStream output) {
        SpatialModel model = replay.model();
        SpatialModel previousModel = replay.previousModel();
        List<Evaluation> stock = new ArrayList<>();
        List<Evaluation> previous = new ArrayList<>();
        List<Evaluation> personalized = new ArrayList<>();
        output.printf(Locale.ROOT, "%d held-out phrases, %d training samples%n",
                replay.trialCount(), model.samples());
        for (int i = 0; i < replay.trialCount(); i++) {
            Trial trial = replay.trialAt(i);
            Evaluation before = trial.evaluate(null);
            Evaluation after = trial.evaluate(model);
            stock.add(before);
            personalized.add(after);
            output.printf(Locale.ROOT, "%n%d. %s%n", i + 1, trial.prompt().replace("\n", "\\n"));
            print(output, "Stock", before);
            if (previousModel != null) {
                Evaluation incoming = trial.evaluate(previousModel);
                previous.add(incoming);
                print(output, "Previous", incoming);
            }
            print(output, "Personalized", after);
        }
        output.println("\nTotals");
        print(output, "Stock", Evaluation.combine(stock));
        if (previousModel != null) {
            print(output, "Previous", Evaluation.combine(previous));
        }
        print(output, "Personalized", Evaluation.combine(personalized));
    }

    private static void print(PrintStream output, String name, Evaluation result) {
        int spaces = result.intended("Space");
        output.printf(Locale.ROOT,
                "  %s: %d errors across %d intended actions (%d omissions, %d substitutions, %d extra taps, %d ambiguous actions)%n",
                name, result.errors(), result.intendedActions(), result.omissions(),
                result.substitutions(), result.insertions(), result.ambiguous());
        output.printf(Locale.ROOT,
                "    Spaces missed %d/%d (%.1f%%), false %d/%d (%.1f%%), corrected retries missed %d/%d%n",
                result.missedSpaces(), spaces, 100 * result.missedSpaceRate(),
                result.falseSpaces(), result.intendedActions() - spaces, 100 * result.falseSpaceRate(),
                result.correctedMisses(), result.correctedAttempts());
        output.printf(Locale.ROOT,
                "    N→Space %d, Space→N %d, .→Space %d, Space→. %d, Shift→A %d, A→Shift %d%n",
                result.confusions("N", "Space"), result.confusions("Space", "N"),
                result.confusions(".", "Space"), result.confusions("Space", "."),
                result.confusions(SHIFT, "A"), result.confusions("A", SHIFT));
        int shifts = result.intended(SHIFT);
        output.printf(Locale.ROOT,
                "    F→D %d, D→F %d (intended F %d, D %d), Shift missed %d/%d, false %d/%d%n",
                result.confusions(F, D), result.confusions(D, F), result.intended(F), result.intended(D),
                result.missed(SHIFT), shifts, result.falseHits(SHIFT), result.intendedActions() - shifts);
    }
}
