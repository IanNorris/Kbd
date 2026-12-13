package kbd.diagnostics;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

/** An in-memory timeline with a bounded, portable text export. */
public final class DiagnosticTrace {
    public static final int MAX_ENCODED_BYTES = 1_800 * 1024;
    public static final int MAX_EVENTS = 12_000;

    private static final String COMPLETE = "kbd-diagnostic-1\tcomplete\n";
    private static final String TRUNCATED = "kbd-diagnostic-1\ttruncated\n";
    private static final int MAX_FIELDS = 12;
    private static final int MAX_PREVIEW = 160;
    private static final Pattern KIND = Pattern.compile("[A-Za-z][A-Za-z0-9]{0,31}");

    private final long startUptimeMillis;
    private final List<Event> events = new ArrayList<>();
    private final StringBuilder rows = new StringBuilder();
    private boolean full;

    public DiagnosticTrace(long startUptimeMillis) {
        this.startUptimeMillis = startUptimeMillis;
    }

    public boolean add(long uptimeMillis, String kind, String... fields) {
        if (full) return false;
        if (kind == null || !KIND.matcher(kind).matches() || fields == null || fields.length > MAX_FIELDS) {
            throw new IllegalArgumentException("Invalid diagnostic event");
        }
        long elapsed = 0;
        if (uptimeMillis > startUptimeMillis) {
            elapsed = uptimeMillis - startUptimeMillis;
            if (elapsed < 0) elapsed = Long.MAX_VALUE;
        }
        if (!events.isEmpty()) elapsed = Math.max(elapsed, elapsed(events.size() - 1));
        StringBuilder row = new StringBuilder().append(elapsed).append('\t').append(kind);
        int remaining = MAX_ENCODED_BYTES - TRUNCATED.length() - rows.length() - 1;
        String[] values = new String[fields.length];
        for (int i = 0; i < fields.length; i++) {
            String value = fields[i] == null ? "" : fields[i];
            // Each UTF-16 code unit needs at least one byte. Check before allocating the UTF-8 copy.
            if (1 + encodedLength(value.length()) > remaining - row.length()) return limitReached();
            byte[] utf8 = value.getBytes(StandardCharsets.UTF_8);
            if (1 + encodedLength(utf8.length) > remaining - row.length()) return limitReached();
            row.append('\t').append(Base64.getEncoder().encodeToString(utf8));
            values[i] = new String(utf8, StandardCharsets.UTF_8);
        }
        if (row.length() > remaining) return limitReached();
        append(new Event(elapsed, kind, values), row);
        full = events.size() == MAX_EVENTS || rows.length() == MAX_ENCODED_BYTES - TRUNCATED.length();
        return true;
    }

    public boolean full() {
        return full;
    }

    public int size() {
        return events.size();
    }

    public long elapsed(int index) {
        return events.get(index).elapsed;
    }

    public String kind(int index) {
        return events.get(index).kind;
    }

    public String field(int index, int position) {
        String[] fields = events.get(index).fields;
        return position >= 0 && position < fields.length ? fields[position] : "";
    }

    public String export() {
        return (full ? TRUNCATED : COMPLETE) + rows;
    }

    public static DiagnosticTrace decode(String text) {
        if (text == null || text.length() > MAX_ENCODED_BYTES) throw invalid();
        DiagnosticTrace trace = new DiagnosticTrace(0);
        int headerEnd = text.indexOf('\n');
        if (headerEnd < 0) throw invalid();
        String header = line(text, 0, headerEnd);
        if (!header.equals(COMPLETE.trim()) && !header.equals(TRUNCATED.trim())) throw invalid();
        trace.full = header.equals(TRUNCATED.trim());
        long previous = 0;
        int start = headerEnd + 1;
        while (start < text.length()) {
            if (trace.size() == MAX_EVENTS) throw invalid();
            int end = text.indexOf('\n', start);
            if (end < 0) throw invalid();
            String row = line(text, start, end);
            String[] columns = row.split("\t", MAX_FIELDS + 3);
            if (columns.length < 2 || columns.length > MAX_FIELDS + 2
                    || !KIND.matcher(columns[1]).matches()) throw invalid();
            long elapsed = parseElapsed(columns[0]);
            if (elapsed < previous) throw invalid();
            String[] fields = new String[columns.length - 2];
            for (int i = 0; i < fields.length; i++) fields[i] = decodeField(columns[i + 2]);
            trace.append(new Event(elapsed, columns[1], fields), row);
            previous = elapsed;
            start = end + 1;
        }
        if (!trace.full && (trace.size() == MAX_EVENTS
                || trace.rows.length() >= MAX_ENCODED_BYTES - TRUNCATED.length())) throw invalid();
        return trace;
    }

    public String describe(int index) {
        Event event = events.get(index);
        long previous = index == 0 ? 0 : elapsed(index - 1);
        StringBuilder description = new StringBuilder().append(event.elapsed)
                .append(" ms (+").append(event.elapsed - previous).append(" ms) ");
        switch (event.kind) {
            case "map":
                return description.append("Spatial map captured").toString();
            case "settings":
                return describeEvent(description, event, "Settings",
                        "version", "layout", "row dp", "gap dp", "autocorrect", "incognito", "adapt to typing speed");
            case "down":
                return describePointer(description, event, "Touch down");
            case "up":
                return describePointer(description, event, "Touch up");
            case "cancelAll":
                return description.append("All touches cancelled").toString();
            case "cancel":
                return describePointer(description, event, "Touch cancelled");
            case "idleMs":
                return describeEvent(description, event, "Idle since touch release", "duration ms");
            case "slotDown":
                return describeEvent(description, event, "Suggestion touch down", "index", "label");
            case "slotUp":
                return describeEvent(description, event, "Suggestion touch up", "index", "label");
            case "slotCancel":
                return describeEvent(description, event, "Suggestion touch cancelled", "index", "label");
            case "flick":
                return describeEvent(description, event, "Flick", "symbol", "x", "y");
            case "key":
                return describeEvent(description, event, "Key", "code", "x", "y", "shift");
            case "slots":
                return describeEvent(description, event, "Suggestions", "left", "center", "right");
            case "choose":
                return describeEvent(description, event, "Suggestion chosen", "index");
            case "literal":
                return describeEvent(description, event, "Literal word", "enabled");
            case "move":
                return describeEvent(description, event, "Cursor move", "steps");
            case "deleteWord":
                return describeEvent(description, event, "Delete word");
            case "finishDelete":
                return describeEvent(description, event, "Finish deleting");
            case "redo":
                return describeEvent(description, event, "Redo");
            case "edit":
                return describeEvent(description, event, "Edit", "action", "remove", "insert");
            case "replaceSelection":
                return describeEvent(description, event, "Replace selection", "text");
            case "selection":
                return describeEvent(description, event, "Selection", "start", "end");
            case "pause":
                return describeEvent(description, event, "Paused");
            case "resume":
                return describeEvent(description, event, "Resumed");
            case "finish":
                return describeEvent(description, event, "Finished");
            default:
                return describeEvent(description, event, event.kind);
        }
    }

    private static String describePointer(StringBuilder description, Event event, String label) {
        return describeEvent(description, event, label, "pointer", "x", "y", "printed", "resolved", "layout");
    }

    private static String describeEvent(StringBuilder description, Event event, String label, String... labels) {
        description.append(label);
        for (int i = 0; i < event.fields.length; i++) {
            description.append(i == 0 ? "  " : ", ");
            if (i < labels.length) description.append(labels[i]).append('=');
            description.append('"');
            appendPreview(description, event.fields[i]);
            description.append('"');
        }
        return description.toString();
    }

    private static void appendPreview(StringBuilder description, String value) {
        int offset = 0;
        for (int count = 0; offset < value.length() && count < MAX_PREVIEW; count++) {
            int cp = value.codePointAt(offset);
            offset += Character.charCount(cp);
            int type = Character.getType(cp);
            if (cp == '\\' || cp == '"') {
                description.append('\\').appendCodePoint(cp);
            } else if (Character.isISOControl(cp) || type == Character.FORMAT
                    || type == Character.LINE_SEPARATOR || type == Character.PARAGRAPH_SEPARATOR) {
                description.append("\\u{").append(Integer.toHexString(cp)).append('}');
            } else {
                description.appendCodePoint(cp);
            }
        }
        if (offset < value.length()) description.append('…');
    }

    private static String line(String text, int start, int end) {
        if (end > start && text.charAt(end - 1) == '\r') end--;
        return text.substring(start, end);
    }

    private static long parseElapsed(String encoded) {
        try {
            long elapsed = Long.parseLong(encoded);
            if (elapsed < 0 || !Long.toString(elapsed).equals(encoded)) throw invalid();
            return elapsed;
        } catch (NumberFormatException failure) {
            throw invalid();
        }
    }

    private static String decodeField(String encoded) {
        try {
            byte[] bytes = Base64.getDecoder().decode(encoded);
            if (!Base64.getEncoder().encodeToString(bytes).equals(encoded)) throw invalid();
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (IllegalArgumentException | CharacterCodingException failure) {
            throw invalid();
        }
    }

    private static long encodedLength(int length) {
        return (length + 2L) / 3 * 4;
    }

    private boolean limitReached() {
        full = true;
        return false;
    }

    private void append(Event event, CharSequence row) {
        events.add(event);
        rows.append(row).append('\n');
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Invalid diagnostic trace");
    }

    private static final class Event {
        final long elapsed;
        final String kind;
        final String[] fields;

        Event(long elapsed, String kind, String[] fields) {
            this.elapsed = elapsed;
            this.kind = kind;
            this.fields = fields;
        }
    }
}
