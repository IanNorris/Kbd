package kbd.spatial;

/** Weighted moments of a key's observed landing points. */
final class LandingStats {
    double weight;
    double x;
    double y;
    private double squaredX;
    private double squaredY;

    void add(float newX, float newY, double newWeight) {
        weight += newWeight;
        double differenceX = newX - x;
        double differenceY = newY - y;
        x += differenceX * newWeight / weight;
        y += differenceY * newWeight / weight;
        squaredX += newWeight * differenceX * (newX - x);
        squaredY += newWeight * differenceY * (newY - y);
    }

    double spreadX() {
        return spread(squaredX);
    }

    double spreadY() {
        return spread(squaredY);
    }

    private double spread(double squared) {
        return weight == 0 ? 0 : Math.sqrt(Math.max(0, squared / weight));
    }

    String encode() {
        return weight + "\t" + x + "\t" + y + "\t" + squaredX + "\t" + squaredY;
    }

    static LandingStats decode(String[] fields, int start) {
        LandingStats stats = new LandingStats();
        stats.weight = finite(fields[start]);
        stats.x = finite(fields[start + 1]);
        stats.y = finite(fields[start + 2]);
        stats.squaredX = finite(fields[start + 3]);
        stats.squaredY = finite(fields[start + 4]);
        if (stats.weight < 0 || stats.squaredX < 0 || stats.squaredY < 0) {
            throw new IllegalArgumentException("Invalid landing statistics");
        }
        return stats;
    }

    private static double finite(String field) {
        double number = Double.parseDouble(field);
        if (!Double.isFinite(number)) {
            throw new IllegalArgumentException("Invalid landing statistic");
        }
        return number;
    }
}
