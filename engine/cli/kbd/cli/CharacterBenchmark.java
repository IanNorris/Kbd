package kbd.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Random;
import kbd.chars.CharacterModel;
import kbd.chars.TouchDecoder;
import kbd.spatial.KeyLayout;
import kbd.spatial.SpatialModel;

/** Measures compression on held-out text and corrections under repeatable artificial touch noise. */
public final class CharacterBenchmark {
    private static final long RANDOM_SEED = 314159;
    private static final int SIMULATE_EVERY = 20;
    private static final double HORIZONTAL_SIGMA = 0.24;
    private static final double VERTICAL_SIGMA = 0.18;
    private static final double LOG_TWO = Math.log(2);
    private final Random random = new Random(RANDOM_SEED);
    private final SpatialModel grid = new SpatialModel();
    private final CharacterModel model;
    private final TouchDecoder decoder;
    private double negativeLog;
    private long words, symbols, letters, errors, fixes, regressions;

    CharacterBenchmark(CharacterModel model) {
        this.model = model;
        decoder = new TouchDecoder(model);
    }

    public static void main(String[] args) throws IOException {
        if (args.length < 2) throw new IllegalArgumentException("Usage: CharacterBenchmark MODEL HOLDOUT [...]");
        try (InputStream stream = Files.newInputStream(Paths.get(args[0]))) {
            CharacterModel model = CharacterModel.read(stream);
            for (int index = 1; index < args.length; index++) {
                Path path = Paths.get(args[index]);
                CharacterBenchmark result = new CharacterBenchmark(model);
                result.evaluate(path);
                System.out.println(path.getFileName() + " " + result.summary());
            }
        }
    }

    private void evaluate(Path path) throws IOException {
        try (BufferedReader reader = Files.newBufferedReader(path)) {
            String line;
            while ((line = reader.readLine()) != null) EnglishTokens.each(line, this::measure);
        }
    }

    void measure(String text, int start, int end) {
        String word = text.substring(start, end).toLowerCase(Locale.ROOT);
        negativeLog -= model.logScore(word);
        symbols += word.length() + 1; // Word end is a predicted symbol.
        if (++words % SIMULATE_EVERY == 0) simulate(word);
    }

    private void simulate(String word) {
        float[] xs = new float[word.length()];
        float[] ys = new float[word.length()];
        StringBuilder before = new StringBuilder();
        for (int i = 0; i < word.length(); i++) {
            KeyLayout.Key key = KeyLayout.key(String.valueOf(Character.toUpperCase(word.charAt(i))));
            xs[i] = (float) (key.centerX() + random.nextGaussian() * HORIZONTAL_SIGMA);
            ys[i] = (float) (key.centerY() + random.nextGaussian() * VERTICAL_SIGMA);
            String hit = grid.predict(xs[i], ys[i]);
            // Score the letter-only decoder only on complete letter runs.
            if (hit == null || hit.length() != 1 || !Character.isUpperCase(hit.charAt(0))) return;
            before.append(Character.toLowerCase(hit.charAt(0)));
        }
        String after = decoder.decode(grid, xs, ys);
        for (int i = 0; i < word.length(); i++) {
            boolean wasError = before.charAt(i) != word.charAt(i);
            boolean isError = after.charAt(i) != word.charAt(i);
            letters++;
            if (wasError) errors++;
            if (wasError && !isError) fixes++;
            if (!wasError && isError) regressions++;
        }
    }

    String summary() {
        if (symbols == 0) throw new IllegalArgumentException("No words in holdout");
        return String.format(Locale.ROOT,
                "%d words, %.4f bits/symbol. Simulated %d letters, errors %d -> %d, fixed %d, introduced %d.",
                words, negativeLog / (symbols * LOG_TWO), letters, errors, errors - fixes + regressions,
                fixes, regressions);
    }
}
