package kbd.words;

import java.util.concurrent.CancellationException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Measures exact offers using the existing prediction models. */
public final class PredictionComparison {
    public static final int MAX_TYPED = 3;
    private static final int CENTRE_SLOT = 1;
    private static final int NO_OFFER = -1;
    private static final Pattern WORD = Pattern.compile(
            "(?<![\\p{L}\\p{N}_'’@./-])[a-zA-Z]+(?:['’][a-zA-Z]+)*(?![\\p{L}\\p{N}_'’@/-]|\\.\\w)");

    private PredictionComparison() {}

    /** Compares an eligible word on a private predictor snapshot using editors that never learn. */
    public static PredictionTotals word(Predictor snapshot, String appId, String beforeWord, String target) {
        checkCancelled();
        if (target == null || target.isEmpty() || target.length() > WordLexicon.MAX_WORD_LENGTH) return null;
        String context = beforeWord.substring(Math.max(0, beforeWord.length() - Editor.CONTEXT_LIMIT));
        String message = context + target;
        int start = context.length();
        Matcher matcher = wordMatcher(message).region(start, message.length()).useTransparentBounds(true);
        if (!matcher.matches()) return null;
        String normalizedTarget = matcher.group();
        Offer stock = firstOffer(new Editor(snapshot, appId, false, false), message, normalizedTarget, start);
        Offer personal = firstOffer(Editor.withPersonalHistory(snapshot, appId), message, normalizedTarget, start);
        checkCancelled();
        int stockCentre = stock.centre == NO_OFFER ? 0 : 1;
        int personalCentre = personal.centre == NO_OFFER ? 0 : 1;
        return new PredictionTotals(1, stockCentre, stock.any == NO_OFFER ? 0 : 1,
                personalCentre, personal.any == NO_OFFER ? 0 : 1,
                Math.max(0, personalCentre - stockCentre), Math.max(0, stockCentre - personalCentre));
    }

    /** Cumulative exact offers, counting each word once per measure. */
    public static final class Counts {
        public final int centre;
        public final int any;

        private Counts(int centre, int any) {
            this.centre = centre;
            this.any = any;
        }
    }

    /** Streaming tally for reporting all typing depths and the words longer than three letters. */
    public static final class Tally {
        private final Editor editor;
        private final Distribution all = new Distribution();
        private final Distribution longer = new Distribution();

        public Tally(Predictor predictor, String appId, boolean personal) {
            editor = personal ? Editor.withPersonalHistory(predictor, appId)
                    : new Editor(predictor, appId, false, false);
        }

        public void observeLine(String message) {
            checkCancelled();
            Matcher matcher = wordMatcher(message);
            while (matcher.find()) {
                checkCancelled();
                int length = matcher.end() - matcher.start();
                if (length > WordLexicon.MAX_WORD_LENGTH) continue;
                Offer offer = firstOffer(editor, message, matcher.group(), matcher.start());
                all.record(offer);
                if (length > MAX_TYPED) longer.record(offer);
            }
            checkCancelled();
        }

        public void add(Tally other) {
            all.add(other.all);
            longer.add(other.longer);
        }

        public int words(boolean longerOnly) {
            return (longerOnly ? longer : all).words;
        }

        /** Returns cumulative offers up to the given number of typed characters (0 through 3). */
        public Counts countsBy(int typed, boolean longerOnly) {
            return (longerOnly ? longer : all).countsBy(typed);
        }
    }

    private static Offer firstOffer(Editor editor, String message, String target, int start) {
        int firstAny = NO_OFFER;
        // A full word in the strip does not count as a prediction.
        for (int typed = 0; typed <= MAX_TYPED && typed < target.length(); typed++) {
            checkCancelled();
            int end = start + typed;
            String before = message.substring(Math.max(0, end - Editor.CONTEXT_LIMIT), end);
            String[] slots = editor.suggestions(before);
            if (firstAny == NO_OFFER) {
                for (String slot : slots) {
                    if (target.equalsIgnoreCase(slot)) {
                        firstAny = typed;
                        break;
                    }
                }
            }
            if (target.equalsIgnoreCase(slots[CENTRE_SLOT])) return new Offer(typed, firstAny);
        }
        return new Offer(NO_OFFER, firstAny);
    }

    private static Matcher wordMatcher(String message) {
        // Match normalized apostrophes but give the editor the original text seen by the keyboard.
        return WORD.matcher(message.replace('’', '\''));
    }

    private static void checkCancelled() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
    }

    private static final class Offer {
        final int centre;
        final int any;

        Offer(int centre, int any) {
            this.centre = centre;
            this.any = any;
        }
    }

    private static final class Distribution {
        int words;
        final int[] centre = new int[MAX_TYPED + 1];
        final int[] any = new int[MAX_TYPED + 1];

        void record(Offer offer) {
            words++;
            if (offer.centre != NO_OFFER) centre[offer.centre]++;
            if (offer.any != NO_OFFER) any[offer.any]++;
        }

        void add(Distribution other) {
            words += other.words;
            for (int i = 0; i <= MAX_TYPED; i++) {
                centre[i] += other.centre[i];
                any[i] += other.any[i];
            }
        }

        Counts countsBy(int typed) {
            int centreTotal = 0;
            int anyTotal = 0;
            for (int i = 0; i <= typed; i++) {
                centreTotal += centre[i];
                anyTotal += any[i];
            }
            return new Counts(centreTotal, anyTotal);
        }
    }
}
