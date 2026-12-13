package kbd.chars;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.CRC32;

/** Immutable character probabilities for ASCII words. */
public final class CharacterModel {
    private static final int MAGIC = 0x4b43484d; // KCHM
    private static final int VERSION = 1;
    private static final int LETTERS = 26;
    private static final int END = LETTERS;
    private static final int OUTCOMES = LETTERS + 1;
    private static final int ORDER = 3;
    private static final int TWO_LETTERS = LETTERS * LETTERS;
    private static final int[] OFFSETS = {0, 1, 1 + LETTERS, 1 + LETTERS + TWO_LETTERS};
    private static final int ROWS = OFFSETS[ORDER] + TWO_LETTERS * LETTERS;
    private static final int TABLE_BYTES = ROWS * OUTCOMES;
    private static final double LOG_SCALE = 16.0; // Bins per natural log unit.
    private static final int MAX_QUANTIZED = 255;
    private static final double BACKOFF_WEIGHT = 12.0;
    private static final double MIN_LOG_ROW_MASS = Math.log(0.96);
    private static final double MAX_LOG_ROW_MASS = Math.log(1.04);
    private static final double[] BIN_MASS = binMass();

    private final byte[] table;
    private final float[] logMass;

    private CharacterModel(byte[] table) {
        this.table = table;
        logMass = new float[ROWS];
        for (int row = 0; row < ROWS; row++) {
            double mass = 0;
            int start = row * OUTCOMES;
            for (int next = 0; next < OUTCOMES; next++) {
                mass += BIN_MASS[unsigned(table[start + next])];
            }
            // Normalizing each row removes the small drift introduced by quantization.
            logMass[row] = (float) Math.log(mass);
        }
    }

    /** Loads a complete model. The caller owns the input stream. */
    public static CharacterModel read(InputStream stream) throws IOException {
        DataInputStream input = new DataInputStream(stream);
        if (input.readInt() != MAGIC) throw new IOException("Unknown character model format");
        if (input.readUnsignedByte() != VERSION) throw new IOException("Unsupported character model version");
        if (input.readInt() != TABLE_BYTES) throw new IOException("Invalid character model size");
        byte[] values = new byte[TABLE_BYTES];
        input.readFully(values);
        if (input.readInt() != checksum(values)) throw new IOException("Character model checksum mismatch");
        if (input.read() != -1) throw new IOException("Unexpected data after character model");
        CharacterModel model = new CharacterModel(values);
        for (float mass : model.logMass) {
            if (mass < MIN_LOG_ROW_MASS || mass > MAX_LOG_ROW_MASS) {
                throw new IOException("Invalid character probability row");
            }
        }
        return model;
    }

    /** Writes a complete model. The caller owns the output stream. */
    public void write(OutputStream stream) throws IOException {
        DataOutputStream output = new DataOutputStream(stream);
        output.writeInt(MAGIC);
        output.writeByte(VERSION);
        output.writeInt(TABLE_BYTES);
        output.write(table);
        output.writeInt(checksum(table));
    }

    /** Natural log of a letter or end marker after a lowercase ASCII prefix. */
    public double logProbability(String prefix, char next) {
        int start = Math.max(0, prefix.length() - ORDER);
        int history = 0;
        for (int index = 0; index < prefix.length(); index++) {
            int letter = letter(prefix.charAt(index));
            if (index >= start) history = history * LETTERS + letter;
        }
        int row = OFFSETS[prefix.length() - start] + history;
        return logAt(row, next == '$' ? END : letter(next));
    }

    /** Natural log probability of a lowercase ASCII word followed by its end marker. */
    public double logScore(String word) {
        double score = 0;
        int history = 0;
        for (int index = 0; index < word.length(); index++) {
            int next = letter(word.charAt(index));
            score += logAt(row(history, index), next);
            history = follow(history, next);
        }
        return score + logAt(row(history, word.length()), END);
    }

    private double logAt(int row, int next) {
        return -unsigned(table[row * OUTCOMES + next]) / LOG_SCALE - logMass[row];
    }

    private static int row(int history, int length) {
        // Short contexts represent leading BOS padding without storing unreachable rows.
        return OFFSETS[Math.min(ORDER, length)] + history;
    }

    private static int follow(int history, int letter) {
        return (history % TWO_LETTERS) * LETTERS + letter;
    }

    private static int letter(char character) {
        int offset = character - 'a';
        if (offset < 0 || offset >= LETTERS) throw new IllegalArgumentException("Expected an ASCII letter");
        return offset;
    }

    private static int foldedLetter(char character) {
        return letter((char) (character | 0x20));
    }

    private static int unsigned(byte value) {
        return value & MAX_QUANTIZED;
    }

    private static int checksum(byte[] values) {
        CRC32 crc = new CRC32();
        crc.update(values);
        return (int) crc.getValue();
    }

    private static double[] binMass() {
        double[] result = new double[MAX_QUANTIZED + 1];
        for (int code = 0; code < result.length; code++) result[code] = Math.exp(-code / LOG_SCALE);
        return result;
    }

    /** Accumulates token counts with fixed memory, independent of corpus size. */
    public static final class Trainer {
        private final long[] counts = new long[TABLE_BYTES];
        private final long[] first = new long[LETTERS * OUTCOMES];
        private final long[] second = new long[TWO_LETTERS * OUTCOMES];
        private final long[] global = new long[OUTCOMES];
        private long tokens;

        public void addWord(String word) {
            addWord(word, 0, word.length());
        }

        /** Counts a nonempty span of ASCII letters, folded to lowercase. */
        public void addWord(CharSequence text, int start, int end) {
            if (start < 0 || end > text.length() || start >= end) {
                throw new IllegalArgumentException("Expected a nonempty word span");
            }
            for (int index = start; index < end; index++) foldedLetter(text.charAt(index));
            int history = 0;
            for (int index = start; index < end; index++) {
                int next = foldedLetter(text.charAt(index));
                count(history, index - start, next);
                history = follow(history, next);
            }
            count(history, end - start, END);
            tokens++;
        }

        public long tokenCount() {
            return tokens;
        }

        public CharacterModel build() {
            if (tokens == 0) throw new IllegalStateException("No word tokens to train on");
            double total = sum(global, 0) + OUTCOMES;
            double[] base = new double[OUTCOMES];
            for (int next = 0; next < OUTCOMES; next++) base[next] = (global[next] + 1.0) / total;
            double[] lowerFirst = interpolate(first, base);
            double[] lowerSecond = interpolate(second, lowerFirst);
            byte[] values = new byte[TABLE_BYTES];
            for (int length = 0; length <= ORDER; length++) {
                double[] fallback = length == 0 ? base : length == 1 ? lowerFirst : lowerSecond;
                int end = length == ORDER ? ROWS : OFFSETS[length + 1];
                for (int row = OFFSETS[length]; row < end; row++) {
                    int index = row * OUTCOMES;
                    int backoff = (row - OFFSETS[length]) % (fallback.length / OUTCOMES) * OUTCOMES;
                    double mass = sum(counts, index) + BACKOFF_WEIGHT;
                    for (int next = 0; next < OUTCOMES; next++) {
                        // An unseen context inherits its suffix distribution. Observations outweigh it as they accrue.
                        double probability = (counts[index + next] + BACKOFF_WEIGHT * fallback[backoff + next]) / mass;
                        long quantized = Math.round(-Math.log(probability) * LOG_SCALE);
                        values[index + next] = (byte) Math.min(quantized, MAX_QUANTIZED);
                    }
                }
            }
            return new CharacterModel(values);
        }

        private void count(int history, int length, int next) {
            counts[row(history, length) * OUTCOMES + next]++;
            global[next]++;
            if (length > 0) first[(history % LETTERS) * OUTCOMES + next]++;
            if (length > 1) second[(history % TWO_LETTERS) * OUTCOMES + next]++;
        }

        private static double[] interpolate(long[] counts, double[] fallback) {
            double[] result = new double[counts.length];
            for (int index = 0; index < counts.length; index += OUTCOMES) {
                int backoff = index % fallback.length;
                double total = sum(counts, index) + BACKOFF_WEIGHT;
                for (int next = 0; next < OUTCOMES; next++) {
                    result[index + next] = (counts[index + next] + BACKOFF_WEIGHT * fallback[backoff + next]) / total;
                }
            }
            return result;
        }

        private static long sum(long[] counts, int index) {
            long total = 0;
            for (int next = 0; next < OUTCOMES; next++) total += counts[index + next];
            return total;
        }
    }
}
