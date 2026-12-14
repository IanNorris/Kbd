package kbd.words;

/** Aggregate exact offers for the same words under stock and personalized prediction. */
public final class PredictionTotals {
    public final int words;
    public final int stockCentre;
    public final int stockAny;
    public final int personalCentre;
    public final int personalAny;
    public final int centreGains;
    public final int centreLosses;

    public PredictionTotals(int words, int stockCentre, int stockAny, int personalCentre, int personalAny,
                            int centreGains, int centreLosses) {
        if (words < 0 || stockCentre < 0 || stockAny < stockCentre || stockAny > words
                || personalCentre < 0 || personalAny < personalCentre || personalAny > words
                || centreGains < 0 || centreGains > personalCentre || centreGains > words - stockCentre
                || centreLosses < 0 || centreLosses > stockCentre || centreLosses > words - personalCentre
                || personalCentre - centreGains != stockCentre - centreLosses) {
            throw new IllegalArgumentException("Inconsistent prediction totals");
        }
        this.words = words;
        this.stockCentre = stockCentre;
        this.stockAny = stockAny;
        this.personalCentre = personalCentre;
        this.personalAny = personalAny;
        this.centreGains = centreGains;
        this.centreLosses = centreLosses;
    }

    public PredictionTotals plus(PredictionTotals other) {
        // Every other count is bounded by the word count, so checking the sum of words covers all seven fields.
        return new PredictionTotals(Math.addExact(words, other.words), stockCentre + other.stockCentre,
                stockAny + other.stockAny, personalCentre + other.personalCentre, personalAny + other.personalAny,
                centreGains + other.centreGains, centreLosses + other.centreLosses);
    }
}
