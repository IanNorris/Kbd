package kbd.words;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public final class TextTrainingTest {
    public static void main(String[] args) throws IOException {
        adjacentMessagesAndBlankLines();
        filteringResetsContext();
        preservesUnicodeWords();
        rejectsMalformedAndEmptyText();
        enforcesSizeLimits();
        boundsModel();
    }

    private static void adjacentMessagesAndBlankLines() throws IOException {
        String file = "\ufeffSilver fox.\r\nJumps high!\r\n \t\r\nBlue sky\rBright stars\u2028\u2028Night falls";
        TextTraining training = read(file);
        assert training.lineCount() == 7 : training.lineCount();
        assert training.messageCount() == 5 : training.messageCount();
        assert training.blankLineCount() == 2 : training.blankLineCount();
        assert training.skippedLineCount() == 0;
        assert training.byteCount() == file.getBytes(StandardCharsets.UTF_8).length;
        assert training.wordCount() == 10 : training.wordCount();
        assert training.vocabularyCount() == 10 : training.vocabularyCount();
        assert count(training, "silver fox", "jumps") == 1;
        assert count(training, "fox jumps", "high") == 1;
        assert count(training, "high", "blue") == 0;
        assert count(training, "blue sky", "bright") == 1;
        assert count(training, "stars", "night") == 0;
        assert count(training, LanguageModel.OPENING, "blue") == 1;
        assert count(training, LanguageModel.OPENING, "night") == 1;
        assert read("One line\r\n").lineCount() == 1;
    }

    private static void filteringResetsContext() throws IOException {
        TextTraining training = read("Silver fox\nFiltered hello@sample.invalid orange\nBlue sky\n"
            + "Hidden https://sample.invalid route\nBright stars\nSecret token: Zqywx\nNight falls\n"
            + "Numbers +1 (555) 010-0000 here\nRed rose\nRef sample.invalid\nWhite foam\n"
            + "Username snake_case slash/path part-identifier mix3d mixedCase\n    \n"
            + "block -----BEGIN PRIVATE KEY-----\nfirst project9 last");
        assert training.skippedLineCount() == 6 : training.skippedLineCount();
        assert training.blankLineCount() == 1;
        assert count(training, "fox", "blue") == 0;
        assert count(training, "sky", "bright") == 0;
        assert count(training, "stars", "night") == 0;
        assert count(training, "falls", "red") == 0;
        assert count(training, "rose", "white") == 0;
        assert count(training, "first", "last") == 0;
        for (String word : Arrays.asList("filtered", "hello", "orange", "hidden", "route", "zqywx",
                "numbers", "sample", "invalid", "snake", "case", "slash", "identifier", "mix", "block", "project")) {
            assert count(training, "", word) == 0 : word;
        }
        assert count(training, "", "first") == 1;
        assert count(training, "", "last") == 1;
    }

    private static void preservesUnicodeWords() throws IOException {
        TextTraining training = read("«你好» café O’Brien don’t\nCafe\u0301 mañana\u00a0世界");
        assert count(training, "", "你好") == 1;
        assert count(training, "", "café") == 1;
        assert count(training, "", "cafe\u0301") == 1;
        assert count(training, "café", "o'brien") == 1;
        assert count(training, "don't", "cafe\u0301") == 1;
        assert count(training, "mañana", "世界") == 1;
    }

    private static void rejectsMalformedAndEmptyText() throws IOException {
        for (byte[] bad : new byte[][] {{(byte) 0xc0, (byte) 0xaf}, {(byte) 0xe2, (byte) 0x82},
                {0, 2}, {(byte) 0xed, (byte) 0xa0, (byte) 0x80}}) {
            try (InputStream stream = new SequenceInputStream(bytes("Usable words\n"), new ByteArrayInputStream(bad))) {
                TextTraining.read(stream);
                throw new AssertionError("Malformed input accepted");
            } catch (TextTraining.InvalidText expected) {
                // Reject a damaged tail even after usable words have been read.
            }
        }
        for (String file : Arrays.asList("", " \t\r\n\n", "\ufeff", "123_456\nuser@sample.invalid")) {
            try {
                read(file);
                throw new AssertionError("Empty corpus accepted");
            } catch (TextTraining.NoWords expected) {
                assert expected.lineCount() == expected.blankLineCount() + expected.skippedLineCount();
            }
        }
    }

    private static void enforcesSizeLimits() throws IOException {
        char[] full = new char[TextTraining.MAX_LINE_CHARS];
        Arrays.fill(full, '.');
        full[0] = '1';
        String padded = new String(full);
        TextTraining accepted = read(padded + "\nOne message");
        assert accepted.lineCount() == 2;
        assert accepted.skippedLineCount() == 1;
        try {
            TextTraining.read(new RepeatedByte('x', TextTraining.MAX_LINE_CHARS + 1));
            throw new AssertionError("Oversized line accepted");
        } catch (TextTraining.LimitExceeded expected) {
            // The line budget applies before tokenizing.
        }
        String first = "One message\n";
        int tail = TextTraining.MAX_FILE_MIB * 1024 * 1024 - first.length();
        try (InputStream exact = new SequenceInputStream(bytes(first), new RepeatedByte('\n', tail))) {
            assert TextTraining.read(exact).byteCount() == first.length() + tail;
        }
        try (InputStream large = new SequenceInputStream(bytes(first), new RepeatedByte('\n', tail + 1))) {
            TextTraining.read(large);
            throw new AssertionError("Oversized file accepted");
        } catch (TextTraining.LimitExceeded expected) {
            // Byte budgets include whitespace and still require EOF.
        }
        StringBuilder words = new StringBuilder();
        for (int i = 0; i <= TextTraining.MAX_WORDS; i++) words.append("galaxy\n");
        try {
            read(words.toString());
            throw new AssertionError("Word budget exceeded");
        } catch (TextTraining.LimitExceeded expected) {
            // Repetition also consumes the observation budget.
        }
    }

    private static void boundsModel() throws IOException {
        StringBuilder file = new StringBuilder();
        for (int i = 0; i < 3600; i++) {
            file.append("word");
            file.append((char) ('a' + i / 676));
            file.append((char) ('a' + i / 26 % 26));
            file.append((char) ('a' + i % 26));
            file.append('\n');
        }
        TextTraining training = read(file.toString());
        assert training.wordCount() == 3600;
        assert training.vocabularyCount() == 3072;
        assert training.transitionCount() == 3072;
    }

    private static TextTraining read(String file) throws IOException {
        return TextTraining.read(bytes(file));
    }

    private static InputStream bytes(String file) {
        return new ByteArrayInputStream(file.getBytes(StandardCharsets.UTF_8));
    }

    private static int count(TextTraining training, String context, String word) {
        return training.model().terms(context).getOrDefault(word, 0);
    }

    private static final class RepeatedByte extends InputStream {
        final byte value;
        int remaining;

        RepeatedByte(char value, int count) {
            this.value = (byte) value;
            remaining = count;
        }

        @Override public int read() {
            return remaining-- > 0 ? value & 0xff : -1;
        }

        @Override public int read(byte[] bytes, int offset, int length) {
            if (remaining <= 0) return -1;
            int count = Math.min(length, remaining);
            Arrays.fill(bytes, offset, offset + count, value);
            remaining -= count;
            return count;
        }
    }
}
