package kbd.ime;

public final class BottomClearanceTest {
    private static final int WINDOW_BOTTOM = 2400;
    private static final int NAVIGATION_INSET = 96;
    private static final int NAVIGATION_TOP = WINDOW_BOTTOM - NAVIGATION_INSET;
    private static final int PARTIAL_INSET = 40;

    public static void main(String[] args) {
        expect(NAVIGATION_INSET, WINDOW_BOTTOM, NAVIGATION_INSET);
        expect(0, NAVIGATION_TOP, NAVIGATION_INSET);
        expect(0, NAVIGATION_TOP - PARTIAL_INSET, NAVIGATION_INSET);
        expect(PARTIAL_INSET, NAVIGATION_TOP + PARTIAL_INSET, NAVIGATION_INSET);
        expect(NAVIGATION_INSET, WINDOW_BOTTOM + PARTIAL_INSET, NAVIGATION_INSET);
        expect(0, WINDOW_BOTTOM, 0);
    }

    private static void expect(int expected, int inputBottom, int inset) {
        int actual = BottomClearance.required(WINDOW_BOTTOM, inputBottom, inset);
        if (actual != expected) throw new AssertionError("Expected " + expected + " px, got " + actual + " px");
    }
}
