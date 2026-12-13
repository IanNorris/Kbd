package kbd.spatial;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import kbd.chars.CharacterModel;
import kbd.chars.TouchDecoder;

/** Compares spatial recognition with offline character decoding on held-out calibration taps. */
public final class CharacterReplay {
    private CharacterReplay() {}

    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) {
            System.exit(status);
        }
    }

    static int run(String[] args, PrintStream output, PrintStream error) {
        if (args.length < 2) {
            error.println("Usage: kbd.spatial.CharacterReplay MODEL FILE.kbd [FILE.kbd ...]");
            return 2;
        }
        try (InputStream modelInput = Files.newInputStream(Paths.get(args[0]))) {
            TouchDecoder decoder = new TouchDecoder(CharacterModel.read(modelInput));
            Counts totals = new Counts();
            for (int i = 1; i < args.length; i++) {
                totals.add(report(args[i], decoder::decode, output));
            }
            output.println("\nTotals");
            print(output, totals);
            return 0;
        } catch (IOException | IllegalArgumentException failure) {
            error.println("Could not read character replay: " + failure.getMessage());
            return 1;
        }
    }

    private static Counts report(String path, Decoder decoder, PrintStream output) throws IOException {
        String text = new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
        ReplayFile replay = ReplayFile.decode(text);
        SpatialModel fitted = replay.model();
        output.printf(Locale.ROOT, "%n%s (%d held-out phrases)%n", path, replay.trialCount());
        Counts totals = new Counts();
        for (int i = 0; i < replay.trialCount(); i++) {
            Trial trial = replay.trialAt(i);
            Comparison comparison = compare(trial, fitted, decoder);
            totals.add(comparison.counts);
            output.printf(Locale.ROOT, "%n%d. %s%n", i + 1, trial.prompt().replace("\n", "\\n"));
            print(output, comparison.counts);
            for (Change change : comparison.changes) {
                output.printf(Locale.ROOT, "    %s → %s (%d unscored changes)%n",
                        change.before, change.after, change.unscored);
            }
        }
        output.println("\nFile totals");
        print(output, totals);
        return totals;
    }

    static Comparison compare(Trial trial, SpatialModel fitted, Decoder decoder) {
        List<Trial.Tap> taps = trial.retainedTaps();
        List<Change> changes = decodeRuns(taps, fitted, decoder);
        // Intended actions are consulted here, after decoding, to score the same fixed alignment.
        String[] intended = trial.intendedByRetainedTap();
        Counts counts = new Counts();
        counts.stock = trial.errors(null);
        counts.fitted = trial.errors(fitted);
        counts.changedRuns = changes.size();
        for (Change change : changes) {
            change.score(intended, counts);
        }
        return new Comparison(counts, changes);
    }

    private static List<Change> decodeRuns(List<Trial.Tap> taps, SpatialModel fitted, Decoder decoder) {
        List<Change> changes = new ArrayList<>();
        StringBuilder letters = new StringBuilder();
        for (int tap = 0; tap <= taps.size(); tap++) {
            String key = tap == taps.size() ? null : Trial.recognize(fitted, taps.get(tap));
            if (letter(key)) {
                letters.append(Character.toLowerCase(key.charAt(0)));
            } else if (letters.length() != 0) {
                int start = tap - letters.length();
                String before = letters.toString();
                String after = decodeRun(taps, start, tap, fitted, decoder);
                if (!before.equals(after)) {
                    changes.add(new Change(start, before, after));
                }
                letters.setLength(0);
            }
        }
        return changes;
    }

    private static String decodeRun(List<Trial.Tap> taps, int start, int end,
                                    SpatialModel fitted, Decoder decoder) {
        float[] xs = new float[end - start];
        float[] ys = new float[xs.length];
        for (int i = 0; i < xs.length; i++) {
            Trial.Tap tap = taps.get(start + i);
            xs[i] = tap.x;
            ys[i] = tap.y;
        }
        String decoded = decoder.decode(fitted, xs, ys);
        if (decoded == null || decoded.length() != xs.length || !decoded.matches("[a-z]+")) {
            throw new IllegalArgumentException("Character decoder must return one lowercase letter per tap");
        }
        return decoded;
    }

    private static boolean letter(String key) {
        return key != null && key.length() == 1 && key.charAt(0) >= 'A' && key.charAt(0) <= 'Z';
    }

    private static void print(PrintStream output, Counts counts) {
        output.printf(Locale.ROOT,
                "  Stock %d errors, fitted %d, fitted + chars %d%n",
                counts.stock, counts.fitted, counts.decodedErrors());
        output.printf(Locale.ROOT,
                "  Letters gained %d, lost %d, changed runs %d, unscored letter changes %d%n",
                counts.gained, counts.lost, counts.changedRuns, counts.unscored);
    }

    @FunctionalInterface
    interface Decoder {
        String decode(SpatialModel model, float[] xs, float[] ys);
    }

    static final class Comparison {
        final Counts counts;
        final List<Change> changes;

        Comparison(Counts counts, List<Change> changes) {
            this.counts = counts;
            this.changes = changes;
        }
    }

    static final class Counts {
        int stock;
        int fitted;
        int gained;
        int lost;
        int changedRuns;
        int unscored;

        int decodedErrors() {
            return fitted - gained + lost;
        }

        void add(Counts result) {
            stock += result.stock;
            fitted += result.fitted;
            gained += result.gained;
            lost += result.lost;
            changedRuns += result.changedRuns;
            unscored += result.unscored;
        }
    }

    static final class Change {
        final int start;
        final String before;
        final String after;
        int unscored;

        Change(int start, String before, String after) {
            this.start = start;
            this.before = before;
            this.after = after;
        }

        void score(String[] intended, Counts counts) {
            for (int i = 0; i < before.length(); i++) {
                char prior = before.charAt(i);
                char decoded = after.charAt(i);
                if (prior == decoded) {
                    continue;
                }
                String key = intended[start + i];
                if (!letter(key)) {
                    unscored++;
                    counts.unscored++;
                } else {
                    char expected = Character.toLowerCase(key.charAt(0));
                    if (prior == expected) {
                        counts.lost++;
                    } else if (decoded == expected) {
                        counts.gained++;
                    }
                }
            }
        }
    }
}
