package kbd.keys;

import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class EmojiSession {
    private enum Mode { CLOSED, BROWSE, SEARCH }

    private static final int MAX_QUERY_LENGTH = 64;
    private final Consumer<String> emit;
    private final Supplier<String> load;
    private final Consumer<String> save;
    private Mode mode = Mode.CLOSED;
    private boolean learn;
    private String query = "";
    private EmojiUsage usage;

    EmojiSession(Consumer<String> emit, Supplier<String> load, Consumer<String> save) {
        this.emit = emit;
        this.load = load;
        this.save = save;
    }

    void open(boolean learn) {
        close();
        mode = Mode.BROWSE;
        setLearning(learn);
    }

    void close() {
        mode = Mode.CLOSED;
        setLearning(false);
        query = "";
    }

    void setLearning(boolean enabled) {
        learn = opened() && enabled;
        if (!learn) usage = null;
    }

    boolean opened() {
        return mode != Mode.CLOSED;
    }

    boolean searching() {
        return mode == Mode.SEARCH;
    }

    void setSearching(boolean search) {
        if (!opened()) return;
        mode = search ? Mode.SEARCH : Mode.BROWSE;
        query = "";
    }

    String query() {
        return query;
    }

    boolean type(char character) {
        if (!searching() || query.length() >= MAX_QUERY_LENGTH) return false;
        if (character == ' ' && (query.isEmpty() || query.endsWith(" "))) return false;
        query += character;
        return true;
    }

    boolean clearQuery() {
        if (!searching() || query.isEmpty()) return false;
        query = "";
        return true;
    }

    boolean delete() {
        if (mode == Mode.BROWSE) {
            emit.accept(KeyboardLayout.BACKSPACE);
            return false;
        }
        if (!searching() || query.isEmpty()) return false;
        query = query.substring(0, query.length() - 1);
        return true;
    }

    void select(String glyph) {
        if (!opened()) return;
        if (learn) {
            usage().record(glyph);
            save.accept(usage.encode());
        }
        emit.accept(glyph);
    }

    List<String> favourites() {
        return learn ? usage().ranked() : Collections.emptyList();
    }

    private EmojiUsage usage() {
        if (usage == null) usage = EmojiUsage.decode(load.get());
        return usage;
    }
}
