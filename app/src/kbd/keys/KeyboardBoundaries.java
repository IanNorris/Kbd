package kbd.keys;

import android.graphics.Path;
import java.util.Objects;

final class KeyboardBoundaries {
    private static final int SAMPLES_PER_KEY = 8;
    private static final int COLUMNS = KeyboardLayout.WIDTH * SAMPLES_PER_KEY;
    private static final int ROWS = KeyboardLayout.HEIGHT * SAMPLES_PER_KEY;

    static Path sample(KeyboardView view) {
        Path path = new Path();
        String[] previousRow = new String[COLUMNS];
        for (int row = 0; row < ROWS; row++) {
            String previous = null;
            for (int column = 0; column < COLUMNS; column++) {
                float left = (float) column / SAMPLES_PER_KEY;
                float top = (float) row / SAMPLES_PER_KEY;
                String key = view.diagnosticKey(keyCenter(column), keyCenter(row));
                if (column > 0 && !Objects.equals(key, previous)) {
                    path.moveTo(left, top);
                    path.lineTo(left, (float) (row + 1) / SAMPLES_PER_KEY);
                }
                if (row > 0 && !Objects.equals(key, previousRow[column])) {
                    path.moveTo(left, top);
                    path.lineTo((float) (column + 1) / SAMPLES_PER_KEY, top);
                }
                previous = key;
                previousRow[column] = key;
            }
        }
        return path;
    }

    private static float keyCenter(int coordinate) {
        return (coordinate + 0.5f) / SAMPLES_PER_KEY;
    }
}
