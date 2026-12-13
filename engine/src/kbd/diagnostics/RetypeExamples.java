package kbd.diagnostics;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import kbd.words.Edit;

/** Finds word-only examples for review in an opted-in typing test. */
public final class RetypeExamples {
    public static final int MAX_EXAMPLES = 8;
    private static final int MIN_WORD_LENGTH = 2;
    private static final int MAX_WORD_LENGTH = 24;
    private static final int MAX_LABEL_CONTEXT = 64;
    private static final int OFFER_COUNT = 3;
    private static final int LONG_WORD_LENGTH = 10;
    private static final double LONG_WORD_ERROR_FRACTION = 0.4;
    private static final String OPENING = "(\"“";
    private static final String PUNCTUATION = ".,!?;:)\"”–—…";
    private static final String WORD_CHARS = "[A-Za-z][a-z]*(?:['’][a-z]+)*";
    private static final Pattern WORD = Pattern.compile(WORD_CHARS);
    private static final Pattern FRAGMENT = Pattern.compile(WORD_CHARS + "['’]?");
    private static final Pattern CREDENTIAL_LABEL = Pattern.compile(
            "(?i)\\b(?:password|passphrase|passcode|pin|(?:auth[ _-]|access[ _-]|refresh[ _-])?token"
            + "|(?:client[ _-])?secret|credentials?|username|login"
            + "|api[ _-]?key|access[ _-]?key|bearer)(?:\\s+is)?\\s*[:=]?\\s*[\"“(]*$");
    private final List<String> collected = new ArrayList<>(MAX_EXAMPLES);
    private Attempt attempt;
    private boolean deleting;
    private String provisional;
    private boolean provisionalHasSpace;

    public void observe(String before, Edit edit, String[] lastOffers) {
        if (edit.remove == 0 && edit.insert.isEmpty()) return;
        confirmProvisional(before, edit);
        String event = edit.eventName();
        if ("BACKSPACE".equals(event) || "DELETE_WORD".equals(event)) {
            delete(before, edit, lastOffers, "DELETE_WORD".equals(event));
            return;
        }
        deleting = false;
        switch (event) {
            case "AUTO_OVERRIDE":
            case "SUGGESTION_UNDO":
                undo(before, edit);
                break;
            case "AUTO_CORRECTION":
            case "SUGGESTION":
            case "TAPPED_REPAIR":
                String accepted = edit.insert.trim();
                if (matches(before) && edit.remove == attempt.current.length()) {
                    boolean acceptedAfterDelete = attempt.deletedWholeWord && attempt.current.isEmpty();
                    // The editor can still undo this acceptance on the next Backspace.
                    provisional = example(accepted, acceptedAfterDelete);
                    provisionalHasSpace = withoutTrailingSpace(edit.insert) < edit.insert.length();
                }
                attempt = null;
                break;
            case "REDO":
                attempt = null;
                break;
            default:
                type(before, edit);
                break;
        }
    }

    public void resetContext() {
        attempt = null;
        deleting = false;
        provisional = null;
        provisionalHasSpace = false;
    }

    public void finish() {
        remember(provisional);
        if (attempt != null) remember(example(attempt.current, false));
        resetContext();
    }

    public List<String> words() {
        List<String> result = new ArrayList<>(collected);
        addNewest(result, provisional);
        return result;
    }

    public static boolean valid(String word) {
        return word != null && word.length() >= MIN_WORD_LENGTH && word.length() <= MAX_WORD_LENGTH
                && WORD.matcher(word).matches() && !CREDENTIAL_LABEL.matcher(word).matches();
    }

    private void undo(String before, Edit edit) {
        attempt = null;
        int end = withoutTrailingSpace(before);
        int start = tokenStart(before, end);
        String rejected = before.substring(start, end);
        int anchor = before.length() - edit.remove;
        if (anchor > start || !before.substring(anchor, start).trim().isEmpty() || !valid(rejected)
                || afterCredentialLabel(before, start) || !fragment(edit.insert)
                || fold(rejected).equals(fold(edit.insert))) return;
        attempt = new Attempt(rejected, edit.insert, null, true);
    }

    private void delete(String before, Edit edit, String[] lastOffers, boolean held) {
        if (!edit.insert.isEmpty()) {
            resetContext();
            return;
        }
        if (attempt != null) {
            if (!matches(before) || edit.remove > attempt.current.length()) {
                attempt = null;
            } else {
                attempt.truncate(attempt.current.length() - edit.remove);
                attempt.deletedWholeWord = held && attempt.current.isEmpty();
            }
        } else if (!deleting) {
            int end = withoutTrailingSpace(before);
            while (end > 0 && PUNCTUATION.indexOf(before.charAt(end - 1)) >= 0) end--;
            int cut = before.length() - edit.remove;
            // Removing only the separator is ordinary Backspace. Watch for a later letter deletion.
            if (cut >= end) return;
            int start = tokenStart(before, end);
            String original = before.substring(start, end);
            if (cut >= start && valid(original) && !afterCredentialLabel(before, start)) {
                attempt = new Attempt(original, before.substring(start, cut), lastOffers, false);
                attempt.deletedWholeWord = held && cut == start;
            }
        }
        // Several held deletes can reach earlier words. Keep the first changed word as the only target.
        deleting = true;
    }

    private void type(String before, Edit edit) {
        if (edit.remove != 0 || !matches(before)) {
            attempt = null;
        } else if (whitespace(edit.insert.charAt(0))) {
            remember(example(attempt.current, false));
            attempt = null;
        } else if (punctuation(edit.insert)) {
            // A period or colon could still belong to a domain or address. Wait for a boundary.
            provisional = example(attempt.current, false);
            provisionalHasSpace = confirmedBoundary(edit.insert);
            attempt = null;
        } else {
            String typed = attempt.current + edit.insert;
            attempt.current = typed;
            if (!fragment(typed)) attempt = null;
        }
    }

    private void confirmProvisional(String before, Edit edit) {
        if (provisional == null) return;
        // Further punctuation and Enter can replace the keyboard's own separator.
        if (edit.remove == 1 && before.endsWith(" ")) {
            if (punctuation(edit.insert)) {
                provisionalHasSpace = confirmedBoundary(edit.insert);
                return;
            }
            if ("\n".equals(edit.insert)) remember(provisional);
        }
        if (edit.remove == 0) {
            if (provisionalHasSpace || whitespace(edit.insert.charAt(0))) {
                remember(provisional);
            } else if (punctuation(edit.insert)) {
                provisionalHasSpace = confirmedBoundary(edit.insert);
                return;
            }
        }
        provisional = null;
    }

    private boolean matches(String before) {
        if (attempt == null) return false;
        int start = tokenStart(before, before.length());
        return before.substring(start).equals(attempt.current) && !afterCredentialLabel(before, start);
    }

    private String example(String word, boolean acceptedAfterDelete) {
        if (!valid(word) || !(attempt.retyped() || acceptedAfterDelete)) return null;
        String finalWord = fold(word);
        if (finalWord.equals(attempt.original) || attempt.offers.contains(finalWord)) return null;
        // A rejected language edit is already evidence. Manual changes need a similar replacement.
        if (!attempt.undo && (finalWord.startsWith(attempt.original)
                || !similar(attempt.original, finalWord))) return null;
        return word;
    }

    private static boolean similar(String oldWord, String newWord) {
        int length = Math.max(oldWord.length(), newWord.length());
        int threshold = length >= LONG_WORD_LENGTH ? (int) (length * LONG_WORD_ERROR_FRACTION)
                : length <= 4 ? 1 : length <= 8 ? 2 : 3;
        if (Math.abs(oldWord.length() - newWord.length()) > threshold) return false;
        // Count an adjacent transposition as a single repair, like a mistyped pair of letters.
        int[][] distance = new int[oldWord.length() + 1][newWord.length() + 1];
        for (int old = 0; old <= oldWord.length(); old++) distance[old][0] = old;
        for (int next = 0; next <= newWord.length(); next++) distance[0][next] = next;
        for (int old = 1; old <= oldWord.length(); old++) {
            for (int next = 1; next <= newWord.length(); next++) {
                int cost = oldWord.charAt(old - 1) == newWord.charAt(next - 1) ? 0 : 1;
                int best = Math.min(distance[old - 1][next], distance[old][next - 1]) + 1;
                best = Math.min(best, distance[old - 1][next - 1] + cost);
                if (old > 1 && next > 1 && oldWord.charAt(old - 1) == newWord.charAt(next - 2)
                        && oldWord.charAt(old - 2) == newWord.charAt(next - 1)) {
                    best = Math.min(best, distance[old - 2][next - 2] + 1);
                }
                distance[old][next] = best;
            }
        }
        return distance[oldWord.length()][newWord.length()] <= threshold;
    }

    private void remember(String word) {
        addNewest(collected, word);
    }

    private static void addNewest(List<String> words, String word) {
        if (word == null) return;
        String folded = fold(word);
        words.removeIf(saved -> fold(saved).equals(folded));
        words.add(0, word);
        if (words.size() > MAX_EXAMPLES) words.remove(MAX_EXAMPLES);
    }

    private static String fold(String word) {
        return word.toLowerCase(Locale.ROOT).replace('’', '\'');
    }

    private static boolean whitespace(char letter) {
        return Character.isWhitespace(letter) || Character.isSpaceChar(letter);
    }

    private static int withoutTrailingSpace(String text) {
        int end = text.length();
        while (end > 0 && whitespace(text.charAt(end - 1))) end--;
        return end;
    }

    private static int tokenStart(String text, int end) {
        int start = end;
        while (start > 0 && !whitespace(text.charAt(start - 1))) start--;
        while (start < end && OPENING.indexOf(text.charAt(start)) >= 0) start++;
        return start;
    }

    private static boolean afterCredentialLabel(String before, int start) {
        return CREDENTIAL_LABEL.matcher(before.substring(Math.max(0, start - MAX_LABEL_CONTEXT), start)).find();
    }

    private static boolean fragment(String word) {
        return word.isEmpty() || word.length() <= MAX_WORD_LENGTH && FRAGMENT.matcher(word).matches();
    }

    private static boolean punctuation(String text) {
        int end = withoutTrailingSpace(text);
        if (end == 0) return false;
        for (int index = 0; index < end; index++) {
            if (PUNCTUATION.indexOf(text.charAt(index)) < 0) return false;
        }
        return true;
    }

    private static boolean confirmedBoundary(String punctuation) {
        // A generated separator alone is weak evidence when the user might be entering a URL.
        return punctuation.endsWith(" ") && !punctuation.startsWith(".") && !punctuation.startsWith(":");
    }

    private static final class Attempt {
        final String original;
        final boolean undo;
        final List<String> offers = new ArrayList<>(OFFER_COUNT);
        String current;
        int retained;
        boolean deletedWholeWord;

        Attempt(String original, String current, String[] lastOffers, boolean undo) {
            this.original = fold(original);
            this.current = current;
            this.undo = undo;
            retained = current.length();
            if (lastOffers == null) return;
            for (int slot = 0; slot < Math.min(lastOffers.length, OFFER_COUNT); slot++) {
                if (valid(lastOffers[slot])) offers.add(fold(lastOffers[slot]));
            }
        }

        void truncate(int length) {
            current = current.substring(0, length);
            retained = Math.min(retained, length);
        }

        boolean retyped() {
            for (int index = retained; index < current.length(); index++) {
                if (Character.isLetter(current.charAt(index))) return true;
            }
            return false;
        }
    }
}
