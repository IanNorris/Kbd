package kbd.words;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

/** Immutable ASCII word frequencies backed by a compact binary-search table. */
public final class WordLexicon {
    public static final int MIN_WORD_LENGTH = 3;
    public static final int MAX_WORD_LENGTH = 32;
    public static final int MAX_FREQUENCY = 0xffff;
    private static final int MIN_FREQUENCY = 3;
    private static final int MAGIC = 0x4b4c4558; // KLEX
    private static final int VERSION = 1;
    private static final int MAX_TERMS = 1_000_000;
    private static final int ENTRY_OVERHEAD = 3; // Length byte and two count bytes.
    private static final WordLexicon EMPTY = new WordLexicon(new byte[0], new int[0]);

    private final byte[] data;
    private final int[] offsets;
    final RescueIndex rescueIndex;

    private WordLexicon(byte[] data, int[] offsets) {
        this.data = data;
        this.offsets = offsets;
        rescueIndex = RescueIndex.build(this);
    }

    public static WordLexicon empty() {
        return EMPTY;
    }

    /** Reads a complete lexicon. The caller owns the stream. */
    public static WordLexicon read(InputStream stream) throws IOException {
        DataInputStream input = new DataInputStream(stream);
        if (input.readInt() != MAGIC) throw new IOException("Unknown word lexicon format");
        if (input.readUnsignedByte() != VERSION) throw new IOException("Unsupported word lexicon version");
        int terms = input.readInt();
        int bytes = input.readInt();
        if (terms < 0 || terms > MAX_TERMS || bytes < terms * entrySize(MIN_WORD_LENGTH)
                || bytes > terms * entrySize(MAX_WORD_LENGTH)) {
            throw new IOException("Invalid word lexicon size");
        }
        byte[] data = new byte[bytes];
        input.readFully(data);
        if (input.readInt() != checksum(data)) throw new IOException("Word lexicon checksum mismatch");
        if (input.read() != -1) throw new IOException("Unexpected data after word lexicon");
        return terms == 0 ? empty() : new WordLexicon(data, readOffsets(data, terms));
    }

    /** Builds a lexicon from lowercase ASCII corpus counts. */
    public static WordLexicon fromCounts(Map<String, Integer> counts) {
        List<Map.Entry<String, Integer>> retained = new ArrayList<>();
        int bytes = 0;
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            String word = entry.getKey();
            Integer frequency = entry.getValue();
            if (!validWord(word) || frequency == null || frequency < 0) {
                throw new IllegalArgumentException("Invalid word lexicon counts");
            }
            if (frequency >= MIN_FREQUENCY) {
                if (retained.size() == MAX_TERMS) throw new IllegalArgumentException("Too many lexicon terms");
                retained.add(entry);
                bytes += entrySize(word.length());
            }
        }
        if (retained.isEmpty()) return empty();
        retained.sort(Comparator.comparing(Map.Entry::getKey));
        return pack(retained, bytes);
    }

    /** Writes a complete lexicon. The caller owns the stream. */
    public void write(OutputStream stream) throws IOException {
        DataOutputStream output = new DataOutputStream(stream);
        output.writeInt(MAGIC);
        output.writeByte(VERSION);
        output.writeInt(offsets.length);
        output.writeInt(data.length);
        output.write(data);
        output.writeInt(checksum(data));
    }

    public int size() {
        return offsets.length;
    }

    /** Returns the saturated corpus frequency, or zero if the word is absent. */
    public int frequency(String lowercaseAscii) {
        return frequencyOf(lowercaseAscii);
    }

    int frequencyOf(CharSequence lowercaseAscii) {
        return frequencyOf(lowercaseAscii, 0, size());
    }

    int frequencyOf(CharSequence lowercaseAscii, int first, int after) {
        if (lowercaseAscii == null || !validLength(lowercaseAscii.length())) return 0;
        int low = first;
        int high = after - 1;
        while (low <= high) {
            int middle = low + (high - low) / 2;
            int offset = offsets[middle];
            int comparison = compare(lowercaseAscii, offset);
            if (comparison < 0) high = middle - 1;
            else if (comparison > 0) low = middle + 1;
            else return readFrequency(data, offset);
        }
        return 0;
    }

    boolean hasPrefix(CharSequence asciiPrefix) {
        if (asciiPrefix == null || asciiPrefix.length() > MAX_WORD_LENGTH) return false;
        int index = lowerBound(asciiPrefix, 0, size());
        return index < size() && lengthAt(index) >= asciiPrefix.length()
                && compareLetters(asciiPrefix, offsets[index], asciiPrefix.length()) == 0;
    }

    int prefixEnd(String prefix) {
        // This sentinel sorts after every letter in the ASCII dictionary.
        return lowerBound(prefix + (char) ('z' + 1));
    }

    int lowerBound(String key) {
        return lowerBound(key, 0, size());
    }

    int lowerBound(CharSequence key, int first, int after) {
        int low = first;
        int high = after;
        while (low < high) {
            int middle = low + (high - low) / 2;
            if (compare(key, offsets[middle]) > 0) low = middle + 1;
            else high = middle;
        }
        return low;
    }

    int frequencyAt(int index) {
        return readFrequency(data, offsets[index]);
    }

    int lengthAt(int index) {
        return data[offsets[index]];
    }

    char letterAt(int index, int letter) {
        return (char) data[offsets[index] + 1 + letter];
    }

    String wordAt(int index) {
        int offset = offsets[index];
        return new String(data, offset + 1, data[offset], StandardCharsets.US_ASCII);
    }

    private int compare(CharSequence word, int offset) {
        int length = data[offset];
        int comparison = compareLetters(word, offset, Math.min(length, word.length()));
        return comparison == 0 ? word.length() - length : comparison;
    }

    private int compareLetters(CharSequence word, int offset, int length) {
        for (int index = 0; index < length; index++) {
            int difference = word.charAt(index) - data[offset + 1 + index];
            if (difference != 0) return difference;
        }
        return 0;
    }

    private static WordLexicon pack(List<Map.Entry<String, Integer>> terms, int bytes) {
        byte[] data = new byte[bytes];
        int[] offsets = new int[terms.size()];
        int next = 0;
        for (int index = 0; index < terms.size(); index++) {
            Map.Entry<String, Integer> term = terms.get(index);
            String word = term.getKey();
            offsets[index] = next;
            data[next++] = (byte) word.length();
            for (int letter = 0; letter < word.length(); letter++) data[next++] = (byte) word.charAt(letter);
            int frequency = Math.min(term.getValue(), MAX_FREQUENCY);
            data[next++] = (byte) (frequency >>> 8);
            data[next++] = (byte) frequency;
        }
        return new WordLexicon(data, offsets);
    }

    private static int[] readOffsets(byte[] data, int terms) throws IOException {
        int[] offsets = new int[terms];
        int offset = 0;
        for (int index = 0; index < terms; index++) {
            if (offset >= data.length) throw new IOException("Missing word lexicon entry");
            int length = data[offset];
            if (!validLength(length) || offset + entrySize(length) > data.length) {
                throw new IOException("Invalid word lexicon entry size");
            }
            for (int letter = offset + 1; letter <= offset + length; letter++) {
                if (!asciiLetter(data[letter])) throw new IOException("Invalid word lexicon letter");
            }
            if (readFrequency(data, offset) < MIN_FREQUENCY) throw new IOException("Invalid word lexicon frequency");
            if (index > 0 && compareEntries(data, offsets[index - 1], offset) >= 0) {
                throw new IOException("Word lexicon entries are not strictly sorted");
            }
            offsets[index] = offset;
            offset += entrySize(length);
        }
        if (offset != data.length) throw new IOException("Unexpected data inside word lexicon");
        return offsets;
    }

    private static int compareEntries(byte[] data, int first, int second) {
        int commonLength = Math.min(data[first], data[second]);
        for (int index = 1; index <= commonLength; index++) {
            int difference = data[first + index] - data[second + index];
            if (difference != 0) return difference;
        }
        return data[first] - data[second];
    }

    private static int readFrequency(byte[] data, int offset) {
        int start = offset + 1 + data[offset];
        return ((data[start] & 0xff) << 8) | (data[start + 1] & 0xff);
    }

    private static int entrySize(int wordLength) {
        return wordLength + ENTRY_OVERHEAD;
    }

    private static boolean validWord(String word) {
        return word != null && validLength(word.length()) && validPrefix(word);
    }

    static boolean validPrefix(String word) {
        if (word == null || word.length() > MAX_WORD_LENGTH) return false;
        for (int index = 0; index < word.length(); index++) {
            if (!asciiLetter(word.charAt(index))) return false;
        }
        return true;
    }

    private static boolean validLength(int length) {
        return length >= MIN_WORD_LENGTH && length <= MAX_WORD_LENGTH;
    }

    private static boolean asciiLetter(int letter) {
        return letter >= 'a' && letter <= 'z';
    }

    private static int checksum(byte[] data) {
        CRC32 crc = new CRC32();
        crc.update(data);
        return (int) crc.getValue();
    }
}
