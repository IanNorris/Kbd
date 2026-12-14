package kbd.words;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The review and the exported file use exactly the same snapshot. */
public final class TypoReport {
    public static final class Pair {
        public final String original;
        public final String replacement;
        public final int count;

        private Pair(String original, String replacement, int count) {
            this.original = original;
            this.replacement = replacement;
            this.count = count;
        }
    }

    public final List<Pair> pairs;

    TypoReport(PersonalTypos typos) {
        List<Pair> rows = new ArrayList<>();
        typos.forEach((original, replacement, count) -> rows.add(new Pair(original, replacement, count)));
        rows.sort((first, second) -> Integer.compare(second.count, first.count));
        pairs = Collections.unmodifiableList(rows);
    }

    public String export() {
        StringBuilder report = new StringBuilder("typed\tretyped\tcount\n");
        for (Pair pair : pairs) {
            report.append(pair.original).append('\t').append(pair.replacement).append('\t')
                  .append(pair.count).append('\n');
        }
        return report.toString();
    }
}
