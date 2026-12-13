package kbd.words;

import java.nio.CharBuffer;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** Compares repair proposals on the same touch, dictionary and context evidence. */
final class RepairRanking {
    private static final int PREFIX_LENGTH = 2;
    private static final int MAX_NEARBY_LENGTH = 9;
    private static final int MAX_PREFIX_ENTRIES = 2_048;
    private static final int MIN_PREFIX_COUNT = 80;
    private static final int MAX_CONTEXT_ENTRIES = 4_096;
    private static final int MAX_CONTEXT_CANDIDATES = 24;
    private static final int MIN_CONTEXT_SCORE = 80;
    private static final int MAX_ALIGNMENT_CELLS = 120_000;
    // Only a tap near a boundary can displace an otherwise viable completion.
    private static final int MAX_BOUNDARY_COST = 42;
    private static final int MIN_CONTINUATION_SCORE = 140;
    private static final int COMPLETION_COST_WEIGHT = 2;

    // An extra wrong key costs more per letter in a short word.
    private static final int SHORT_WORD_LENGTH = 5;
    private static final int SHORT_ALIGNMENT_LIMIT = 29;
    private static final int ALIGNMENT_LIMIT = 35;
    private static final double FREQUENCY_WEIGHT = 6;
    // Once both words are common, their key alignment should decide between them.
    private static final int FREQUENCY_CEILING = 500;
    private static final double DECODER_BONUS = 10;
    private static final double PRIMARY_BONUS = 3;
    private static final double CONTEXT_WEIGHT = 0.04;
    private static final int MAX_CONTEXT_SCORE = 300;
    private static final double MIN_REPAIR_SCORE = 2;
    private static final double ALTERNATIVE_GAP = 16;
    private static final double AUTOMATIC_GAP = 5;

    private static final Comparator<Map.Entry<String, Integer>> CONTEXT_ORDER =
            Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue)
                    .thenComparing(Map.Entry::getKey, Comparator.reverseOrder());

    private RepairRanking() {}

    static Spelling againstCompletion(String source, TouchWord touches, int completionScore,
                                      Map<String, Integer> languageScores) {
        if (source.length() < PREFIX_LENGTH || languageScores.size() > MAX_CONTEXT_ENTRIES
                || !touches.aligned(source)) return Spelling.NONE;
        KeyboardEditDistance distance = null;
        String best = "";
        int bestScore = completionScore;
        for (Map.Entry<String, Integer> entry : languageScores.entrySet()) {
            String word = entry.getKey();
            int score = Math.min(MAX_CONTEXT_SCORE, entry.getValue());
            if (score < MIN_CONTINUATION_SCORE || score <= bestScore || word.length() != source.length()
                    || word.equals(source) || !WordLexicon.validPrefix(word)) continue;
            if (distance == null) distance = new KeyboardEditDistance(source, touches, MAX_ALIGNMENT_CELLS);
            int cost = distance.cost(word, MAX_BOUNDARY_COST);
            if (distance.exhausted()) return Spelling.NONE;
            if (cost > MAX_BOUNDARY_COST) continue;
            score -= COMPLETION_COST_WEIGHT * cost;
            if (score > bestScore || (score == bestScore && word.compareTo(best) < 0)) {
                bestScore = score;
                best = word;
            }
        }
        return best.isEmpty() ? Spelling.NONE : new Spelling(best, false, false, "");
    }

    static Spelling rank(String source, WordLexicon lexicon, TouchWord touches, Spelling primary,
                         String decoded, Map<String, Integer> languageScores) {
        if (!WordLexicon.validPrefix(source) || source.length() < WordLexicon.MIN_WORD_LENGTH
                || primary.literalFirst || MessagingTerms.contains(source) || lexicon.frequency(source) > 0) {
            return primary;
        }

        Ranking ranking = new Ranking(source, lexicon, touches, primary, bare(decoded), languageScores);
        ranking.offer(primary.word);
        ranking.offer(primary.alternative);
        ranking.offer(decoded);
        ranking.searchContext();
        if (lexicon.size() > 0) {
            if (source.length() <= MAX_NEARBY_LENGTH) ranking.searchSingleEdits();
            ranking.searchPrefix();
        }
        return ranking.result();
    }

    private static String bare(String word) {
        return WordText.fold(word).replace("'", "");
    }

    private static final class Ranking {
        private final String source;
        private final WordLexicon lexicon;
        private final Spelling primary;
        private final String primaryBare;
        private final String decoded;
        private final Map<String, Integer> languageScores;
        private final KeyboardEditDistance distance;
        private final Set<String> seen = new HashSet<>();
        private Candidate best;
        private Candidate runner;

        Ranking(String source, WordLexicon lexicon, TouchWord touches, Spelling primary,
                String decoded, Map<String, Integer> languageScores) {
            this.source = source;
            this.lexicon = lexicon;
            this.primary = primary;
            primaryBare = bare(primary.word);
            this.decoded = decoded;
            this.languageScores = languageScores;
            distance = new KeyboardEditDistance(source, touches, MAX_ALIGNMENT_CELLS);
        }

        void searchSingleEdits() {
            char[] letters = source.toCharArray();
            CharBuffer query = CharBuffer.wrap(letters);
            for (int index = 0; index < letters.length; index++) {
                char original = letters[index];
                String neighbors = KeyNeighbors.letters(original);
                for (int neighbor = 0; neighbor < neighbors.length(); neighbor++) {
                    letters[index] = neighbors.charAt(neighbor);
                    offerKnown(query);
                }
                if (index + 1 < letters.length && original != letters[index + 1]) {
                    letters[index] = letters[index + 1];
                    letters[index + 1] = original;
                    offerKnown(query);
                    letters[index + 1] = letters[index];
                }
                letters[index] = original;
            }
        }

        private void offerKnown(CharBuffer query) {
            int count = lexicon.frequencyOf(query);
            if (count >= Spelling.COMMON_COUNT) {
                String word = query.toString();
                consider(word, word, count);
            }
        }

        void searchPrefix() {
            String prefix = source.substring(0, PREFIX_LENGTH);
            int first = lexicon.lowerBound(prefix);
            int after = lexicon.prefixEnd(prefix);
            // A partial alphabetical range could leave out a stronger match or runner-up.
            if (after - first > MAX_PREFIX_ENTRIES) return;
            for (int index = first; index < after && !distance.exhausted(); index++) {
                int length = lexicon.lengthAt(index);
                int count = lexicon.frequencyAt(index);
                if (Math.abs(length - source.length()) <= 1 && count >= MIN_PREFIX_COUNT) {
                    String word = lexicon.wordAt(index);
                    consider(word, word, count);
                }
            }
        }

        void searchContext() {
            // An oversized input can still contribute context to every directly found candidate.
            if (languageScores.isEmpty() || languageScores.size() > MAX_CONTEXT_ENTRIES) return;
            PriorityQueue<Map.Entry<String, Integer>> retained =
                    new PriorityQueue<>(MAX_CONTEXT_CANDIDATES, CONTEXT_ORDER);
            for (Map.Entry<String, Integer> entry : languageScores.entrySet()) {
                if (entry.getValue() < MIN_CONTEXT_SCORE || !plausible(bare(entry.getKey()))) continue;
                if (retained.size() == MAX_CONTEXT_CANDIDATES) {
                    if (CONTEXT_ORDER.compare(entry, retained.element()) <= 0) continue;
                    retained.remove();
                }
                retained.add(entry);
            }
            for (Map.Entry<String, Integer> entry : retained) {
                offer(entry.getKey());
            }
        }

        void offer(String spelling) {
            String word = bare(spelling);
            consider(word, spelling, Math.max(lexicon.frequency(word), lexicon.frequency(spelling)));
        }

        private boolean plausible(String word) {
            return word.length() >= WordLexicon.MIN_WORD_LENGTH && WordLexicon.validPrefix(word)
                    && !word.startsWith(source) && canAlign(word);
        }

        private boolean canAlign(String word) {
            int gaps = Math.abs(source.length() - word.length());
            return gaps * KeyboardEditDistance.GAP_COST <= alignmentLimit(word);
        }

        private int alignmentLimit(String word) {
            int perLetter = source.length() <= SHORT_WORD_LENGTH ? SHORT_ALIGNMENT_LIMIT : ALIGNMENT_LIMIT;
            return perLetter * Math.max(source.length(), word.length());
        }

        private void consider(String word, String spelling, int count) {
            if (distance.exhausted() || !plausible(word) || !seen.add(word)) return;
            int limit = alignmentLimit(word);
            int cost = distance.cost(word, limit);
            if (cost > limit) return;

            boolean proposed = word.equals(primaryBare);
            boolean fromDecoder = word.equals(decoded);
            // A previous automatic proposal can already have dictionary evidence from the seed words.
            if (proposed && primary.automatic && !fromDecoder) count = Math.max(count, Spelling.COMMON_COUNT);
            int context = Math.max(languageScores.getOrDefault(word, 0),
                    languageScores.getOrDefault(WordText.fold(Contractions.canonical(spelling)), 0));
            double score = FREQUENCY_WEIGHT * Math.log1p(Math.min(FREQUENCY_CEILING, count))
                    + CONTEXT_WEIGHT * Math.min(MAX_CONTEXT_SCORE, context)
                    - cost / (double) Math.max(source.length(), word.length());
            if (fromDecoder) score += DECODER_BONUS;
            if (proposed) score += PRIMARY_BONUS;
            Candidate candidate = new Candidate(spelling, score);
            if (candidate.aheadOf(best)) {
                runner = best;
                best = candidate;
            } else if (candidate.aheadOf(runner)) {
                runner = candidate;
            }
        }

        Spelling result() {
            if (distance.exhausted() || best == null || best.score < MIN_REPAIR_SCORE) {
                return primary.automatic ? new Spelling(primary.word, false, false, primary.alternative) : primary;
            }
            double lead = runner == null ? Double.POSITIVE_INFINITY : best.score - runner.score;
            boolean automatic = primary.automatic && bare(best.word).equals(primaryBare)
                    && lead >= AUTOMATIC_GAP;
            return new Spelling(best.word, automatic, false, lead <= ALTERNATIVE_GAP ? runner.word : "");
        }
    }

    private static final class Candidate {
        final String word;
        final double score;

        Candidate(String word, double score) {
            this.word = word;
            this.score = score;
        }

        boolean aheadOf(Candidate other) {
            return other == null || score > other.score || score == other.score && word.compareTo(other.word) < 0;
        }
    }
}
