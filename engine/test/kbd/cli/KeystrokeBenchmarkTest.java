package kbd.cli;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import kbd.words.Predictor;

public final class KeystrokeBenchmarkTest {
    public static void main(String[] args) throws Exception {
        KeystrokeBenchmark sample = new KeystrokeBenchmark(new Predictor());
        sample.observe("tomorrow");
        sample.observe("X");
        sample.observe("test@example.com x_y item2");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream text = new PrintStream(output, true, "UTF-8")) {
            sample.report(text, "test");
        }
        String report = output.toString("UTF-8");
        assert report.contains("test all by 3, center 1/2 (50.0%)") : report;
        assert report.contains("test 4+ by 0, center 0/1 (0.0%)") : report;
        assert report.contains("test 4+ by 3, center 1/1 (100.0%), any 1/1 (100.0%)") : report;
    }
}
