package kbd.words;

/** A replacement ending at the current cursor. */
public final class Edit {
    static final Edit NONE = new Edit(0, "");

    public final int remove;
    public final String insert;

    Edit(int remove, String insert) {
        this.remove = remove;
        this.insert = insert;
    }
}
