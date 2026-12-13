package kbd.keys;

import java.util.ArrayList;
import java.util.List;

final class ShiftChord {
    private final List<KeyPress> activeShifts = new ArrayList<>();

    void down(KeyPress press) {
        if (KeyboardLayout.SHIFT.equals(press.code)) {
            activeShifts.add(press);
        } else if (press.code.length() == 1 && Character.isLetter(press.code.charAt(0))) {
            press.earlierShift = lastAvailableShift();
        }
    }

    void end(KeyPress press) {
        activeShifts.remove(press);
    }

    void clear() {
        activeShifts.clear();
    }

    KeyPress takeFor(KeyPress letter) {
        KeyPress shift = letter.earlierShift;
        if (shift == null || !activeShifts.contains(shift) || !available(shift)) return null;
        // An ordinary letter release completes the chord before the Shift pointer lifts.
        shift.used = true;
        return shift;
    }

    private KeyPress lastAvailableShift() {
        for (int index = activeShifts.size() - 1; index >= 0; index--) {
            KeyPress shift = activeShifts.get(index);
            if (available(shift)) return shift;
        }
        return null;
    }

    private static boolean available(KeyPress shift) {
        return !shift.used && !shift.cursor && !shift.movedControl()
            && shift.periodFlick() == null && !shift.periodSideways();
    }
}
