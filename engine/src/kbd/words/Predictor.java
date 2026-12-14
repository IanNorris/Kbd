package kbd.words;

import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.ToIntFunction;
import java.nio.charset.StandardCharsets;
import kbd.chars.TouchDecoder;

/** A bounded variable-order language model shared by editing sessions. */
public final class Predictor {
    public static final int PACE_WARMUP_WORDS = TypingPace.WARMUP_WORDS;

    private static final String FORMAT = "kbd-words-1";
    // These tags are outside the base64 alphabet used by legacy app fields.
    private static final String SAVED_RECORD = "!word";
    private static final String REJECTION_RECORD = "!reject";
    private static final String TRAINING_RECORD = "!training";
    private static final String TYPO_RECORD = "!typo";
    private static final String PACE_RECORD = "!pace";
    static final int MAX_SHARED_ENTRIES = 3072;
    private static final int MAX_APP_ENTRIES = 768;
    private static final int MAX_APPS = 16;
    private static final int MAX_APP_ID_LENGTH = 160;
    private static final int MAX_ENCODED_LENGTH = 16_000_000;
    private static final int MIN_PHRASE_OBSERVATIONS = 3;
    private static final int MAX_PHRASE_WORDS = 3;
    private static final int[] CONTEXT_WEIGHTS = {14, 48, 140, 390};
    // An app observation is also in shared history. Give it a smaller second vote.
    private static final int[] PERSONAL_WEIGHTS = {4, 12, 36, 72};
    private static final int[] APP_WEIGHTS = {2, 6, 18, 36};
    private static final int OPENING_WEIGHT = 20;
    // Only repeated transitions should outrank strong seed examples on their own.
    private static final int REPEAT_BONUS = 42;
    private static final int SPECIFIC_PREFIX_LENGTH = 2;
    private static final int SPECIFIC_PREFIX_MULTIPLIER = 2;
    // The side slots can afford a more personal guess once a user has begun a word.
    private static final int SIDE_FREQUENCY_WEIGHT = 10;
    private static final int WEAK_APP_SUPPORT_DISCOUNT = 2;
    private static final int MIN_APP_CENTER_OBSERVATIONS = 3;
    private static final int LEFT = 0;
    private static final int CENTER = 1;
    private static final int RIGHT = 2;
    private static final int COMPLETION_LIMIT = 3;
    // An explicit spelling should have a stronger prefix vote than a common corpus entry.
    private static final int SAVED_COMPLETION_WEIGHT = 200;
    // Let a strong continuation or personal usage outrank raw corpus frequency.
    private static final int CORPUS_WEIGHT = 5;
    // The seed sentences are examples. A single example should not beat hundreds of observations.
    private static final int SEED_DISCOUNT = 8;
    private static final NavigableMap<String, String> STOCK = new TreeMap<>();
    private static final Set<String> LOWERCASE_STOCK = new HashSet<>();
    private static final LanguageModel GENERAL = seed(LanguageSeed.GENERAL_WORDS, LanguageSeed.GENERAL_SENTENCES);
    private static final LanguageModel TECHNICAL = seed(LanguageSeed.TECHNICAL_WORDS, LanguageSeed.TECHNICAL_SENTENCES);
    private static final LanguageModel BOUNDARY = seed("", LanguageSeed.BOUNDARY_SENTENCES);
    private static final LanguageModel[] BOUNDARY_SEEDS = {GENERAL, TECHNICAL, BOUNDARY};

    private final PersonalTypos typos = new PersonalTypos();
    private boolean personalTypos;
    private LanguageModel imported = new LanguageModel(MAX_SHARED_ENTRIES);
    private final LanguageModel shared = new LanguageModel(MAX_SHARED_ENTRIES);
    private final Map<String, LanguageModel> apps = new LinkedHashMap<>(MAX_APPS, 0.75f, true);
    private final PersonalDictionary dictionary = new PersonalDictionary();
    private final CorrectionRejections rejections = new CorrectionRejections();
    private final TypingPace pace = new TypingPace();
    private final LineContinuations lines = new LineContinuations();

    private TouchDecoder decoder;
    private WordLexicon lexicon = WordLexicon.empty();
    private WordMarkov markov = WordMarkov.empty();

    public Predictor() {}

    public static boolean isPersonalWord(String word) {
        return PersonalDictionary.valid(word);
    }

    public synchronized List<String> savedWords() {
        return dictionary.words();
    }

    public synchronized List<String> learnedWords() {
        Map<String, Integer> spellings = new HashMap<>(shared.terms(""));
        imported.terms("").forEach((word, count) -> spellings.merge(word, count, Integer::sum));
        for (LanguageModel app : apps.values()) {
            app.terms("").forEach((word, count) -> spellings.merge(word, count, Integer::sum));
        }
        Map<String, String> vocabulary = new TreeMap<>();
        spellings.forEach((word, count) -> {
            String folded = WordText.fold(word);
            if (dictionary.get(folded) == null) {
                vocabulary.merge(folded, word, (one, two) -> preferredSpelling(spellings, one, two));
            }
        });
        return new ArrayList<>(vocabulary.values());
    }

    private static String preferredSpelling(Map<String, Integer> counts, String one, String two) {
        int difference = counts.get(one) - counts.get(two);
        return difference > 0 || (difference == 0 && one.compareTo(two) <= 0) ? one : two;
    }

    public synchronized boolean addWord(String word) {
        return dictionary.add(word);
    }

    public synchronized boolean renameWord(String original, String replacement) {
        return dictionary.rename(original, replacement);
    }

    public synchronized boolean forgetWord(String word) {
        if (!isPersonalWord(word)) return false;
        String folded = WordText.fold(word);
        boolean changed = dictionary.remove(folded);
        changed |= rejections.forget(folded);
        changed |= typos.forget(folded);
        changed |= imported.forget(folded);
        changed |= lines.forget(folded);
        changed |= shared.forget(folded);
        for (LanguageModel app : apps.values()) changed |= app.forget(folded);
        apps.values().removeIf(app -> app.entries().isEmpty());
        return changed;
    }

    public synchronized void replaceTraining(TextTraining training) {
        // The same import may be previewed or applied to multiple independent predictors.
        LanguageModel copy = new LanguageModel(MAX_SHARED_ENTRIES);
        training.model().entries().forEach((context, terms) ->
                terms.forEach((word, count) -> copy.set(context, word, count)));
        imported = copy;
    }

    public synchronized boolean hasTraining() { return !imported.entries().isEmpty(); }

    public synchronized void clearTraining() { imported = new LanguageModel(MAX_SHARED_ENTRIES); }

    public synchronized void setPersonalTypos(boolean enabled) { personalTypos = enabled; }

    synchronized void observeTypo(String original, String replacement) {
        typos.record(original, replacement);
    }

    public synchronized int typoCount() { return typos.size(); }

    public synchronized TypoReport typoReport() { return new TypoReport(typos); }

    public synchronized boolean removeTypo(String original, String replacement) {
        return typos.remove(original, replacement);
    }

    public synchronized void clearTypos() { typos.clear(); }

    public synchronized int rejectionCount() {
        return rejections.size();
    }

    public synchronized void clearRejections() {
        rejections.clear();
    }

    TypingPace pace() {
        return pace;
    }

    /** Returns the typical gap between letters in milliseconds, or zero during warm-up. */
    public synchronized int typicalGapMs() {
        return pace.typicalGapMs();
    }

    /** Returns the number of eligible words measured, up to the warm-up total. */
    public synchronized int paceSamples() {
        return pace.samples();
    }

    public synchronized void resetPace() {
        pace.reset();
    }

    synchronized void reject(String original, String correction) {
        rejections.record(original, correction);
    }

    synchronized boolean observeLines(String appId, String prompt, String followingLine) {
        return validApp(appId) && lines.observe(appId, prompt, followingLine);
    }

    synchronized String lineContinuation(String appId, String prompt) {
        return validApp(appId) ? lines.offer(appId, prompt) : "";
    }

    public synchronized void clearLineContinuations() {
        lines.clear();
    }

    synchronized boolean hasSavedPrefix(String prefix) {
        return dictionary.hasPrefix(WordText.fold(prefix));
    }

    public synchronized void setLanguageTools(TouchDecoder decoder, WordLexicon words) {
        setLanguageTools(decoder, words, null);
    }

    public synchronized void setLanguageTools(TouchDecoder decoder, WordLexicon words, WordMarkov markov) {
        this.markov = markov == null ? WordMarkov.empty() : markov;
        this.decoder = decoder;
        lexicon = words == null ? WordLexicon.empty() : words;
    }

    synchronized void learn(String appId, List<String> context, String word) {
        if (!WordText.learnable(word)) {
            return;
        }
        shared.observe(context, word);
        if (validApp(appId)) {
            modelFor(appId).observe(context, word);
        }
    }

    synchronized boolean isKnownWord(String word, boolean personal) {
        String folded = WordText.fold(word);
        return STOCK.containsKey(folded) || MessagingTerms.contains(folded) || lexicon.frequency(folded) > 0
                || !Contractions.offer(folded).isEmpty()
                || (personal && (dictionary.get(folded) != null
                || shared.terms("").containsKey(word) || shared.terms("").containsKey(folded)
                || imported.terms("").containsKey(word) || imported.terms("").containsKey(folded)));
    }

    /** Returns a repair for an eligible tap token, or an empty string to keep the literal. */
    synchronized String boundaryRepair(String appId, boolean personal, String previous, String source,
                                       int spaceIndex, boolean shiftEdge) {
        if (source == null || !BoundaryRanking.plausible(source.length(), spaceIndex, shiftEdge)) return "";
        if (personal && (hasSavedPrefix(source) || !personalRepair(source).isEmpty())) return "";
        BoundaryRanking ranking = new BoundaryRanking(lexicon, markov, STOCK, LOWERCASE_STOCK,
                personal ? shared : null, personal ? apps.get(appId) : null, BOUNDARY_SEEDS);
        return ranking.repair(WordText.context(previous), source, spaceIndex, shiftEdge);
    }

    private String personalRepair(String prefix) {
        if (!personalTypos || !WordText.ordinaryAsciiCase(prefix)) return "";
        String correction = typos.correction(prefix);
        // A correction of a valid word may be a change of mind. Keep those pairs for review only.
        if (correction.isEmpty() || isKnownWord(prefix, true) || hasSavedPrefix(prefix)) return "";
        return correction;
    }

    private Spelling initialRepair(String prefix, boolean personal, TouchWord touches) {
        Spelling proposal = Spelling.choose(prefix, STOCK, lexicon, touches, decoder);
        if (!personal || proposal == Spelling.NONE) return proposal;
        String folded = WordText.fold(prefix);
        boolean completion = dictionary.hasPrefix(folded);
        if (imported.terms("").containsKey(folded)) return proposal.forLearnedWord();
        if (!completion) {
            for (String word : imported.terms("").keySet()) {
                if (word.startsWith(folded)) {
                    completion = true;
                    break;
                }
            }
        }
        for (String word : shared.terms("").keySet()) {
            String learned = WordText.fold(word);
            if (learned.equals(folded)) return proposal.forLearnedWord();
            if (learned.startsWith(folded)) completion = true;
        }
        // An unfinished personal name should still reach the contextual ranker.
        return completion && !proposal.word.contains("'") ? Spelling.NONE : proposal;
    }

    synchronized Suggestions suggestions(String appId, boolean personal, String previous, String prefix,
                                         TouchWord touches, boolean dismissed) {
        List<String> context = WordText.context(previous);
        Map<String, Candidate> candidates = new HashMap<>();
        String folded = WordText.fold(prefix);
        addScores(candidates, GENERAL, context, folded, CONTEXT_WEIGHTS, Evidence.SEED);
        addScores(candidates, TECHNICAL, context, folded, CONTEXT_WEIGHTS, Evidence.SEED);
        NextWords next = new NextWords(markov.next(context));
        if (next.hasEvidence()) candidates.values().forEach(candidate -> candidate.score /= SEED_DISCOUNT);
        LanguageModel app = personal ? apps.get(appId) : null;
        if (personal) {
            addScores(candidates, shared, context, folded, PERSONAL_WEIGHTS, Evidence.SHARED);
            if (hasTraining()) addScores(candidates, imported, context, folded, PERSONAL_WEIGHTS, Evidence.SHARED);
            if (app != null) {
                addScores(candidates, app, context, folded, APP_WEIGHTS, Evidence.APP);
            }
        }
        addCompletions(candidates, folded);
        MessagingTerms.complete(folded, (word, score) -> completion(candidates, word).score += score);
        next.score(folded, (word, score) -> {
            String display = LOWERCASE_STOCK.contains(word) ? word : STOCK.getOrDefault(word, word);
            completion(candidates, display).score += score;
        });
        if (personal) dictionary.complete(folded, word -> candidates
                .computeIfAbsent(WordText.fold(word), ignored -> new Candidate(word)).score += SAVED_COMPLETION_WEIGHT);
        boolean exactSaved = personal && dictionary.get(folded) != null;
        Spelling repair = dismissed || exactSaved || prefix.isEmpty() ? Spelling.NONE
                : rankRepair(prefix, folded, candidates, touches, next, context, personal, app);
        if (personal && !dismissed && !exactSaved && !prefix.isEmpty()) {
            String correction = personalRepair(prefix);
            // Don't demote a matching, independently justified Space correction to tap-only.
            if (!correction.isEmpty() && (!correction.equals(repair.word) || repair.literalFirst)) {
                repair = new Spelling(correction, false, false, "");
            }
        }
        boolean rejected = personal && !repair.word.isEmpty() && rejections.tapOnly(prefix, repair.word);
        if (rejected) repair = new Spelling(repair.word, false, true, repair.alternative);
        return arrange(candidates, repair, previous, prefix, dismissed, personal, exactSaved || rejected, context, app);
    }

    private Spelling rankRepair(String prefix, String folded, Map<String, Candidate> candidates,
                                TouchWord touches, NextWords next, List<String> context,
                                boolean personal, LanguageModel app) {
        Spelling primary = initialRepair(prefix, personal, touches);
        if (personal && primary.literalFirst && (shared.terms("").containsKey(folded)
                || imported.terms("").containsKey(folded))) return primary;
        if (!WordText.ordinaryAsciiCase(prefix) || primary.literalFirst || primary.word.contains("'")
                || LanguageSeed.CORRECTIONS.containsKey(folded) || candidates.containsKey(folded)
                || lexicon.frequency(folded) > 0 || MessagingTerms.contains(folded)) {
            return next.rank(primary, prefix);
        }
        if (!candidates.isEmpty()) {
            if (primary != Spelling.NONE || context.isEmpty() || !touches.aligned(folded)) return primary;
            int strongest = 0;
            for (Candidate candidate : candidates.values()) strongest = Math.max(strongest, candidate.score);
            return RepairRanking.againstCompletion(folded, touches, strongest,
                    repairContext(context, next, personal, app));
        }
        if (lexicon.size() == 0) return next.rank(primary, prefix);
        primary = rescue(folded, primary, next, touches);
        return RepairRanking.rank(folded, lexicon, touches, primary,
                touches.candidate(prefix, decoder), repairContext(context, next, personal, app));
    }

    private Map<String, Integer> repairContext(List<String> context, NextWords next,
                                               boolean personal, LanguageModel app) {
        // A wrong first key must not filter out the intended continuation.
        Map<String, Integer> scores = new HashMap<>();
        next.score("", (word, score) -> scores.put(word, score));
        if (personal) {
            addContinuations(scores, context, shared, PERSONAL_WEIGHTS);
            if (hasTraining()) addContinuations(scores, context, imported, PERSONAL_WEIGHTS);
            if (app != null) addContinuations(scores, context, app, APP_WEIGHTS);
        }
        return scores;
    }

    private static void addContinuations(Map<String, Integer> scores, List<String> context,
                                         LanguageModel model, int[] weights) {
        for (int order = 1; order <= context.size(); order++) {
            String key = WordText.contextKey(context, order);
            for (Map.Entry<String, Integer> term : model.terms(key).entrySet()) {
                int weight = termScore(term.getValue(), weights[order], true);
                scores.merge(WordText.fold(term.getKey()), weight, Integer::sum);
            }
        }
    }

    private Spelling rescue(String source, Spelling primary, NextWords next, TouchWord touches) {
        // Rare corpus entries can themselves be typos. Retain these on the right if a stronger repair wins.
        if (primary != Spelling.NONE && (primary.automatic || primary.literalFirst
                || !primary.alternative.isEmpty() || primary.word.contains("'")
                || lexicon.frequency(primary.word) >= Spelling.COMMON_COUNT || STOCK.containsKey(primary.word))) return primary;
        if (lexicon.frequency(source) > 0 || STOCK.containsKey(source)) return primary;
        String word = TypoRescue.find(source, lexicon, next.expected());
        if (word.isEmpty()) word = LongWordRescue.find(source, lexicon, touches);
        return word.isEmpty() ? primary : new Spelling(word, false, false, primary.word);
    }

    private Suggestions arrange(Map<String, Candidate> candidates, Spelling correction, String previous,
                                String prefix, boolean dismissed, boolean personal, boolean keepOriginal, List<String> context,
                                LanguageModel app) {
        Suggestions offers = new Suggestions(correction);
        String[] slots = offers.slots;
        String folded = WordText.fold(prefix);
        Candidate exact = candidates.get(folded);
        boolean verbatim = dismissed || correction.literalFirst
                || (correction == Spelling.NONE && (exact != null || lexicon.frequency(folded) > 0));
        String center = keepOriginal ? prefix
                : verbatim ? exactOffer(prefix, folded) : firstOffer(candidates, correction.word, prefix, app);
        if (center.isEmpty()) {
            return offers;
        }
        boolean capital = WordText.sentenceStart(previous);
        slots[CENTER] = verbatim || correction != Spelling.NONE ? WordText.matchCase(center, prefix, capital)
                : displayCompletion(center, prefix, capital, personal);
        int side = LEFT;
        if (correction != Spelling.NONE) {
            slots[LEFT] = correction.literalFirst ? WordText.matchCase(correction.word, prefix, false) : prefix;
            if (!correction.alternative.isEmpty()) {
                slots[RIGHT] = WordText.matchCase(correction.alternative, prefix, false);
                return offers;
            }
            side = RIGHT;
        }
        // Find just the two remaining slots instead of sorting thousands of learned words.
        String centreKey = WordText.fold(center);
        String leftKey = WordText.fold(slots[LEFT]);
        Candidate best = null;
        Candidate second = null;
        for (Map.Entry<String, Candidate> entry : candidates.entrySet()) {
            if (entry.getKey().equals(centreKey) || entry.getKey().equals(leftKey)) continue;
            Candidate candidate = entry.getValue();
            if (candidate.aheadOf(best, Candidate::sideScore)) {
                second = best;
                best = candidate;
            } else if (candidate.aheadOf(second, Candidate::sideScore)) {
                second = candidate;
            }
        }
        if (best != null) slots[side] = displayCompletion(best.word, prefix, capital, personal);
        if (side == LEFT && second != null) slots[RIGHT] = displayCompletion(second.word, prefix, capital, personal);
        if (personal && prefix.isEmpty() && !context.isEmpty()) {
            slots[CENTER] = phrase(context, slots[CENTER], app);
        }
        return offers;
    }

    private String displayCompletion(String word, String prefix, boolean capital, boolean personal) {
        String saved = personal ? dictionary.get(WordText.fold(word)) : null;
        return saved == null ? WordText.matchCase(word, prefix, capital) : saved;
    }

    /** Serializes personal vocabulary and history. Store the result in private app storage. */
    public synchronized String encode() {
        StringBuilder output = new StringBuilder(FORMAT).append('\n');
        encodeModel(output, "", shared);
        apps.forEach((appId, model) -> encodeModel(output, base64(appId), model));
        encodeModel(output, TRAINING_RECORD, imported);
        typos.forEach((original, replacement, count) ->
                appendRecord(output, TYPO_RECORD, base64(original), replacement, count));
        for (String word : dictionary.words()) appendRecord(output, SAVED_RECORD, "", word, 1);
        rejections.forEach((original, correction, count) ->
                appendRecord(output, REJECTION_RECORD, base64(original), correction, count));
        pace.appendRecord(output, PACE_RECORD);
        lines.forEach((key, following, count, total) -> output.append(LineContinuations.RECORD)
                .append('\t').append(key).append('\t').append(base64(following))
                .append('\t').append(count).append('\t').append(total).append('\n'));
        return output.toString();
    }

    public static Predictor decode(String encoded) {
        Predictor predictor = new Predictor();
        if (encoded == null || encoded.length() > MAX_ENCODED_LENGTH || !encoded.startsWith(FORMAT + "\n")) {
            return predictor;
        }
        for (String line : encoded.substring(FORMAT.length() + 1).split("\n")) {
            predictor.decodeLine(line);
        }
        return predictor;
    }

    private LanguageModel modelFor(String appId) {
        LanguageModel model = apps.get(appId);
        if (model != null) {
            return model;
        }
        if (apps.size() >= MAX_APPS) {
            apps.remove(apps.keySet().iterator().next());
        }
        model = new LanguageModel(MAX_APP_ENTRIES);
        apps.put(appId, model);
        return model;
    }

    private static boolean validApp(String appId) {
        return appId != null && !appId.isEmpty() && appId.length() <= MAX_APP_ID_LENGTH;
    }

    private String phrase(List<String> context, String first, LanguageModel app) {
        String next = likely(context, app);
        if (!WordText.fold(next).equals(WordText.fold(first))) {
            return first;
        }
        StringBuilder phrase = new StringBuilder(first);
        for (int count = 1; count < MAX_PHRASE_WORDS; count++) {
            appendContext(context, next);
            next = likely(context, app);
            if (next.isEmpty()) {
                break;
            }
            phrase.append(' ').append(next);
        }
        return phrase.toString();
    }

    private String likely(List<String> context, LanguageModel app) {
        for (int order = context.size(); order > 0; order--) {
            String key = WordText.contextKey(context, order);
            String sharedOffer = confident(shared.terms(key));
            if (!sharedOffer.isEmpty()) {
                return sharedOffer;
            }
            if (app != null) {
                String appOffer = confident(app.terms(key));
                if (!appOffer.isEmpty()) {
                    return appOffer;
                }
            }
            String fromFile = confident(imported.terms(key));
            if (!fromFile.isEmpty()) return fromFile;
        }
        return "";
    }

    private static String confident(Map<String, Integer> terms) {
        int total = 0;
        int best = 0;
        String word = "";
        for (Map.Entry<String, Integer> entry : terms.entrySet()) {
            total += entry.getValue();
            if (entry.getValue() > best) {
                best = entry.getValue();
                word = entry.getKey();
            }
        }
        // Require a repeated continuation that accounts for at least three quarters of observations.
        return best >= MIN_PHRASE_OBSERVATIONS && best * 4 >= total * 3 ? word : "";
    }

    private static String firstOffer(Map<String, Candidate> candidates, String correction, String prefix,
                                     LanguageModel app) {
        if (!correction.isEmpty()) {
            return correction;
        }
        Candidate best = null;
        ToIntFunction<Candidate> rank = app == null ? candidate -> candidate.score : Candidate::appCenterScore;
        for (Candidate candidate : candidates.values()) {
            if (candidate.aheadOf(best, rank)) best = candidate;
        }
        return best == null ? prefix : best.word;
    }

    private static String exactOffer(String prefix, String folded) {
        String stock = STOCK.get(folded);
        return stock != null && prefix.equals(folded) && !LOWERCASE_STOCK.contains(folded) ? stock : prefix;
    }

    private void addCompletions(Map<String, Candidate> candidates, String prefix) {
        if (prefix.isEmpty()) return;
        for (String word : DictionaryCompletions.best(lexicon, prefix, COMPLETION_LIMIT)) {
            Candidate candidate = completion(candidates, word);
            int frequency = lexicon.frequency(word);
            candidate.score += CORPUS_WEIGHT * (Integer.SIZE - Integer.numberOfLeadingZeros(frequency));
        }
    }

    private static Candidate completion(Map<String, Candidate> candidates, String word) {
        // Earlier versions learned bare spellings. Merge their scores with the punctuated form.
        String spelling = Contractions.canonical(word);
        return candidates.computeIfAbsent(WordText.fold(spelling), ignored -> new Candidate(spelling));
    }

    private enum Evidence { SEED, SHARED, APP }
    private enum Term { WORD, OPENING, CONTINUATION }

    private static void addScores(Map<String, Candidate> candidates, LanguageModel model, List<String> context,
                                  String prefix, int[] weights, Evidence evidence) {
        for (int order = 0; order <= context.size(); order++) {
            int weight = weights[order];
            if (evidence != Evidence.SEED && order == 0 && prefix.length() >= SPECIFIC_PREFIX_LENGTH) {
                weight *= SPECIFIC_PREFIX_MULTIPLIER;
            }
            Term kind = order > 0 ? Term.CONTINUATION : Term.WORD;
            addTerms(candidates, model.terms(WordText.contextKey(context, order)), prefix, weight, evidence, kind);
        }
        if (evidence != Evidence.SEED && context.isEmpty()) {
            addTerms(candidates, model.terms(LanguageModel.OPENING), prefix, OPENING_WEIGHT, evidence, Term.OPENING);
        }
    }

    private static void addTerms(Map<String, Candidate> candidates, Map<String, Integer> terms,
                                 String prefix, int weight, Evidence evidence, Term kind) {
        boolean continuation = kind == Term.CONTINUATION;
        boolean personal = evidence != Evidence.SEED;
        for (Map.Entry<String, Integer> entry : terms.entrySet()) {
            String word = entry.getKey();
            String folded = WordText.fold(word);
            if (!folded.startsWith(prefix)) continue;
            // An isolated initial is weak evidence that the next one-letter prefix is complete.
            if (personal && folded.length() == 1 && !STOCK.containsKey(folded)) continue;
            Candidate candidate = prefix.isEmpty() || !personal
                    ? candidates.computeIfAbsent(folded, ignored -> new Candidate(word))
                    : completion(candidates, word);
            int observations = entry.getValue();
            int score = termScore(observations, weight, personal && continuation);
            candidate.score += score;
            if (evidence == Evidence.SHARED && kind == Term.WORD) candidate.sharedFrequency += score;
            if (evidence == Evidence.APP) candidate.appObservations = Math.max(candidate.appObservations, observations);
            if (personal && !continuation && !prefix.isEmpty()) {
                candidate.sideBonus += termScore(observations, SIDE_FREQUENCY_WEIGHT, false);
            }
        }
    }

    private static int termScore(int observations, int weight, boolean personalContinuation) {
        int score = (Integer.SIZE - Integer.numberOfLeadingZeros(observations)) * weight;
        return personalContinuation && observations >= MIN_PHRASE_OBSERVATIONS ? score + REPEAT_BONUS : score;
    }

    private static LanguageModel seed(String words, String[] sentences) {
        LanguageModel model = new LanguageModel(MAX_SHARED_ENTRIES);
        int weight = 96;
        for (String word : words.split(" ")) {
            if (WordText.learnable(word)) {
                STOCK.putIfAbsent(WordText.fold(word), word);
                if (word.equals(WordText.fold(word))) {
                    LOWERCASE_STOCK.add(word);
                }
                model.set("", word, Math.max(1, weight));
            }
            weight--;
        }
        for (String sentence : sentences) {
            List<String> context = new ArrayList<>();
            for (String word : sentence.split(" ")) {
                model.observe(context, word);
                appendContext(context, word);
            }
        }
        return model;
    }

    private static void appendContext(List<String> context, String word) {
        context.add(WordText.fold(word));
        if (context.size() > WordText.CONTEXT_WORDS) {
            context.remove(0);
        }
    }

    private static void encodeModel(StringBuilder output, String app, LanguageModel model) {
        model.entries().forEach((context, terms) -> {
            String key = base64(context);
            terms.forEach((word, count) -> appendRecord(output, app, key, word, count));
        });
    }

    private static void appendRecord(StringBuilder output, String tag, String key, String word, int count) {
        output.append(tag).append('\t').append(key).append('\t')
                .append(base64(word)).append('\t').append(count).append('\n');
    }

    private static String base64(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String unbase64(String value) {
        return new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }

    private void decodeLine(String line) {
        String[] parts = line.split("\t", -1);
        try {
            if (PACE_RECORD.equals(parts[0])) {
                if (parts.length == 3) pace.restore(parts[1], parts[2]);
                return;
            }
            if (LineContinuations.RECORD.equals(parts[0])) {
                if (parts.length == 5) lines.restore(parts[1], unbase64(parts[2]),
                        Integer.parseInt(parts[3]), Integer.parseInt(parts[4]));
                return;
            }
            if (parts.length != 4) return;
            String word = unbase64(parts[2]);
            int count = Integer.parseInt(parts[3]);
            if (SAVED_RECORD.equals(parts[0])) {
                if (parts[1].isEmpty() && count == 1) dictionary.add(word);
                return;
            }
            if (REJECTION_RECORD.equals(parts[0])) {
                rejections.restore(unbase64(parts[1]), word, count);
                return;
            }
            if (TYPO_RECORD.equals(parts[0])) {
                typos.restore(unbase64(parts[1]), word, count);
                return;
            }
            boolean training = TRAINING_RECORD.equals(parts[0]);
            String app = training ? "" : unbase64(parts[0]);
            String context = unbase64(parts[1]);
            if (training && !WordText.fold(word).equals(word)) return;
            if ((app.isEmpty() || validApp(app)) && WordText.learnable(word)
                    && validContext(context) && count > 0 && count <= LanguageModel.MAXIMUM_COUNT) {
                LanguageModel target = training ? imported : app.isEmpty() ? shared : modelFor(app);
                target.set(context, word, count);
            }
        } catch (IllegalArgumentException ignored) {
            // A damaged line should leave the rest of the local model usable.
        }
    }

    private static boolean validContext(String context) {
        if (LanguageModel.OPENING.equals(context)) return true;
        List<String> words = WordText.context(context);
        return context.equals(String.join(" ", words));
    }

    private static final class Candidate {
        final String word;
        int score;
        int sideBonus;
        int sharedFrequency;
        int appObservations;

        int sideScore() {
            return score + sideBonus;
        }

        int appCenterScore() {
            // Familiar vocabulary can travel between apps without taking over the default guess.
            if (appObservations >= MIN_APP_CENTER_OBSERVATIONS) return score;
            return score - sharedFrequency / WEAK_APP_SUPPORT_DISCOUNT;
        }

        boolean aheadOf(Candidate other, ToIntFunction<Candidate> rank) {
            if (other == null) return true;
            int difference = rank.applyAsInt(this) - rank.applyAsInt(other);
            return difference > 0 || (difference == 0 && word.compareTo(other.word) < 0);
        }

        Candidate(String word) {
            this.word = word;
        }
    }
}
