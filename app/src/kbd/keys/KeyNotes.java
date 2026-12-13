package kbd.keys;

/** Equal-tempered MIDI notes assigned to positions on the visible board. */
final class KeyNotes {
    static final int LOWEST = 36;
    static final int HIGHEST = 81;
    static final int NONE = -1;
    private static final int[] ROW_STARTS = {72, 60, 48, LOWEST};
    private static final int SHIFT_ROW = 3;
    private static final int SPACE_NOTE = 43;
    private static final int PERIOD_NOTE = 44;
    private static final int COMMA_NOTE = 45;
    private static final int MODE_NOTE = 46;
    private static final int SHIFT_NOTE = 47;
    private static final int BACKSPACE_NOTE = 57;
    private static final int ENTER_NOTE = 58;

    private KeyNotes() {}

    static int forPosition(String code, int row, int column) {
        switch (code) {
            case KeyboardLayout.SPACE: return SPACE_NOTE;
            case KeyboardLayout.PERIOD: return PERIOD_NOTE;
            case KeyboardLayout.COMMA: return COMMA_NOTE;
            case KeyboardLayout.MODE:
            case KeyboardLayout.SYMBOL_PAGE:
            case KeyboardLayout.SETTINGS: return MODE_NOTE;
            case KeyboardLayout.SHIFT: return SHIFT_NOTE;
            case KeyboardLayout.BACKSPACE: return BACKSPACE_NOTE;
            case KeyboardLayout.ENTER: return ENTER_NOTE;
            default:
                // The fourth row counts the wide Shift position before Z, including on symbols.
                if (row == SHIFT_ROW) return column == 0 ? SHIFT_NOTE : LOWEST + column - 1;
                return row < ROW_STARTS.length ? ROW_STARTS[row] + column : NONE;
        }
    }
}
