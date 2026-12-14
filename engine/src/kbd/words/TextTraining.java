package kbd.words;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.InterruptedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** A bounded word model built from a UTF-8 message corpus. */
public final class TextTraining {
    public static final int MAX_FILE_MIB = 16;
    public static final int MAX_LINE_CHARS = 16_384;
    public static final int MAX_WORDS = 250_000;
    private static final int MAX_FILE_BYTES = MAX_FILE_MIB * 1024 * 1024;
    private static final int READ_BUFFER_CHARS = 4096;
    private static final int MIN_LONG_NUMBER_DIGITS = 7;
    private static final Pattern ADDRESS = Pattern.compile("@|://|\\bmailto:|[\\p{L}\\p{N}]\\.\\p{L}{2}",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern LONG_NUMBER = Pattern.compile("\\p{Nd}(?:[\\p{Zs}\\t().+\\-]*+\\p{Nd}){"
        + (MIN_LONG_NUMBER_DIGITS - 1) + "}");
    private static final Pattern CREDENTIAL = Pattern.compile("\\b(?:pass(?:word|code|phrase)|"
        + "(?:api|access|secret|private|ssh)[ _-]?(?:key|token)|(?:auth|refresh)[ _-]?token|"
        + "authori[sz]ation|bearer|otp|(?:verification|recovery|security|one[ -]time|2fa)[ _-]?code|"
        + "ssh-(?:rsa|ed25519)|begin [a-z ]{0,48}key)\\b|\\b(?:secret|token|pin)\\s*[=:]",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern HEX_IDENTIFIER = Pattern.compile("[a-fA-F]{16,}");
    private static final String LEADING_PUNCTUATION = "([{\"“‘'«¿¡";
    private static final String TRAILING_PUNCTUATION = ")]},.:;!?\"”’'»…";

    private final LanguageModel model;
    private final int lines, messages, skipped, blank, words, bytes;

    private TextTraining(Scan scan, int bytes) {
        model = scan.model;
        lines = scan.lines;
        messages = scan.messages;
        skipped = scan.skipped;
        blank = scan.blank;
        words = scan.words;
        this.bytes = bytes;
    }

    /** Reads to EOF and leaves the caller's stream open. No partial model is returned. */
    public static TextTraining read(InputStream input) throws IOException {
        LimitedInput bytes = new LimitedInput(input);
        InputStreamReader reader = new InputStreamReader(bytes, StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT));
        Scan scan = new Scan();
        StringBuilder line = new StringBuilder();
        char[] buffer = new char[READ_BUFFER_CHARS];
        boolean first = true;
        boolean afterCr = false;
        try {
            for (int n; (n = reader.read(buffer)) != -1;) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                for (int i = 0; i < n; i++) {
                    char ch = buffer[i];
                    if (first) {
                        first = false;
                        if (ch == '\ufeff') continue;
                    }
                    if (ch == '\n' && afterCr) {
                        afterCr = false;
                        continue;
                    }
                    afterCr = ch == '\r';
                    if (afterCr || ch == '\n' || ch == '\u0085' || ch == '\u2028' || ch == '\u2029') {
                        scan.line(line);
                        line.setLength(0);
                    } else {
                        if (Character.isISOControl(ch) && ch != '\t') throw new InvalidText();
                        if (line.length() == MAX_LINE_CHARS) throw new LimitExceeded("A line is too long.");
                        line.append(ch);
                    }
                }
            }
        } catch (CharacterCodingException malformed) {
            throw new InvalidText();
        }
        if (line.length() > 0) scan.line(line);
        if (scan.words == 0) throw new NoWords(scan.lines, scan.skipped, scan.blank);
        return new TextTraining(scan, bytes.count);
    }

    LanguageModel model() { return model; }
    public int lineCount() { return lines; }
    public int messageCount() { return messages; }
    public int skippedLineCount() { return skipped; }
    public int blankLineCount() { return blank; }
    public int wordCount() { return words; }
    public int byteCount() { return bytes; }
    public int vocabularyCount() { return model.terms("").size(); }

    public int transitionCount() {
        int count = 0;
        for (Map.Entry<String, Map<String, Integer>> entry : model.entries().entrySet()) {
            if (!entry.getKey().isEmpty()) count += entry.getValue().size();
        }
        return count;
    }

    public static final class InvalidText extends IOException {
        private InvalidText() { super("Choose a valid UTF-8 plain text file."); }
    }

    public static final class LimitExceeded extends IOException {
        private LimitExceeded(String message) { super(message); }
    }

    public static final class NoWords extends IOException {
        private final int lines, skipped, blank;

        private NoWords(int lines, int skipped, int blank) {
            super("No usable words found.");
            this.lines = lines;
            this.skipped = skipped;
            this.blank = blank;
        }

        public int lineCount() { return lines; }
        public int skippedLineCount() { return skipped; }
        public int blankLineCount() { return blank; }
    }

    private static final class Scan {
        final LanguageModel model = new LanguageModel(Predictor.MAX_SHARED_ENTRIES);
        final List<String> context = new ArrayList<>(WordText.CONTEXT_WORDS);
        int lines, messages, skipped, blank, words;

        void line(CharSequence line) throws IOException {
            lines++;
            if (line.length() == 0) {
                blank++;
                context.clear();
                return;
            }
            if (ADDRESS.matcher(line).find() || LONG_NUMBER.matcher(line).find()
                    || CREDENTIAL.matcher(line).find()) {
                // Discard the entire line, including words surrounding a sensitive-looking token.
                skipped++;
                context.clear();
                return;
            }
            int before = words;
            boolean hasText = false;
            for (int start = 0; start < line.length();) {
                if (space(line.charAt(start))) {
                    start++;
                    continue;
                }
                hasText = true;
                int end = start + 1;
                while (end < line.length() && !space(line.charAt(end))) end++;
                String word = word(line, start, end);
                if (word == null) context.clear();
                else observe(word);
                start = end;
            }
            if (words > before) messages++;
            else {
                context.clear();
                if (hasText) skipped++;
                else blank++;
            }
        }

        private void observe(String word) throws LimitExceeded {
            if (words == MAX_WORDS) throw new LimitExceeded("The file has too many usable words.");
            words++;
            model.observe(context, word);
            if (context.size() == WordText.CONTEXT_WORDS) context.remove(0);
            context.add(word);
        }
    }

    private static boolean space(char ch) {
        return Character.isWhitespace(ch) || Character.isSpaceChar(ch);
    }

    private static String word(CharSequence line, int start, int end) {
        while (start < end && LEADING_PUNCTUATION.indexOf(line.charAt(start)) >= 0) start++;
        while (end > start && TRAILING_PUNCTUATION.indexOf(line.charAt(end - 1)) >= 0) end--;
        // Test whole tokens. Pulling runs of letters from identifiers would leak their fragments.
        String token = line.subSequence(start, end).toString();
        if (!WordText.learnable(token) || HEX_IDENTIFIER.matcher(token).matches()) return null;
        boolean lower = false;
        for (int offset = 0; offset < token.length();) {
            int ch = token.codePointAt(offset);
            if (lower && Character.isUpperCase(ch)) return null;
            if (Character.isLowerCase(ch)) lower = true;
            if (ch == '\'' || ch == '’') lower = false;
            offset += Character.charCount(ch);
        }
        String folded = WordText.fold(token);
        return WordText.learnable(folded) ? folded : null;
    }

    private static final class LimitedInput extends FilterInputStream {
        int count;

        LimitedInput(InputStream input) { super(input); }

        @Override public int read() throws IOException {
            int next = in.read();
            if (next >= 0 && ++count > MAX_FILE_BYTES) throw new LimitExceeded("The file is too large.");
            return next;
        }

        @Override public int read(byte[] buffer, int offset, int length) throws IOException {
            if (length == 0) return 0;
            // Read at most one byte beyond the budget so exactly the limit can still reach EOF.
            int read = in.read(buffer, offset, Math.min(length, MAX_FILE_BYTES + 1 - count));
            if (read > 0 && (count += read) > MAX_FILE_BYTES) throw new LimitExceeded("The file is too large.");
            return read;
        }
    }
}
