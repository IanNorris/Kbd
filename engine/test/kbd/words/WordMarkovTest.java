package kbd.words;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;

public final class WordMarkovTest {
    private static final int FRAME_HEADER = 9;
    private static final int PAYLOAD_HEADER = 6;
    private static final int CHECKSUM_BYTES = 4;

    public static void main(String[] args) throws IOException {
        WordMarkov model = WordMarkov.pack(Arrays.asList("can", "can't", "learn", "run", "we"),
                new int[] {WordMarkov.contextKey(0, 1), WordMarkov.contextKey(5, 1)},
                new int[] {35, 12}, new int[] {0, 2, 3},
                new int[] {4, 2, 3}, new int[] {20, 5, 7});
        byte[] encoded = bytes(model);
        WordMarkov decoded = WordMarkov.read(new ByteArrayInputStream(encoded));
        check(Arrays.equals(encoded, bytes(decoded)), "Round trip changed the model");
        List<WordMarkov.Next> next = decoded.next(Arrays.asList("already", "we", "can"));
        check(next.size() == 3, "Expected both suffixes");
        expect(next.get(0), "learn", 7, 12, 2);
        expect(next.get(1), "run", 20, 35, 1);
        expect(next.get(2), "can't", 5, 35, 1);
        check(decoded.next(Arrays.asList("missing", "can")).size() == 2, "Unknown word should break long context");
        check(decoded.next(Arrays.asList("can", "missing")).isEmpty(), "Unknown tail should break short context");
        check(WordMarkov.read(new ByteArrayInputStream(bytes(WordMarkov.empty())))
                .next(Arrays.asList("can")).isEmpty(), "Empty model exposed a continuation");

        byte[] invalidVersion = encoded.clone();
        invalidVersion[4]++;
        reject(invalidVersion);
        byte[] damaged = encoded.clone();
        damaged[FRAME_HEADER]++;
        reject(damaged);
        reject(Arrays.copyOf(encoded, encoded.length - 1));
        reject(Arrays.copyOf(encoded, encoded.length + 1));

        byte[] invalidWord = encoded.clone();
        invalidWord[FRAME_HEADER + PAYLOAD_HEADER + 1] = '\'';
        reject(checksummed(invalidWord));
        byte[] invalidTotal = encoded.clone();
        int firstRow = FRAME_HEADER + PAYLOAD_HEADER + 4 + 6 + 6 + 4 + 3;
        ByteBuffer.wrap(invalidTotal).putInt(firstRow + 4, 24);
        reject(checksummed(invalidTotal));
    }

    private static void expect(WordMarkov.Next actual, String word, int count, int total, int order) {
        check(word.equals(actual.word) && count == actual.count && total == actual.total && order == actual.order,
                "Unexpected continuation metadata for " + word);
    }

    private static byte[] bytes(WordMarkov model) throws IOException {
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        model.write(stream);
        return stream.toByteArray();
    }

    private static byte[] checksummed(byte[] data) {
        int end = data.length - CHECKSUM_BYTES;
        CRC32 crc = new CRC32();
        crc.update(data, FRAME_HEADER, end - FRAME_HEADER);
        return ByteBuffer.wrap(data).putInt(end, (int) crc.getValue()).array();
    }

    private static void reject(byte[] data) {
        try {
            WordMarkov.read(new ByteArrayInputStream(data));
            throw new AssertionError("Accepted malformed Markov model");
        } catch (IOException expected) {
            // Every model is validated before any predictions are available.
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
