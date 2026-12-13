package kbd.words;

/** A replacement ending at the current cursor. */
public final class Edit {
    static final Edit NONE = new Edit(0, "");

    enum Event {
        NONE, WORD_COMMIT, PACE_PROTECTED, AUTO_CORRECTION, AUTO_OVERRIDE, SUGGESTION,
        TAPPED_REPAIR, SUGGESTION_UNDO, BACKSPACE, DELETE_WORD, REDO
    }

    public final int remove;
    public final String insert;
    final Event event;
    final boolean keptSpelling;
    final boolean centreTap;

    public String eventName() { return event.name(); }

    /** Count only new characters, including separators. An exact choice still takes one tap. */
    public int completionSteps(String before) {
        if (event != Event.SUGGESTION && event != Event.TAPPED_REPAIR) return 0;
        int replaced = before.codePointCount(before.length() - remove, before.length());
        return Math.max(1, insert.codePointCount(0, insert.length()) - replaced);
    }

    Edit(int remove, String insert) {
        this(remove, insert, Event.NONE);
    }

    Edit(int remove, String insert, Event event) {
        this(remove, insert, event, false, false);
    }

    Edit(int remove, String insert, Event event, boolean keptSpelling, boolean centreTap) {
        this.remove = remove;
        this.insert = insert;
        this.event = event;
        this.keptSpelling = keptSpelling;
        this.centreTap = centreTap;
    }
}
