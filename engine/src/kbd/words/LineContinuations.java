package kbd.words;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Per-app evidence for short, repeated pairs of lines. */
final class LineContinuations {
    static final String RECORD = "!line";
    private static final int MAX_RECENT_PROMPTS = 16;
    private static final int MAX_REPEATED_PROMPTS = 48;
    private static final int MAX_ALTERNATIVES = 4;
    private static final int MAX_LINE_LENGTH = 48;
    private static final int MAX_WORDS = 4;
    private static final int MIN_REPEATS = 3;
    private static final int MIN_PERCENT = 90;
    private static final String LETTERS = "(?:\\p{L}\\p{M}*)+";
    private static final String WORD = LETTERS + "(?:['’-]" + LETTERS + ")*";
    private static final Pattern LINE = Pattern.compile(
            WORD + "(?: " + WORD + "){0," + (MAX_WORDS - 1) + "}[,.;:!?]?");
    // Unpadded URL-safe Base64 for a 32-byte digest, including the restricted last character.
    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9_-]{42}[AEIMQUYcgkosw048]");
    private static final Pattern WORD_SEPARATORS = Pattern.compile("[ ,.;:!?-]+");
    private static final Base64.Encoder KEY_ENCODING = Base64.getUrlEncoder().withoutPadding();

    // Separate new prompts from repeated ones so unrelated one-offs cannot evict established pairs.
    private final Map<String, Evidence> recent = new LinkedHashMap<>();
    private final Map<String, Evidence> repeated = new LinkedHashMap<>();
    private final MessageDigest digest = sha256();

    static boolean eligible(String trimmedLine) {
        return trimmedLine != null && trimmedLine.length() <= MAX_LINE_LENGTH && LINE.matcher(trimmedLine).matches();
    }

    boolean observe(String appId, String prompt, String followingLine) {
        if (prompt == null || followingLine == null) return false;
        String source = prompt.trim();
        String following = followingLine.trim();
        if (!eligible(source) || !eligible(following)) return false;
        String key = key(appId, source);
        Evidence evidence = evidence(key);
        if (evidence == null) evidence = new Evidence(0);
        if (evidence.total == Integer.MAX_VALUE) return false;
        evidence.observe(following);
        remember(key, evidence);
        return true;
    }

    String offer(String appId, String prompt) {
        if (repeated.isEmpty() || prompt == null) return "";
        String source = prompt.trim();
        if (!eligible(source)) return "";
        Evidence evidence = repeated.get(key(appId, source));
        return evidence == null ? "" : evidence.offer();
    }

    void restore(String key, String following, int count, int total) {
        if (!KEY.matcher(key).matches() || !eligible(following) || count < 1 || total < count) return;
        Evidence evidence = evidence(key);
        if (evidence == null) evidence = new Evidence(total);
        if (evidence.total != total || !evidence.restore(following, count)) return;
        remember(key, evidence);
    }

    void forEach(Encoder encoder) {
        repeated.forEach((key, evidence) -> evidence.encode(key, encoder));
        recent.forEach((key, evidence) -> evidence.encode(key, encoder));
    }

    boolean forget(String folded) {
        // Drop the prompt's evidence together so other variants cannot become more likely when forgetting a word.
        boolean changed = recent.values().removeIf(evidence -> evidence.contains(folded));
        changed |= repeated.values().removeIf(evidence -> evidence.contains(folded));
        return changed;
    }

    void clear() {
        repeated.clear();
        recent.clear();
    }

    private Evidence evidence(String key) {
        Evidence known = repeated.get(key);
        return known == null ? recent.get(key) : known;
    }

    private void remember(String key, Evidence evidence) {
        recent.remove(key);
        repeated.remove(key);
        boolean established = evidence.strongest() >= MIN_REPEATS;
        Map<String, Evidence> prompts = established ? repeated : recent;
        int limit = established ? MAX_REPEATED_PROMPTS : MAX_RECENT_PROMPTS;
        prompts.put(key, evidence);
        if (prompts.size() > limit) prompts.remove(prompts.keySet().iterator().next());
    }

    private String key(String appId, String prompt) {
        // A prompt cannot contain the separator, so the last separator identifies where the prompt starts.
        digest.update(appId.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
        return KEY_ENCODING.encodeToString(digest.digest(prompt.getBytes(StandardCharsets.UTF_8)));
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    interface Encoder {
        void write(String key, String following, int count, int total);
    }

    private static final class Evidence {
        private final Map<String, Integer> counts = new LinkedHashMap<>();
        private int total;

        Evidence(int total) {
            this.total = total;
        }

        void observe(String following) {
            total++;
            Integer count = counts.remove(following);
            if (count == null && counts.size() == MAX_ALTERNATIVES) {
                String weakest = null;
                int fewest = Integer.MAX_VALUE;
                for (Map.Entry<String, Integer> entry : counts.entrySet()) {
                    if (entry.getValue() < fewest) {
                        weakest = entry.getKey();
                        fewest = entry.getValue();
                    }
                }
                // Dropping a spelling saves space. Its observations still count against confidence.
                counts.remove(weakest);
            }
            counts.put(following, count == null ? 1 : count + 1);
        }

        boolean restore(String following, int count) {
            if (counts.size() == MAX_ALTERNATIVES || counts.containsKey(following)) return false;
            int remaining = total;
            for (int known : counts.values()) remaining -= known;
            if (count > remaining) return false;
            counts.put(following, count);
            return true;
        }

        int strongest() {
            int best = 0;
            for (int count : counts.values()) best = Math.max(best, count);
            return best;
        }

        String offer() {
            for (Map.Entry<String, Integer> entry : counts.entrySet()) {
                int count = entry.getValue();
                if (count >= MIN_REPEATS && 100L * count >= (long) MIN_PERCENT * total) return entry.getKey();
            }
            return "";
        }

        boolean contains(String folded) {
            for (String line : counts.keySet()) {
                for (String word : WORD_SEPARATORS.split(line)) {
                    if (WordText.fold(word).equals(folded)) return true;
                }
            }
            return false;
        }

        void encode(String key, Encoder encoder) {
            counts.forEach((line, count) -> encoder.write(key, line, count, total));
        }
    }
}
