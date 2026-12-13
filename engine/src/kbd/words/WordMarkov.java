package kbd.words;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.zip.CRC32;

/** Immutable corpus continuations. Word IDs and sorted row offsets index a packed payload. */
public final class WordMarkov {
    public static final int MAX_ORDER = 2;
    public static final int MAX_NEXT = 12;
    public static final int MAX_WORD_LENGTH = 32;
    public static final int MAX_VOCABULARY = 60_000;
    public static final int MAX_CONTEXTS = 80_000;
    private static final int MAGIC = 0x4b574d4b; // KWMK
    private static final int VERSION = 1;
    private static final int MAX_BYTES = 6_000_000;
    private static final int HEADER = 6;
    private static final int ROW_HEADER = 9;
    private static final int EDGE_BYTES = 6;
    private static final int WORD_SHIFT = 16;
    private static final int WORD_MASK = 0xffff;
    private static final WordMarkov EMPTY = new WordMarkov(new byte[HEADER], new int[0], new int[0]);

    private final byte[] data;
    private final int[] words;
    private final int[] rows;

    private WordMarkov(byte[] data, int[] words, int[] rows) {
        this.data = data;
        this.words = words;
        this.rows = rows;
    }

    public static WordMarkov empty() {
        return EMPTY;
    }

    /** Reads a complete model. The caller owns the stream. */
    public static WordMarkov read(InputStream stream) throws IOException {
        DataInputStream input = new DataInputStream(stream);
        if (input.readInt() != MAGIC) throw new IOException("Unknown word Markov format");
        if (input.readUnsignedByte() != VERSION) throw new IOException("Unsupported word Markov version");
        int bytes = input.readInt();
        if (bytes < HEADER || bytes > MAX_BYTES) throw new IOException("Invalid word Markov size");
        byte[] data = new byte[bytes];
        input.readFully(data);
        if (input.readInt() != checksum(data)) throw new IOException("Word Markov checksum mismatch");
        if (input.read() != -1) throw new IOException("Unexpected data after word Markov model");
        return index(data);
    }

    /** Writes a complete model. The caller owns the stream. */
    public void write(OutputStream stream) throws IOException {
        DataOutputStream output = new DataOutputStream(stream);
        output.writeInt(MAGIC);
        output.writeByte(VERSION);
        output.writeInt(data.length);
        output.write(data);
        output.writeInt(checksum(data));
    }

    public int contextCount() {
        return rows.length;
    }

    /**
     * Returns ranked continuations by suffix, longest suffix first. An unknown word
     * breaks context. A word may occur once for each available suffix order.
     */
    public List<Next> next(List<String> foldedContext) {
        int length = foldedContext.size();
        if (length == 0 || rows.length == 0) return Collections.emptyList();
        int last = wordId(foldedContext.get(length - 1));
        if (last == 0) return Collections.emptyList();
        List<Next> result = new ArrayList<>(MAX_ORDER * MAX_NEXT);
        if (length > 1) {
            int previous = wordId(foldedContext.get(length - 2));
            if (previous != 0) append(result, contextKey(previous, last), MAX_ORDER);
        }
        append(result, contextKey(0, last), 1);
        return result.isEmpty() ? Collections.emptyList() : Collections.unmodifiableList(result);
    }

    /** Encodes one or two nonzero IDs. Use zero as the previous ID for a one-word row. */
    public static int contextKey(int previous, int last) {
        return (previous << WORD_SHIFT) | last;
    }

    /**
     * Packs a sorted training table. Vocabulary IDs are one-based. Context keys must
     * be in unsigned order, followed by ranked edges for each row.
     */
    public static WordMarkov pack(List<String> vocabulary, int[] keys, int[] totals, int[] starts,
                                  int[] followers, int[] counts) throws IOException {
        if (vocabulary.size() > MAX_VOCABULARY || keys.length > MAX_CONTEXTS || totals.length != keys.length
                || starts.length != keys.length + 1 || followers.length != counts.length
                || starts[0] != 0 || starts[keys.length] != followers.length) {
            throw new IOException("Invalid word Markov table dimensions");
        }
        long bytes = HEADER + (long) keys.length * ROW_HEADER + (long) followers.length * EDGE_BYTES;
        for (String word : vocabulary) {
            if (word == null || word.isEmpty() || word.length() > MAX_WORD_LENGTH) {
                throw new IOException("Invalid word Markov vocabulary");
            }
            bytes += word.length() + 1;
        }
        if (bytes > MAX_BYTES) throw new IOException("Word Markov table is too large");
        ByteArrayOutputStream payload = new ByteArrayOutputStream((int) bytes);
        DataOutputStream output = new DataOutputStream(payload);
        output.writeShort(vocabulary.size());
        output.writeInt(keys.length);
        for (String word : vocabulary) {
            output.writeByte(word.length());
            for (int index = 0; index < word.length(); index++) {
                char letter = word.charAt(index);
                if (letter > 127) throw new IOException("Invalid word Markov vocabulary letter");
                output.writeByte(letter);
            }
        }
        for (int row = 0; row < keys.length; row++) {
            int size = starts[row + 1] - starts[row];
            if (size < 1 || size > MAX_NEXT || starts[row + 1] > followers.length) {
                throw new IOException("Invalid word Markov row size");
            }
            output.writeInt(keys[row]);
            output.writeInt(totals[row]);
            output.writeByte(size);
            for (int edge = starts[row]; edge < starts[row + 1]; edge++) {
                if (followers[edge] < 1 || followers[edge] > vocabulary.size()) {
                    throw new IOException("Invalid word Markov follower ID");
                }
                output.writeShort(followers[edge]);
                output.writeInt(counts[edge]);
            }
        }
        return index(payload.toByteArray());
    }

    public static final class Next {
        public final String word;
        public final int count;
        public final int total;
        public final int order;

        private Next(String word, int count, int total, int order) {
            this.word = word;
            this.count = count;
            this.total = total;
            this.order = order;
        }
    }

    private void append(List<Next> result, int key, int order) {
        int low = 0;
        int high = rows.length - 1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            int offset = rows[middle];
            int compare = Integer.compareUnsigned(key, integer(data, offset));
            if (compare < 0) high = middle - 1;
            else if (compare > 0) low = middle + 1;
            else {
                int total = integer(data, offset + 4);
                int edges = data[offset + 8];
                for (int edge = offset + ROW_HEADER; edges > 0; edges--, edge += EDGE_BYTES) {
                    int word = words[shortValue(data, edge) - 1];
                    String text = new String(data, word + 1, data[word], StandardCharsets.US_ASCII);
                    result.add(new Next(text, integer(data, edge + 2), total, order));
                }
                return;
            }
        }
    }

    private int wordId(String word) {
        if (word == null || word.isEmpty() || word.length() > MAX_WORD_LENGTH) return 0;
        int low = 0;
        int high = words.length - 1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            int offset = words[middle];
            int compare = compareWord(data, offset, word);
            if (compare < 0) high = middle - 1;
            else if (compare > 0) low = middle + 1;
            else return middle + 1;
        }
        return 0;
    }

    private static WordMarkov index(byte[] data) throws IOException {
        int vocabulary = shortValue(data, 0);
        int contexts = integer(data, 2);
        if (vocabulary > MAX_VOCABULARY || contexts < 0 || contexts > MAX_CONTEXTS
                || HEADER + vocabulary * 2 + contexts * (ROW_HEADER + EDGE_BYTES) > data.length) {
            throw new IOException("Invalid word Markov header");
        }
        int[] words = new int[vocabulary];
        int offset = HEADER;
        for (int word = 0; word < vocabulary; word++) {
            words[word] = offset;
            offset = checkWord(data, offset, word == 0 ? -1 : words[word - 1]);
        }
        int[] rows = new int[contexts];
        int[] seen = new int[vocabulary + 1];
        int previous = 0;
        for (int row = 0; row < contexts; row++) {
            if (offset + ROW_HEADER > data.length) throw new IOException("Missing word Markov row");
            rows[row] = offset;
            int key = integer(data, offset);
            if (Integer.compareUnsigned(key, previous) <= 0 || (key >>> WORD_SHIFT) > vocabulary
                    || (key & WORD_MASK) < 1 || (key & WORD_MASK) > vocabulary) {
                throw new IOException("Invalid word Markov context key");
            }
            previous = key;
            offset = checkRow(data, offset, seen, row + 1);
        }
        if (offset != data.length) throw new IOException("Unexpected data inside word Markov model");
        return contexts == 0 ? EMPTY : new WordMarkov(data, words, rows);
    }

    private static int checkWord(byte[] data, int start, int previous) throws IOException {
        if (start >= data.length) throw new IOException("Missing word Markov vocabulary entry");
        int length = data[start];
        int end = start + 1 + length;
        if (length < 1 || length > MAX_WORD_LENGTH || end > data.length) {
            throw new IOException("Invalid word Markov vocabulary length");
        }
        for (int index = start + 1; index < end; index++) {
            if (!letter(data[index]) && (data[index] != '\'' || index == start + 1 || index + 1 == end
                    || !letter(data[index - 1]) || !letter(data[index + 1]))) {
                throw new IOException("Invalid word Markov vocabulary letter");
            }
        }
        if (previous >= 0) {
            int common = Math.min(data[previous], length);
            int compare = 0;
            for (int index = 1; index <= common && compare == 0; index++) {
                compare = data[start + index] - data[previous + index];
            }
            if (compare < 0 || (compare == 0 && length <= data[previous])) {
                throw new IOException("Word Markov vocabulary is not strictly sorted");
            }
        }
        return end;
    }

    private static int checkRow(byte[] data, int start, int[] seen, int stamp) throws IOException {
        int total = integer(data, start + 4);
        int edges = data[start + 8];
        int end = start + ROW_HEADER + edges * EDGE_BYTES;
        if (total < 1 || edges < 1 || edges > MAX_NEXT || end > data.length) {
            throw new IOException("Invalid word Markov row");
        }
        long sum = 0;
        int lastCount = Integer.MAX_VALUE;
        int lastWord = 0;
        for (int offset = start + ROW_HEADER; offset < end; offset += EDGE_BYTES) {
            int word = shortValue(data, offset);
            int count = integer(data, offset + 2);
            if (word < 1 || word >= seen.length || seen[word] == stamp || count < 1
                    || count > lastCount || (count == lastCount && word <= lastWord)) {
                throw new IOException("Invalid word Markov continuation");
            }
            seen[word] = stamp;
            sum += count;
            lastCount = count;
            lastWord = word;
        }
        if (sum > total) throw new IOException("Invalid word Markov context total");
        return end;
    }

    private static int compareWord(byte[] data, int offset, String word) {
        int common = Math.min(data[offset], word.length());
        for (int index = 0; index < common; index++) {
            int compare = word.charAt(index) - data[offset + index + 1];
            if (compare != 0) return compare;
        }
        return word.length() - data[offset];
    }

    private static boolean letter(byte value) {
        return value >= 'a' && value <= 'z';
    }

    private static int shortValue(byte[] data, int offset) {
        return ((data[offset] & 0xff) << 8) | (data[offset + 1] & 0xff);
    }

    private static int integer(byte[] data, int offset) {
        return (shortValue(data, offset) << WORD_SHIFT) | shortValue(data, offset + 2);
    }

    private static int checksum(byte[] data) {
        CRC32 checksum = new CRC32();
        checksum.update(data);
        return (int) checksum.getValue();
    }
}
