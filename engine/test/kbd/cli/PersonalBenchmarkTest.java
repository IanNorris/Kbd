package kbd.cli;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import kbd.words.WordLexicon;
import kbd.words.WordMarkov;

public final class PersonalBenchmarkTest {
    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("personal-benchmark-");
        Path lexicon = directory.resolve("lexicon");
        Path model = directory.resolve("model");
        Path train = directory.resolve("training-marker.txt");
        Path test = directory.resolve("test-marker.txt");
        try {
            try (OutputStream words = Files.newOutputStream(lexicon);
                 OutputStream transitions = Files.newOutputStream(model)) {
                WordLexicon.empty().write(words);
                WordMarkov.empty().write(transitions);
            }
            Files.write(train, "zernap blenvox\nzernap blenvox\nzernap blenvox\nzernap blenvox\n"
                    .getBytes(StandardCharsets.UTF_8));
            Files.write(test, "zernap blenvox\nxarnix\nxarnix\nxarnix\nxarnix\n".getBytes(StandardCharsets.UTF_8));
            String[] inputs = {lexicon.toString(), model.toString(), train.toString(), test.toString()};
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            ByteArrayOutputStream diagnostics = new ByteArrayOutputStream();
            try (PrintStream out = new PrintStream(data, true, "UTF-8");
                 PrintStream errors = new PrintStream(diagnostics, true, "UTF-8")) {
                assert PersonalBenchmark.run(inputs, out, errors) == 0;
                String report = data.toString("UTF-8");
                assert report.contains("Stock all by 3, center 0/6 (0.0%), any 0/6 (0.0%)") : report;
                // The repeated opening now appears alongside the contextual next-word prediction.
                assert report.contains("Personalized all by 0, center 1/6 (16.7%), any 2/6 (33.3%)") : report;
                assert report.contains("Personalized 4+ by 3, center 2/6 (33.3%), any 2/6 (33.3%)") : report;
                assert !report.contains("zernap") && !report.contains("blenvox") && !report.contains("xarnix");
                assert !report.contains("marker");
                assert diagnostics.size() == 0;

                data.reset();
                inputs[3] = directory.resolve("missing-marker.txt").toString();
                assert PersonalBenchmark.run(inputs, out, errors) == 1;
                assert data.size() == 0;
                assert diagnostics.size() > 0 && !diagnostics.toString("UTF-8").contains("marker");
            }
        } finally {
            Files.deleteIfExists(test);
            Files.deleteIfExists(train);
            Files.deleteIfExists(model);
            Files.deleteIfExists(lexicon);
            Files.deleteIfExists(directory);
        }
    }
}
