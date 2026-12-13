package kbd.ime;

final class BottomClearance {
    private BottomClearance() {}

    static int required(int windowBottom, int inputBottom, int navigationInset) {
        int navigationTop = windowBottom - navigationInset;
        // The input edge includes the manual gap and this view's padding. A bottom-aligned
        // IME grows upwards, so reserving padding leaves that edge at the same boundary.
        return Math.max(0, Math.min(navigationInset, inputBottom - navigationTop));
    }
}
