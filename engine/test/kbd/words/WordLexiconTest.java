package kbd.words;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.CRC32;

public final class WordLexiconTest {
    private static final int HEADER_BYTES = 13;
    private static final int CHECKSUM_BYTES = 4;
    private static final String LONG_WORD = "abcdefghijklmnopqrstuvwxyzabcdef";

    public static void main(String[] args) throws IOException {
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("terminal", 70_000);
        counts.put("cater", 258);
        counts.put("cat", 3);
        counts.put(LONG_WORD, 7);
        counts.put("common", 2);
        WordLexicon lexicon = WordLexicon.fromCounts(counts);
        checkFrequencies(lexicon);
        byte[] encoded = encode(lexicon);
        WordLexicon decoded = WordLexicon.read(new ByteArrayInputStream(encoded));
        checkFrequencies(decoded);
        check(Arrays.equals(encoded, encode(decoded)), "Binary round trip changed the lexicon");
        check(WordLexicon.read(new ByteArrayInputStream(encode(WordLexicon.empty()))).size() == 0,
                "Empty lexicon did not round trip");

        byte[] wrongVersion = encoded.clone();
        wrongVersion[4]++;
        expectInvalid(wrongVersion);
        byte[] damage = encoded.clone();
        damage[HEADER_BYTES]++;
        expectInvalid(damage);
        expectInvalid(Arrays.copyOf(encoded, encoded.length - 1));
        expectInvalid(Arrays.copyOf(encoded, encoded.length + 1));

        byte[] invalidLetter = encoded.clone();
        invalidLetter[HEADER_BYTES + 1] = 'A';
        expectInvalid(checksummed(invalidLetter));
        byte[] invalidLength = encoded.clone();
        invalidLength[HEADER_BYTES] = 0;
        expectInvalid(checksummed(invalidLength));

        Map<String, Integer> pair = new LinkedHashMap<>();
        pair.put("cat", 3);
        pair.put("dog", 3);
        byte[] sorted = encode(WordLexicon.fromCounts(pair));
        int secondWordOffset = HEADER_BYTES + 7;
        byte[] duplicate = sorted.clone();
        System.arraycopy(duplicate, HEADER_BYTES + 1, duplicate, secondWordOffset, "cat".length());
        expectInvalid(checksummed(duplicate));
        byte[] unsorted = sorted.clone();
        unsorted[secondWordOffset] = 'a';
        expectInvalid(checksummed(unsorted));
        byte[] invalidCount = sorted.clone();
        invalidCount[HEADER_BYTES + 5] = 2;
        expectInvalid(checksummed(invalidCount));
    }

    private static void checkFrequencies(WordLexicon lexicon) {
        check(lexicon.size() == 4, "Unexpected lexicon size");
        check(lexicon.frequency("cat") == 3, "Prefix frequency changed");
        check(lexicon.frequency("cater") == 258, "Two-byte frequency changed");
        check(lexicon.frequency("terminal") == WordLexicon.MAX_FREQUENCY, "Frequency did not saturate");
        check(lexicon.frequency(LONG_WORD) == 7, "32-character term was lost");
        for (String absent : new String[] {"", "ca", "CAT", "cat1", "café", "cats", "common", null}) {
            check(lexicon.frequency(absent) == 0, "Unexpected frequency for " + absent);
        }
    }

    private static byte[] encode(WordLexicon lexicon) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        lexicon.write(output);
        return output.toByteArray();
    }

    private static byte[] checksummed(byte[] corrupt) {
        int checksumOffset = corrupt.length - CHECKSUM_BYTES;
        CRC32 crc = new CRC32();
        crc.update(corrupt, HEADER_BYTES, checksumOffset - HEADER_BYTES);
        return ByteBuffer.wrap(corrupt).putInt(checksumOffset, (int) crc.getValue()).array();
    }

    private static void expectInvalid(byte[] data) {
        try {
            WordLexicon.read(new ByteArrayInputStream(data));
            throw new AssertionError("Accepted malformed lexicon");
        } catch (IOException expected) {
            // A complete, valid table is required before lookups become available.
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
