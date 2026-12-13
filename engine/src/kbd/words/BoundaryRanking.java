package kbd.words;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;

/** Ranks word boundaries only after the editor has established tap provenance. */
final class BoundaryRanking {
    static final int MAX_SOURCE_LENGTH = WordLexicon.MAX_WORD_LENGTH + ". ".length();
    private static final int MIN_NAME_LENGTH = 2;
    private static final int MIN_OMISSION_PART_LENGTH = 2;
    private static final int MIN_OMISSION_LENGTH = 5;
    // On the NextWords scale these thresholds need roughly 1.7%, 2.7% and 3% support.
    // A silent omission carries less evidence than a tap just outside Space.
    private static final int MIN_EDGE_SUPPORT = 55;
    private static final int MIN_OMISSION_SUPPORT = 72;
    private static final int MIN_NAME_SUPPORT = 76;
    private static final int MIN_SPLIT_LEAD = 18;
    private static final int MIN_NAME_LEAD = 36;
    private static final int EDGE_BONUS = 20;
    private static final int LEADING_DISCOUNT = 4;
    private static final int MAX_LEADING_SUPPORT = 35;
    private static final int SEED_SUPPORT = 64;
    private static final int PERSONAL_SUPPORT = 42;
    private static final int MIN_PERSONAL_COUNT = 2;
    private static final int MAX_COUNT_BONUS = 6;
    private static final int PERSONAL_COUNT_WEIGHT = 14;
    // Shared history already includes observations from the foreground app.
    private static final int APP_DISCOUNT = 2;
    private static final int CONTEXT_ORDER_WEIGHT = 12;

    private final WordLexicon lexicon;
    private final WordMarkov markov;
    private final NavigableMap<String, String> stock;
    private final Set<String> lowercaseStock;
    private final LanguageModel shared;
    private final LanguageModel app;
    private final LanguageModel[] seeds;

    static boolean plausible(int length, int spaceIndex, boolean shiftEdge) {
        if (length > MAX_SOURCE_LENGTH) return false;
        if (length >= MIN_OMISSION_LENGTH || shiftEdge && length > MIN_NAME_LENGTH) return true;
        return spaceIndex > 0 && spaceIndex < length - 1;
    }

    BoundaryRanking(WordLexicon lexicon, WordMarkov markov, NavigableMap<String, String> stock,
                    Set<String> lowercaseStock, LanguageModel shared, LanguageModel app,
                    LanguageModel... seeds) {
        this.lexicon = lexicon;
        this.markov = markov;
        this.stock = stock;
        this.lowercaseStock = lowercaseStock;
        this.shared = shared;
        this.app = app;
        this.seeds = seeds;
    }

    String repair(List<String> context, String source, int spaceIndex, boolean shiftEdge) {
        if (source == null || source.length() > MAX_SOURCE_LENGTH || spaceIndex < -1
                || spaceIndex >= source.length()) return "";
        if (spaceIndex > 0 && source.charAt(spaceIndex) == '.') {
            int right = spaceIndex + 1;
            if (right < source.length() && source.charAt(right) == ' ') right++;
            Split period = split(context, source.substring(0, spaceIndex), source.substring(right), true);
            return period == null ? "" : period.text;
        }
        if (!WordText.ordinaryAsciiCase(source)) return "";
        String folded = WordText.fold(source);
        if (LanguageSeed.CORRECTIONS.containsKey(folded) || !Contractions.offer(folded).isEmpty()
                || MessagingTerms.contains(folded)) return "";
        if (shiftEdge && folded.charAt(0) == 'a' && folded.length() > MIN_NAME_LENGTH) {
            String name = shiftedName(context, folded);
            if (!name.isEmpty()) return name;
        }
        if (known(folded)) return "";

        Split best = null;
        int runnerUp = 0;
        for (int index = 1; index < source.length(); index++) {
            String left = source.substring(0, index);
            Split ordinary = split(context, left, source.substring(index), false);
            Split edge = index == spaceIndex ? split(context, left, source.substring(index + 1), true) : null;
            Split winner = ordinary == null || (edge != null && edge.score > ordinary.score) ? edge : ordinary;
            if (winner == null) continue;
            Split other = winner == edge ? ordinary : edge;
            if (other != null) runnerUp = Math.max(runnerUp, other.score);
            if (best == null || winner.score > best.score) {
                if (best != null) runnerUp = Math.max(runnerUp, best.score);
                best = winner;
            } else {
                runnerUp = Math.max(runnerUp, winner.score);
            }
        }
        // A complete split needs a clear lead, and the literal must not be a real completion.
        if (best == null || best.score < runnerUp + MIN_SPLIT_LEAD || completes(folded)) return "";
        return best.text;
    }

    private Split split(List<String> context, String left, String right, boolean edge) {
        // Short prefixes can accidentally form a phrase, especially when one side is a or I.
        if (!edge && (left.length() < MIN_OMISSION_PART_LENGTH || right.length() < MIN_OMISSION_PART_LENGTH
                || left.length() + right.length() < MIN_OMISSION_LENGTH)) return null;
        // A mistapped period may have caused the editor to capitalize the second word.
        if (!WordText.ordinaryAsciiCase(left) || !WordText.ordinaryAsciiCase(right)) return null;
        String first = WordText.fold(left);
        String second = WordText.fold(right);
        if (!known(first) || !known(second)) return null;
        List<String> phrase = new ArrayList<>(context);
        if (phrase.size() == WordText.CONTEXT_WORDS) phrase.remove(0);
        phrase.add(first);
        int next = support(phrase, second, false);
        if (next < (edge ? MIN_EDGE_SUPPORT : MIN_OMISSION_SUPPORT)) return null;
        int leading = Math.min(MAX_LEADING_SUPPORT, support(context, first, false) / LEADING_DISCOUNT);
        int score = next + leading + (edge ? EDGE_BONUS : 0);
        String text = WordText.matchCase(display(first), left, false) + " " + display(second);
        return new Split(text, score);
    }

    private String shiftedName(List<String> context, String original) {
        if (context.isEmpty()) return "";
        String name = title(original.substring(1));
        // The literal can itself be a word. Require positive evidence for the cased name
        // and a substantial lead over the literal in this context.
        int intended = support(context, name, true);
        int literal = support(context, original, false);
        return intended >= MIN_NAME_SUPPORT && intended >= literal + MIN_NAME_LEAD ? name : "";
    }

    private int support(List<String> context, String word, boolean titleOnly) {
        if (context.isEmpty()) return 0;
        String folded = WordText.fold(word);
        String cased = title(folded);
        int best = 0;
        for (int order = 1; order <= context.size(); order++) {
            String suffix = WordText.contextKey(context, order);
            int specificity = order * CONTEXT_ORDER_WEIGHT;
            for (LanguageModel model : seeds) {
                if (observations(model, suffix, folded, cased, titleOnly) > 0) {
                    best = Math.max(best, SEED_SUPPORT + specificity);
                }
            }
            int learned = observations(shared, suffix, folded, cased, titleOnly)
                    + observations(app, suffix, folded, cased, titleOnly) / APP_DISCOUNT;
            if (learned >= MIN_PERSONAL_COUNT) {
                best = Math.max(best, PERSONAL_SUPPORT + specificity
                        + PERSONAL_COUNT_WEIGHT * Math.min(learned, MAX_COUNT_BONUS));
            }
        }
        // Markov words are folded. Only borrow their score for Shift if other evidence supplies the case.
        if (titleOnly && (!hasTitle(folded) || hasLowercase(folded))) return best;
        return Math.max(best, new NextWords(markov.next(context)).scoreExact(folded));
    }

    private boolean known(String word) {
        return stock.containsKey(word) || lexicon.frequency(word) > 0 || MessagingTerms.contains(word)
                || hasLowercase(word) || hasTitle(word);
    }

    private boolean hasLowercase(String word) {
        if (lowercaseStock.contains(word)) return true;
        for (LanguageModel model : seeds) {
            if (model.terms("").containsKey(word)) return true;
        }
        return contains(shared, word) || contains(app, word);
    }

    private boolean hasTitle(String word) {
        String cased = title(word);
        for (LanguageModel model : seeds) {
            if (model.terms("").containsKey(cased)) return true;
        }
        return contains(shared, cased) || contains(app, cased);
    }

    private String display(String word) {
        String stocked = stock.get(word);
        if (stocked != null) return lowercaseStock.contains(word) ? word : stocked;
        return hasTitle(word) && !hasLowercase(word) ? title(word) : word;
    }

    private boolean completes(String prefix) {
        if (lexicon.hasPrefix(prefix)) return true;
        String stocked = stock.ceilingKey(prefix);
        if (stocked != null && stocked.startsWith(prefix)) return true;
        for (LanguageModel model : seeds) {
            if (completes(model, prefix)) return true;
        }
        // Only consult the bounded learned vocabulary after finding a plausible repair.
        return completes(shared, prefix) || completes(app, prefix);
    }

    private static boolean completes(LanguageModel model, String prefix) {
        if (model == null) return false;
        for (String word : model.terms("").keySet()) {
            if (WordText.fold(word).startsWith(prefix)) return true;
        }
        return false;
    }

    private static boolean contains(LanguageModel model, String word) {
        return model != null && model.terms("").containsKey(word);
    }

    private static int observations(LanguageModel model, String context, String folded, String title,
                                    boolean titleOnly) {
        if (model == null) return 0;
        Map<String, Integer> terms = model.terms(context);
        int cased = terms.getOrDefault(title, 0);
        return titleOnly ? cased : cased + terms.getOrDefault(folded, 0);
    }

    private static String title(String word) {
        return Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }

    private static final class Split {
        final String text;
        final int score;

        Split(String text, int score) {
            this.text = text;
            this.score = score;
        }
    }
}
