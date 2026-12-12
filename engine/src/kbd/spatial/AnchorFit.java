package kbd.spatial;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Fits physical row height and the empty gap above the usable bottom of the screen. */
public final class AnchorFit {
    private static final int MIN_ROWS = 3;
    private static final double MAX_ROW_RESIDUAL = 0.65;
    private final Map<String, List<Float>> taps = new LinkedHashMap<>();
    private float rowHeight;
    private float gap;

    public void add(String key, float distanceAboveBottom) {
        if (KeyLayout.key(key) == null || !Float.isFinite(distanceAboveBottom)
                || distanceAboveBottom < 0) {
            return;
        }
        taps.computeIfAbsent(key, ignored -> new ArrayList<>()).add(distanceAboveBottom);
        fit();
    }

    public float rowHeight() {
        return rowHeight;
    }

    public float gap() {
        return gap;
    }

    public boolean valid() {
        return rowHeight > 0;
    }

    private void fit() {
        rowHeight = 0;
        gap = 0;
        List<Row> rows = observedRows();
        if (rows.size() < MIN_ROWS) {
            return;
        }
        List<Double> slopes = new ArrayList<>();
        for (int lower = 0; lower < rows.size(); lower++) {
            Row bottom = rows.get(lower);
            for (int higher = lower + 1; higher < rows.size(); higher++) {
                Row top = rows.get(higher);
                if (top.observed <= bottom.observed) {
                    return;
                }
                slopes.add((top.observed - bottom.observed) / (top.center - bottom.center));
            }
        }
        double height = median(slopes);
        List<Double> residuals = new ArrayList<>();
        for (Row row : rows) {
            residuals.add(row.observed - row.center * height);
        }
        double offset = median(residuals);
        for (double residual : residuals) {
            if (Math.abs(residual - offset) > height * MAX_ROW_RESIDUAL) {
                return;
            }
        }
        rowHeight = (float) height;
        gap = (float) Math.max(0, offset);
    }

    private List<Row> observedRows() {
        List<List<Double>> landmarksByRow = new ArrayList<>();
        for (int index = 0; index < KeyLayout.ROWS; index++) {
            landmarksByRow.add(new ArrayList<>());
        }
        for (Map.Entry<String, List<Float>> entry : taps.entrySet()) {
            int top = KeyLayout.key(entry.getKey()).top;
            int rowFromBottom = KeyLayout.ROWS - 1 - top;
            List<Double> heights = new ArrayList<>();
            for (float distance : entry.getValue()) {
                heights.add((double) distance);
            }
            landmarksByRow.get(rowFromBottom).add(median(heights));
        }
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < landmarksByRow.size(); i++) {
            List<Double> landmarks = landmarksByRow.get(i);
            if (!landmarks.isEmpty()) {
                rows.add(new Row(i + 0.5, median(landmarks)));
            }
        }
        return rows;
    }

    private static double median(List<Double> values) {
        Collections.sort(values);
        int middle = values.size() / 2;
        if (values.size() % 2 == 1) {
            return values.get(middle);
        }
        return (values.get(middle - 1) + values.get(middle)) / 2;
    }

    private static final class Row {
        final double center;
        final double observed;

        Row(double center, double observed) {
            this.center = center;
            this.observed = observed;
        }
    }
}
