package kbd.spatial;

import java.util.LinkedHashMap;
import java.util.Map;

/** Personalized recognition for the wide-Space layout. Learning uses confirmed intended keys. */
public final class SpatialModel {
    private static final String VERSION = "spatial-1";
    private static final double MAX_SAMPLE_DISTANCE = 0.95;
    private static final double PRIOR_WEIGHT = 4;
    private static final double MAX_SHIFT = 0.75;
    private static final double MIN_SPACE_CLUSTER_WEIGHT = 3;
    private static final double MIN_SPACE_CLUSTER_SEPARATION = 0.85;
    private static final double SPACE_CLUSTER_SPREAD_FACTOR = 1.5;
    private static final double MIN_SPACE_SPREAD = 0.70;
    private static final double MAX_SPACE_SPREAD = 1.75;
    private final Map<String, LandingStats> landings = new LinkedHashMap<>();
    private LandingStats leftSpace = new LandingStats();
    private LandingStats rightSpace = new LandingStats();
    private int sampleCount;

    /** Returns null where no printed key covers the point. */
    public static String baseline(float x, float y) {
        if (!KeyLayout.onGrid(x, y)) {
            return null;
        }
        for (KeyLayout.Key key : KeyLayout.keys()) {
            if (key.top == (int) y && x >= key.left && x < key.left + key.width) {
                return key.name;
            }
        }
        return null;
    }

    public String predict(float x, float y) {
        String stock = baseline(x, y);
        if (!KeyLayout.onGrid(x, y) || sampleCount == 0) {
            return stock;
        }
        String best = stock;
        double bestScore = stock == null ? 0 : margin(KeyLayout.key(stock), x, y);
        for (KeyLayout.Key key : KeyLayout.keys()) {
            double score = margin(key, x, y);
            if (score > bestScore) {
                best = key.name;
                bestScore = score;
            }
        }
        return best;
    }

    public void learn(String key, float x, float y) {
        learn(key, x, y, 1);
    }

    void learn(String name, float x, float y, double weight) {
        KeyLayout.Key key = KeyLayout.key(name);
        if (key == null || !Float.isFinite(x) || !Float.isFinite(y)
                || key.margin(x, y) < -MAX_SAMPLE_DISTANCE) {
            return;
        }
        landings.computeIfAbsent(name, ignored -> new LandingStats()).add(x, y, weight);
        if ("Space".equals(name)) {
            LandingStats side = x < key.centerX() ? leftSpace : rightSpace;
            side.add(x, y, weight);
        }
        sampleCount++;
    }

    public int samples() {
        return sampleCount;
    }

    /** Signed distance to the learned key edge in grid units, positive inside. */
    public double margin(KeyLayout.Key key, float x, float y) {
        LandingStats stats = landings.get(key.name);
        if (stats == null) {
            return key.margin(x, y);
        }
        if (!"Space".equals(key.name)) {
            double reliability = reliability(stats);
            double dx = shift(stats.x - key.centerX()) * reliability;
            double dy = shift(stats.y - key.centerY()) * reliability;
            return key.margin(x - dx, y - dy);
        }
        if (!spaceHasTwoRegions()) {
            return spaceScore(key, stats, x, y);
        }
        return Math.max(spaceScore(key, leftSpace, x, y), spaceScore(key, rightSpace, x, y));
    }

    private boolean spaceHasTwoRegions() {
        double separation = rightSpace.x - leftSpace.x;
        double spread = Math.hypot(leftSpace.spreadX(), rightSpace.spreadX());
        return leftSpace.weight >= MIN_SPACE_CLUSTER_WEIGHT
                && rightSpace.weight >= MIN_SPACE_CLUSTER_WEIGHT
                && separation >= MIN_SPACE_CLUSTER_SEPARATION
                && separation > SPACE_CLUSTER_SPREAD_FACTOR * spread;
    }

    private static double spaceScore(KeyLayout.Key key, LandingStats stats, float x, float y) {
        // Local influence keeps an edge correction for one thumb off the other thumb's territory.
        double spread = Math.max(MIN_SPACE_SPREAD, Math.min(MAX_SPACE_SPREAD, stats.spreadX()));
        double difference = (x - stats.x) / spread;
        double strength = reliability(stats) * Math.exp(-difference * difference / 2);
        double nearestX = Math.max(key.left, Math.min(key.left + key.width, stats.x));
        double dx = shift(stats.x - nearestX) * strength;
        double dy = shift(stats.y - key.centerY()) * strength;
        return key.margin(x - dx, y - dy);
    }

    private static double reliability(LandingStats stats) {
        // Observations retain less influence when they disagree about where the key lands.
        double uncertainty = 1 + stats.spreadY();
        return stats.weight / (stats.weight + PRIOR_WEIGHT * uncertainty);
    }

    private static double shift(double offset) {
        return Math.max(-MAX_SHIFT, Math.min(MAX_SHIFT, offset));
    }

    public String encode() {
        StringBuilder text = new StringBuilder(VERSION).append('\t').append(sampleCount);
        for (KeyLayout.Key key : KeyLayout.keys()) {
            LandingStats stats = landings.get(key.name);
            if (stats != null) {
                text.append('\n').append(key.name).append('\t').append(stats.encode());
            }
        }
        text.append("\nleftSpace\t").append(leftSpace.encode());
        return text.append("\nrightSpace\t").append(rightSpace.encode()).toString();
    }

    public static SpatialModel decode(String encoded) {
        SpatialModel model = new SpatialModel();
        if (encoded == null || encoded.isEmpty()) {
            return model;
        }
        String[] lines = encoded.split("\n");
        String[] header = lines[0].split("\t");
        if (header.length != 2 || !VERSION.equals(header[0])) {
            throw new IllegalArgumentException("Unknown spatial model format");
        }
        model.sampleCount = Integer.parseInt(header[1]);
        if (model.sampleCount < 0) {
            throw new IllegalArgumentException("Invalid spatial sample count");
        }
        for (int i = 1; i < lines.length; i++) {
            model.readLanding(lines[i]);
        }
        return model;
    }

    private void readLanding(String line) {
        String[] fields = line.split("\t");
        if (fields.length != 6) {
            throw new IllegalArgumentException("Invalid landing record");
        }
        LandingStats stats = LandingStats.decode(fields, 1);
        switch (fields[0]) {
            case "leftSpace":
                leftSpace = stats;
                break;
            case "rightSpace":
                rightSpace = stats;
                break;
            default:
                if (KeyLayout.key(fields[0]) == null || landings.putIfAbsent(fields[0], stats) != null) {
                    throw new IllegalArgumentException("Invalid landing key");
                }
        }
    }
}
