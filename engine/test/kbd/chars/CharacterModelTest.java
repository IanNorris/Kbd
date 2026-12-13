package kbd.chars;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.zip.CRC32;

public final class CharacterModelTest {
    private static final int REPETITIONS = 48;
    private static final int HEADER_LENGTH = 9;
    private static final int CHECKSUM_LENGTH = 4;
    private static final double EPSILON = 0.000001;

    public static void main(String[] args) throws IOException {
        CharacterModel.Trainer trainer = new CharacterModel.Trainer();
        for (int count = 0; count < REPETITIONS; count++) {
            trainer.addWord("Are");
            trainer.addWord("xarz");
        }
        check(trainer.tokenCount() == 2 * REPETITIONS, "Unexpected token count");
        CharacterModel model = trainer.build();
        check(model.logProbability("ar", 'e') > model.logProbability("ar", 'z'), "Leading context was lost");
        check(model.logProbability("xar", 'z') > model.logProbability("xar", 'e'), "Full context was lost");
        check(model.logProbability("aar", 'z') > model.logProbability("aar", 'q'), "Unseen context did not back off");
        close(model.logProbability("xxar", 'z'), model.logProbability("xar", 'z'));
        check(model.logProbability("are", '$') > model.logProbability("are", 'z'), "End marker was lost");
        double combined = model.logProbability("", 'a') + model.logProbability("a", 'r')
                + model.logProbability("ar", 'e') + model.logProbability("are", '$');
        close(combined, model.logScore("are"));
        close(model.logProbability("", '$'), model.logScore(""));
        check(model.logScore("are") > model.logScore("zzz"), "Observed word should score above an unseen one");

        for (String prefix : new String[] {"", "a", "ar", "xar", "zzz"}) {
            double total = Math.exp(model.logProbability(prefix, '$'));
            for (char next = 'a'; next <= 'z'; next++) total += Math.exp(model.logProbability(prefix, next));
            close(1, total);
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        model.write(output);
        byte[] binary = output.toByteArray();
        check(binary.length < 500_000, "Model exceeds its binary size budget");
        CharacterModel decoded = CharacterModel.read(new ByteArrayInputStream(binary));
        close(model.logScore("xarz"), decoded.logScore("xarz"));
        output.reset();
        decoded.write(output);
        check(Arrays.equals(binary, output.toByteArray()), "Binary round trip changed the model");

        expectInvalid(Arrays.copyOf(binary, binary.length - 1));
        expectInvalid(Arrays.copyOf(binary, binary.length + 1));
        byte[] wrongVersion = binary.clone();
        wrongVersion[4]++;
        expectInvalid(wrongVersion);
        byte[] damaged = binary.clone();
        damaged[HEADER_LENGTH]++;
        expectInvalid(damaged);
        byte[] invalidMass = binary.clone();
        Arrays.fill(invalidMass, HEADER_LENGTH, binary.length - CHECKSUM_LENGTH, (byte) 0);
        CRC32 crc = new CRC32();
        crc.update(invalidMass, HEADER_LENGTH, binary.length - HEADER_LENGTH - CHECKSUM_LENGTH);
        ByteBuffer.wrap(invalidMass).putInt(binary.length - CHECKSUM_LENGTH, (int) crc.getValue());
        expectInvalid(invalidMass);

        try {
            trainer.addWord("invalid-token");
            throw new AssertionError("Invalid token was counted");
        } catch (IllegalArgumentException expected) {
            check(trainer.tokenCount() == 2 * REPETITIONS, "Invalid token changed the count");
        }
        try {
            model.logProbability("a1abc", 'a');
            throw new AssertionError("Invalid prefix was accepted");
        } catch (IllegalArgumentException expected) {
            // The public scoring alphabet excludes digits.
        }
    }

    private static void expectInvalid(byte[] encoded) {
        try {
            CharacterModel.read(new ByteArrayInputStream(encoded));
            throw new AssertionError("Invalid binary was accepted");
        } catch (IOException expected) {
            // Model readers validate the whole payload before exposing it to the keyboard.
        }
    }

    private static void close(double expected, double actual) {
        check(Double.isFinite(actual) && Math.abs(expected - actual) <= EPSILON,
                "Expected " + expected + ", got " + actual);
    }

    private static void check(boolean success, String message) {
        if (!success) throw new AssertionError(message);
    }
}
