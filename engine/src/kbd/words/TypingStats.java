package kbd.words;

import java.util.Locale;

/** Aggregate counts for one typing session. */
public final class TypingStats {
    private static final String FORMAT = "kbd-typing-stats-1";
    private static final String NO_RATE = "—";
    private static final double PERCENT = 100.0;

    private int words;
    private int corrections;
    private int paceProtected;
    private int overrides;
    private int suggestions;
    private int tappedRepairs;
    private int suggestionUndos;
    private int backspaces;
    private int keptSpellings;
    private int centreTaps;

    /** Records the action metadata after an edit succeeds. */
    public void record(Edit edit) {
        switch (edit.event) {
            case WORD_COMMIT:
                words++;
                break;
            case PACE_PROTECTED:
                words++;
                paceProtected++;
                break;
            case AUTO_CORRECTION:
                words++;
                corrections++;
                break;
            case AUTO_OVERRIDE:
                overrides++;
                break;
            case TAPPED_REPAIR:
            case SUGGESTION:
                if (edit.event == Edit.Event.TAPPED_REPAIR) tappedRepairs++;
                words++;
                suggestions++;
                if (edit.keptSpelling) keptSpellings++;
                if (edit.centreTap) centreTaps++;
                break;
            case SUGGESTION_UNDO:
                suggestionUndos++;
                break;
            case BACKSPACE:
                backspaces++;
                break;
            case DELETE_WORD:
            case REDO:
            case NONE:
                break;
        }
    }

    public int words() { return words; }
    public int paceProtected() { return paceProtected; }
    public int corrections() { return corrections; }
    public int overrides() { return overrides; }
    public int tappedRepairs() { return tappedRepairs; }
    public int suggestions() { return suggestions; }
    public int suggestionUndos() { return suggestionUndos; }
    public int backspaces() { return backspaces; }
    public int keptSpellings() { return keptSpellings; }
    public int centreTaps() { return centreTaps; }

    public String correctionRate() { return rate(corrections, words); }
    public String overrideRate() { return rate(overrides, corrections); }

    public String export() {
        return FORMAT + '\n'
                + "words=" + words + '\n'
                + "corrections=" + corrections + '\n'
                + "overrides=" + overrides + '\n'
                + "suggestions=" + suggestions + '\n'
                + "tappedRepairs=" + tappedRepairs + '\n'
                + "suggestionUndos=" + suggestionUndos + '\n'
                + "backspaces=" + backspaces + '\n'
                + "keptSpellings=" + keptSpellings + '\n'
                + "centreTaps=" + centreTaps + '\n'
                + "correctionRate=" + correctionRate() + '\n'
                + "paceProtected=" + paceProtected + '\n'
                + "overrideRate=" + overrideRate() + '\n';
    }

    private static String rate(int count, int total) {
        return total == 0 ? NO_RATE : String.format(Locale.ROOT, "%.1f%%", PERCENT * count / total);
    }
}
