package kbd.words;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Bounded, local history separate from the prose language model. */
public final class AddressBook {
    private static final int CAPACITY = 192;
    private static final int MAX_COUNT = 10_000;
    private static final int MAX_HOST = 253;
    private static final int MAX_MAILBOX = 64;
    private static final int MAX_ADDRESS = 254;
    private static final int MIN_OBSERVATIONS = 2;
    private static final int SLOTS = 3;
    private static final String FORMAT = "kbd-addresses-1\n";
    private static final int MAX_ENCODED = 64 * 1024;
    private static final String[] SCHEMES = {"https://", "http://", "ftp://"};
    private static final String MAILTO = "mailto:";
    private static final String WWW = "www.";
    private static final String HOST_END = "/?#";
    private static final Pattern LABEL = Pattern.compile("[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?");
    private static final Pattern TLD = Pattern.compile("[a-zA-Z]{2,63}|xn--[a-zA-Z0-9-]{1,59}");
    private static final Pattern MAILBOX = Pattern.compile("[a-zA-Z0-9_+%-]+(?:[.][a-zA-Z0-9_+%-]+)*");
    private final Map<String, Integer> counts = new LinkedHashMap<>();
    private boolean offerMailboxes = true;

    /** URL and prose fields need host suffixes but should not list private mailbox names. */
    public void setOfferMailboxes(boolean enabled) { offerMailboxes = enabled; }

    public void remember(String token) {
        String address = canonical(token);
        if (address.isEmpty()) return;
        Integer previous = counts.remove(address);
        counts.put(address, previous == null ? 1 : Math.min(MAX_COUNT, previous + 1));
        if (counts.size() > CAPACITY) counts.remove(counts.keySet().iterator().next());
    }

    private static String canonical(String token) {
        String scheme = scheme(token);
        String address = token.substring(scheme.length());
        boolean web = !scheme.isEmpty() && !MAILTO.equals(scheme);
        int end = address.length();
        for (int i = 0; i < address.length(); i++) {
            if (HOST_END.indexOf(address.charAt(i)) >= 0) {
                end = i;
                break;
            }
        }
        address = address.substring(0, end);
        int at = address.indexOf('@');
        if (at >= 0) {
            if (web || end != token.length() - scheme.length() || address.length() > MAX_ADDRESS
                    || at > MAX_MAILBOX || !MAILBOX.matcher(address.substring(0, at)).matches()) return "";
        } else if (MAILTO.equals(scheme)) {
            return "";
        }
        String host = address.substring(at + 1).toLowerCase(Locale.ROOT);
        if (at < 0 && host.startsWith(WWW)) host = host.substring(WWW.length());
        if (host.isEmpty() || host.length() > MAX_HOST) return "";
        String[] labels = host.split("[.]", -1);
        if (labels.length == 1 && at < 0) return "";
        for (String label : labels) if (!LABEL.matcher(label).matches()) return "";
        if (!TLD.matcher(labels[labels.length - 1]).matches()) return "";
        return address.substring(0, at + 1) + host;
    }

    private static String scheme(String token) {
        String folded = token.toLowerCase(Locale.ROOT);
        for (String scheme : SCHEMES) if (folded.startsWith(scheme)) return scheme;
        return folded.startsWith(MAILTO) ? MAILTO : "";
    }

    String[] matches(String token) {
        String scheme = scheme(token);
        String query = token.substring(scheme.length());
        boolean www = query.regionMatches(true, 0, WWW, 0, WWW.length());
        int at = query.indexOf('@');
        Map<String, Integer> scores = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            String saved = entry.getKey();
            int split = saved.indexOf('@');
            String host = saved.substring(split + 1);
            if (at >= 0) {
                // A different mailbox must never be substituted for the one already typed.
                if (split < 0) continue;
                add(scores, query, query.substring(0, at + 1) + host, entry.getValue());
            } else {
                if (split >= 0 && !www && ((offerMailboxes && scheme.isEmpty()) || MAILTO.equals(scheme))) {
                    add(scores, query, saved, entry.getValue());
                }
                if (!MAILTO.equals(scheme) && host.indexOf('.') > 0) {
                    add(scores, query, (www ? WWW : "") + host, entry.getValue());
                }
            }
        }
        List<String> matches = new ArrayList<>(scores.keySet());
        matches.removeIf(match -> scores.get(match) < MIN_OBSERVATIONS);
        matches.sort((a, b) -> Integer.compare(scores.get(b), scores.get(a)));
        String[] result = new String[Math.min(SLOTS, matches.size())];
        for (int i = 0; i < result.length; i++) {
            result[i] = token + matches.get(i).substring(query.length());
        }
        return result;
    }

    private static void add(Map<String, Integer> scores, String query, String match, int count) {
        if (match.regionMatches(true, 0, query, 0, query.length())) scores.merge(match, count, Integer::sum);
    }

    public String encode() {
        StringBuilder output = new StringBuilder(FORMAT);
        counts.forEach((address, count) -> output.append(count).append('\t').append(address).append('\n'));
        return output.toString();
    }

    public static AddressBook decode(String text) {
        AddressBook book = new AddressBook();
        if (text == null || text.length() > MAX_ENCODED || !text.startsWith(FORMAT)) return book;
        for (String row : text.substring(FORMAT.length()).split("\n")) {
            int tab = row.indexOf('\t');
            if (tab < 1 || book.counts.size() >= CAPACITY) continue;
            String address = row.substring(tab + 1);
            if (address.isEmpty() || !address.equals(canonical(address))) continue;
            try {
                int count = Integer.parseInt(row.substring(0, tab));
                if (count > 0 && count <= MAX_COUNT) book.counts.put(address, count);
            } catch (NumberFormatException ignored) {
                // A single damaged record need not discard the user's other entries.
            }
        }
        return book;
    }
}
