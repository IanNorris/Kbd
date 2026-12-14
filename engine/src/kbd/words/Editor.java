package kbd.words;

import java.text.BreakIterator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiConsumer;
import kbd.spatial.SpatialModel;

/** Per-editor prediction, correction and deletion state. */
public final class Editor {
    public static final int CONTEXT_LIMIT = 512;
    public static final long UNTIMED = -1L;
    private static final int SUGGESTION_SLOTS = 3;
    private static final int LEFT_SLOT = 0;
    private static final int CENTRE_SLOT = 1;
    private static final int RIGHT_SLOT = 2;
    private static final int[] SUGGESTION_RANK = {CENTRE_SLOT, LEFT_SLOT, RIGHT_SLOT};
    private static final String SPACE = " ";
    private static final char PERIOD = '.';
    private static final char OPEN_PARENTHESIS = '(';
    private final Predictor predictor;
    private final String appId;
    private final boolean literal;
    private final boolean learn;
    private final boolean personal;
    private final Set<String> dismissedCorrections = new HashSet<>();
    private final TouchWord touches = new TouchWord();
    private final BoundaryTouches boundaryTouches = new BoundaryTouches();
    private final WordPace pace = new WordPace();
    private boolean adaptivePace = true;
    private boolean autoCorrect = true;
    private boolean addressMode;
    private AddressBook addressBook;
    private int shiftedSegment = -1;
    private String expectedTail;
    private int ownedLength;
    private boolean pendingSpace;
    private boolean generatedSpace;
    private boolean literalWord;
    private Edit reverseLanguageEdit;
    private int reverseOwnedLength;
    private LineSession lines;
    private PredictionSample sample;
    private boolean restoreGeneratedSpace;
    private boolean restorePendingSpace;
    private String correctedPrefix;
    private Rejection undoRejection;
    private Rejection pendingRejection;
    private Edit pendingRejectionEdit;
    private Lesson lesson;
    private TypoEdits typoEdits;
    private final StringBuilder deleted = new StringBuilder();
    private boolean deletingWords;

    public Editor(Predictor predictor, String appId, boolean literal, boolean learn) {
        this(predictor, appId, literal, learn, learn);
    }

    /** A measurement session can use existing vocabulary without teaching the keyboard its test cases. */
    public static Editor withPersonalHistory(Predictor predictor, String appId) {
        return new Editor(predictor, appId, false, false, true);
    }

    private Editor(Predictor predictor, String appId, boolean literal, boolean learn, boolean personal) {
        this.personal = personal && !literal;
        this.predictor = predictor;
        this.appId = appId;
        this.literal = literal;
        this.learn = learn && !literal;
    }

    public void setAutoCorrect(boolean enabled) { autoCorrect = enabled; }

    public void setLearnTypos(boolean enabled) {
        if (!enabled || !learn) typoEdits = null;
        else if (typoEdits == null) typoEdits = new TypoEdits();
    }

    public void setPredictionObserver(BiConsumer<String, String> observer) {
        sample = learn && !addressMode && observer != null ? new PredictionSample(observer) : null;
    }

    public void setLearnLines(boolean enabled) {
        if (!enabled || !learn) lines = null;
        else if (lines == null) lines = new LineSession(predictor, appId);
    }

    public void finishLines() {
        if (lines != null) lines.finish();
    }

    public void setAdaptivePace(boolean enabled) {
        if (adaptivePace != enabled) interruptPace();
        adaptivePace = enabled;
    }

    public void interruptPace() {
        pace.clearWord();
        pace.discardPending();
    }

    private boolean usesPace() {
        return adaptivePace && personal && !addressMode && !literalWord;
    }

    public boolean literalWord() { return literalWord; }

    /** Types the current or next token verbatim until a separator or a context change. */
    public void setLiteralWord(boolean enabled) {
        if (literal || addressMode || literalWord == enabled) return;
        literalWord = enabled;
        if (lines != null) lines.reset();
        if (sample != null) sample.reset();
        clearTouches();
        clearTypoEdits();
        shiftedSegment = -1;
        // Stop offering an undo for the previous word and retain its pending separator.
        clearUndo();
        clearPendingFeedback();
    }

    public void setAddressMode(boolean enabled) {
        if (addressMode != enabled) {
            addressMode = enabled;
            reset();
        }
    }

    public void setAddressBook(AddressBook book) { addressBook = book; }

    /** A deliberate Shift can begin another word in the same identifier or address label. */
    public void shiftBoundary(String beforeCursor) {
        align(beforeCursor);
        boundaryTouches.clear();
        if (literal || literalWord || generatedSpace) return;
        int boundary = JoinedToken.shiftPosition(beforeCursor);
        if (boundary < 0) return;
        interruptPace();
        clearTypoEdits();
        shiftedSegment = boundary;
        pendingSpace = false;
        lesson = null;
        touches.clear();
        expectedTail = beforeCursor.substring(Math.max(0, beforeCursor.length() - CONTEXT_LIMIT));
    }

    public String[] suggestions(String beforeCursor) {
        if (literalWord) align(beforeCursor);
        if (!matches(beforeCursor)) boundaryTouches.clear();
        JoinedToken joined = joinedToken(beforeCursor);
        if (joined != null) return joined.options(predictor, appId, personal, addressBook).slots;
        Suggestions ordinary = offers(beforeCursor);
        BoundaryOffer boundary = boundaryOffer(beforeCursor);
        if (boundary == null) {
            LineSession.Offer next = lineOffer(beforeCursor);
            if (next != null) ordinary.slots[CENTRE_SLOT] = next.text;
            return ordinary.slots;
        }
        return new String[]{boundary.source, boundary.phrase,
                boundary.alternative(ordinary, WordText.prefix(beforeCursor))};
    }

    private LineSession.Offer lineOffer(String beforeCursor) {
        if (lines == null || literalWord || addressMode || !matches(beforeCursor)) return null;
        return lines.offer(beforeCursor, generatedSpace);
    }

    private JoinedToken joinedToken(String beforeCursor) {
        if (literal || literalWord) return null;
        if (personal && !addressMode) {
            String prefix = WordText.prefix(beforeCursor);
            if (WordText.ordinaryPrefix(beforeCursor, prefix)
                    && JoinedToken.start(beforeCursor) == beforeCursor.length() - prefix.length()
                    && predictor.hasSavedPrefix(prefix)) return null;
        }
        int boundary = matches(beforeCursor) ? shiftedSegment : -1;
        JoinedToken joined = JoinedToken.find(beforeCursor, addressMode, boundary, addressBook);
        // A familiar mixed-case name can occur in ordinary prose. Manual Shift still joins it.
        return joined != null && (boundary >= 0 || !joined.isKnownWord(predictor, personal)) ? joined : null;
    }

    private Suggestions offers(String beforeCursor) {
        if (literal || literalWord) {
            return new Suggestions(Spelling.NONE);
        }
        boolean atOffer = pendingSpace && matches(beforeCursor);
        String prefix = atOffer ? "" : WordText.prefix(beforeCursor);
        if (!WordText.ordinaryPrefix(beforeCursor, prefix)) {
            return new Suggestions(Spelling.NONE);
        }
        boolean dismissed = dismissedCorrections.contains(WordText.fold(prefix));
        if (!matches(beforeCursor)) touches.clear();
        return predictor.suggestions(appId, personal,
                beforeCursor.substring(0, beforeCursor.length() - prefix.length()), prefix, touches, dismissed);
    }

    private BoundaryOffer boundaryOffer(String beforeCursor) {
        if (literal || literalWord || addressMode || pendingSpace || !matches(beforeCursor)) return null;
        String source = boundaryTouches.source();
        if (source.isEmpty()) return null;
        int period = source.indexOf(PERIOD);
        if (period == source.length() - 1) return null;
        String dismissalKey = WordText.fold(source);
        if (dismissedCorrections.contains(dismissalKey)) return null;
        // A near-Space period may have inserted a gap that also belongs to the replacement.
        if (period >= 0 && !beforeCursor.endsWith(source)) {
            int gap = period + 1;
            source = source.substring(0, gap) + SPACE + source.substring(gap);
        }
        if (source.length() > ownedLength || !beforeCursor.endsWith(source)
                || !WordText.ordinaryPrefix(beforeCursor, source) || !boundaryTouches.aligned(source)) return null;
        int start = beforeCursor.length() - source.length();
        // An opening parenthesis attached to an identifier can be a function call.
        if (start > 1 && beforeCursor.charAt(start - 1) == OPEN_PARENTHESIS
                && Character.isJavaIdentifierPart(beforeCursor.codePointBefore(start - 1))) return null;
        String prior = beforeCursor.substring(0, start);
        String phrase = predictor.boundaryRepair(appId, personal, prior, source,
                boundaryTouches.spaceIndex(source), boundaryTouches.shiftEdge(source));
        return phrase.isEmpty() ? null : new BoundaryOffer(source, dismissalKey, phrase);
    }

    public Edit type(String beforeCursor, String text) {
        return type(beforeCursor, text, null, Float.NaN, Float.NaN);
    }

    public Edit type(String beforeCursor, String text, SpatialModel map, float x, float y) {
        return type(beforeCursor, text, map, x, y, false);
    }

    /** The host can report a separator already present to the right of the cursor. */
    public Edit type(String beforeCursor, String text, SpatialModel map, float x, float y,
                     boolean whitespaceAfter) {
        return type(beforeCursor, text, map, x, y, whitespaceAfter, UNTIMED);
    }

    /** Only physical letters carry a monotonic event time. A separator never contributes a gap. */
    public Edit type(String beforeCursor, String text, SpatialModel map, float x, float y,
                     boolean whitespaceAfter, long tapTimeMs) {
        align(beforeCursor);
        Edit edit = typeAligned(beforeCursor, text, map, x, y, whitespaceAfter, tapTimeMs);
        if (typoEdits != null && !literalWord && !addressMode && !text.isEmpty()) {
            typoEdits.type(beforeCursor, text, edit);
        }
        return edit;
    }

    private Edit typeAligned(String beforeCursor, String text, SpatialModel map, float x, float y,
                             boolean whitespaceAfter, long tapTimeMs) {
        if (text.isEmpty()) {
            return Edit.NONE;
        }
        boolean previousOffer = pendingSpace;
        boolean previousGeneratedSpace = generatedSpace;
        clearEditActions();
        confirmLesson();
        if (literal) {
            return apply(beforeCursor, new Edit(0, text), true);
        }
        if (literalWord) {
            return typeLiteralWord(beforeCursor, text, previousOffer, previousGeneratedSpace);
        }
        if (SPACE.equals(text)) {
            if (!previousOffer) {
                // An existing generated space now belongs to the user.
                Edit edit = previousGeneratedSpace ? Edit.NONE : endWord(beforeCursor);
                clearTouches();
                return edit;
            }
            boundaryTouches.clear();
        } else if (!addressMode) {
            boundaryTouches.append(text, map, x, y);
        }
        if (usesPace()) pace.tap(text, tapTimeMs);
        touches.append(text, map, x, y);
        if (isSpacingPunctuation(text)) {
            return typePunctuation(beforeCursor, text, previousGeneratedSpace, whitespaceAfter);
        }
        if (previousGeneratedSpace) {
            return typeAfterGeneratedSpace(beforeCursor, text);
        }
        if (previousOffer && Character.isLetterOrDigit(text.codePointAt(0))) {
            return apply(beforeCursor, new Edit(0, SPACE + text), true);
        }
        return apply(beforeCursor, new Edit(0, text), true);
    }

    private Edit typeLiteralWord(String beforeCursor, String text, boolean previousOffer,
                                 boolean previousGeneratedSpace) {
        if (text.codePoints().anyMatch(Editor::whitespace)) literalWord = false;
        if (previousGeneratedSpace && SPACE.equals(text)) return Edit.NONE;
        int remove = previousGeneratedSpace && Punctuation.startsNewline(text) ? SPACE.length() : 0;
        String gap = previousOffer && !whitespace(text.codePointAt(0)) ? SPACE : "";
        // Keep the protected text outside the owned suffix used for subsequent lessons.
        return apply(beforeCursor, new Edit(remove, gap + text), false);
    }

    private static boolean whitespace(int codePoint) {
        return Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint);
    }

    public static boolean isSpacingPunctuation(String text) {
        return Punctuation.spacesAfter(text);
    }

    private Edit typePunctuation(String beforeCursor, String text, boolean previousGeneratedSpace,
                                 boolean whitespaceAfter) {
        int remove = previousGeneratedSpace ? SPACE.length() : 0;
        String context = beforeCursor.substring(0, beforeCursor.length() - remove);
        generatedSpace = !whitespaceAfter && !addressMode && !Punctuation.insideAddress(context, text)
                && !JoinedToken.continuesAddressWithDot(context, text, addressBook);
        return apply(beforeCursor, new Edit(remove, generatedSpace ? text + SPACE : text), true);
    }

    private Edit typeAfterGeneratedSpace(String beforeCursor, String text) {
        String context = beforeCursor.substring(0, beforeCursor.length() - SPACE.length());
        if (Punctuation.closes(context, text)) {
            generatedSpace = true;
            return apply(beforeCursor, new Edit(SPACE.length(), text + SPACE), true);
        }
        // A digit can reveal a number only after the separator has been typed.
        int remove = Punctuation.startsNewline(text) || Punctuation.continuesNumber(context, text)
                ? SPACE.length() : 0;
        return apply(beforeCursor, new Edit(remove, text), true);
    }

    /** A final transcript is external text. It must not count as typed training data. */
    public Edit dictate(String beforeCursor, String transcript) {
        String words = transcript.trim();
        if (literal || words.isEmpty()) return Edit.NONE;
        reset();
        String gap = needsSeparator(beforeCursor, "") && Character.isLetterOrDigit(words.codePointAt(0))
                ? SPACE : "";
        pendingSpace = true;
        return apply(beforeCursor, new Edit(0, gap + words), false);
    }

    public Edit accept(String beforeCursor, int index) {
        align(beforeCursor);
        if (index < 0 || index >= SUGGESTION_SLOTS || literal || literalWord) {
            return Edit.NONE;
        }
        clearTypoEdits();
        JoinedToken joined = joinedToken(beforeCursor);
        if (joined != null) return acceptJoined(beforeCursor, index, joined);
        BoundaryOffer boundary = boundaryOffer(beforeCursor);
        if (boundary != null && index != RIGHT_SLOT) return acceptBoundary(beforeCursor, index, boundary);
        if (boundary == null && index == CENTRE_SLOT) {
            LineSession.Offer next = lineOffer(beforeCursor);
            if (next != null) return acceptLine(beforeCursor, next);
        }
        Suggestions offers = offers(beforeCursor);
        boolean previousOffer = pendingSpace;
        String prefix = previousOffer ? "" : WordText.prefix(beforeCursor);
        String choice = boundary == null ? offers.slots[index] : boundary.alternative(offers, prefix);
        if (choice.isEmpty()) return Edit.NONE;
        String prior = beforeCursor.substring(0, beforeCursor.length() - prefix.length());
        String separator = previousOffer || needsSeparator(prior, prefix) ? SPACE : "";
        clearEditActions();
        // Count only the prefix the user typed, regardless of how many words a tap inserts.
        int median = boundary == null ? wordMedian(beforeCursor, prefix) : WordPace.UNKNOWN;
        boolean acceptedRepair = !prefix.isEmpty() && offers.repair.offers(choice);
        if (acceptedRepair) {
            correctedPrefix = WordText.fold(prefix);
            undoRejection = rejection(beforeCursor, prefix, choice);
        }
        clearTouches();
        confirmLesson();
        stage(beforeCursor, prefix.length(), choice);
        // An exact tap still commits the word. Count keeping its spelling only if a repair was visible.
        String declinedRepair = prefix.equals(choice) ? visibleRepair(offers, choice) : "";
        boolean keptSpelling = !declinedRepair.isEmpty();
        Edit.Event event = acceptedRepair ? Edit.Event.TAPPED_REPAIR : Edit.Event.SUGGESTION;
        Edit edit = new Edit(prefix.length(), separator + choice, event, keptSpelling, index == CENTRE_SLOT);
        rememberRejection(edit, rejection(beforeCursor, prefix, declinedRepair));
        reverseLanguageEdit = new Edit(edit.insert.length(), prefix, Edit.Event.SUGGESTION_UNDO);
        reverseOwnedLength = ownedLength;
        pendingSpace = true;
        return commitWord(beforeCursor, edit, median);
    }

    private Edit acceptLine(String before, LineSession.Offer next) {
        boolean gap = generatedSpace;
        boolean pending = pendingSpace;
        clearEditActions();
        clearTouches();
        confirmLesson();
        reverseLanguageEdit = new Edit(next.text.length(), next.replaced, Edit.Event.SUGGESTION_UNDO);
        reverseOwnedLength = ownedLength;
        restoreGeneratedSpace = gap;
        restorePendingSpace = pending;
        pendingSpace = true;
        // Inserting a predicted line must not increase its own confidence.
        return apply(before, new Edit(next.replaced.length(), next.text, Edit.Event.SUGGESTION, false, true), false);
    }

    private static String visibleRepair(Suggestions offers, String original) {
        for (int slot : SUGGESTION_RANK) {
            String choice = offers.slots[slot];
            if (!choice.equals(original) && offers.repair.offers(choice)) return choice;
        }
        return "";
    }

    private Edit acceptBoundary(String beforeCursor, int index, BoundaryOffer offer) {
        clearEditActions();
        clearTouches();
        confirmLesson();
        boolean repaired = index == CENTRE_SLOT;
        String choice = repaired ? offer.phrase : offer.source;
        if (repaired) correctedPrefix = offer.dismissalKey;
        stage(beforeCursor, offer.source.length(), choice);
        Edit.Event event = repaired ? Edit.Event.TAPPED_REPAIR : Edit.Event.SUGGESTION;
        Edit edit = new Edit(offer.source.length(), choice, event, !repaired, repaired);
        reverseLanguageEdit = new Edit(choice.length(), offer.source, Edit.Event.SUGGESTION_UNDO);
        reverseOwnedLength = ownedLength;
        pendingSpace = true;
        return apply(beforeCursor, edit, true);
    }

    private Edit acceptJoined(String beforeCursor, int index, JoinedToken joined) {
        JoinedToken.Options offers = joined.options(predictor, appId, personal, addressBook);
        String choice = offers.slots[index];
        if (choice.isEmpty()) return Edit.NONE;
        clearEditActions();
        clearTouches();
        confirmLesson();
        int remove = offers.remove[index];
        String prefix = beforeCursor.substring(beforeCursor.length() - remove);
        reverseLanguageEdit = new Edit(choice.length(), prefix, Edit.Event.SUGGESTION_UNDO);
        reverseOwnedLength = ownedLength;
        return apply(beforeCursor, new Edit(remove, choice, Edit.Event.SUGGESTION, false,
                index == CENTRE_SLOT), true);
    }

    public Edit backspace(String beforeCursor) {
        clearTouches();
        align(beforeCursor);
        lesson = null;
        if (reverseLanguageEdit != null) {
            clearTypoEdits();
            Edit reverse = reverseLanguageEdit;
            Rejection rejected = undoRejection;
            if (correctedPrefix != null) {
                dismissedCorrections.add(correctedPrefix);
            }
            boolean gap = restoreGeneratedSpace;
            boolean pending = restorePendingSpace;
            clearEditActions();
            generatedSpace = gap;
            pendingSpace = pending;
            rememberRejection(reverse, rejected);
            Edit edit = apply(beforeCursor, reverse, true);
            ownedLength = reverseOwnedLength;
            return edit;
        }
        clearEditActions();
        if (beforeCursor.isEmpty()) {
            return Edit.NONE;
        }
        BreakIterator graphemes = BreakIterator.getCharacterInstance(Locale.ROOT);
        graphemes.setText(beforeCursor);
        int start = graphemes.preceding(beforeCursor.length());
        return delete(beforeCursor, Math.max(0, start), Edit.Event.BACKSPACE);
    }

    public Edit deleteWord(String beforeCursor) {
        clearTouches();
        align(beforeCursor);
        pendingSpace = false;
        generatedSpace = false;
        clearUndo();
        clearPendingFeedback();
        lesson = null;
        if (!deletingWords) {
            deleted.setLength(0);
            deletingWords = true;
        }
        int wordEnd = scanBackward(beforeCursor, beforeCursor.length(), false);
        return delete(beforeCursor, scanBackward(beforeCursor, wordEnd, true), Edit.Event.DELETE_WORD);
    }

    /** Ends a held Backspace gesture, keeping its deletion available for Redo. */
    public void finishDelete() {
        deletingWords = false;
    }

    public Edit redo(String beforeCursor) {
        clearTouches();
        align(beforeCursor);
        if (!canRedo()) {
            return Edit.NONE;
        }
        Edit edit = new Edit(0, deleted.toString(), Edit.Event.REDO);
        clearTypoEdits();
        clearEditActions();
        return apply(beforeCursor, edit, false);
    }

    public boolean canRedo() {
        return deleted.length() != 0;
    }

    public boolean willUndoCompletion() {
        return reverseLanguageEdit != null;
    }

    /** The host confirms the exact edit after both halves of its replacement succeed. */
    public void confirmEdit(Edit edit) {
        confirmEdit(edit, false);
    }

    public void confirmEdit(Edit edit, boolean physicalLetter) {
        if (sample != null && !literalWord && !addressMode && expectedTail != null) {
            sample.confirm(edit, physicalLetter, expectedTail, ownedLength);
        }
        if (lines != null) lines.confirm(edit, expectedTail, ownedLength);
        if (learn && usesPace()) pace.confirm(edit, predictor.pace());
        if (typoEdits != null) typoEdits.confirm(edit, predictor::observeTypo);
        if (pendingRejectionEdit != edit || pendingRejection == null) return;
        Rejection rejected = pendingRejection;
        clearPendingFeedback();
        predictor.reject(rejected.original, rejected.correction);
    }

    /** Forgets state whose cursor position may have changed outside this editor. */
    public void reset() {
        clearTouches();
        clearEditActions();
        clearTypoEdits();
        if (lines != null) lines.reset();
        if (sample != null) sample.reset();
        expectedTail = null;
        ownedLength = 0;
        shiftedSegment = -1;
        literalWord = false;
        lesson = null;
    }

    private int wordMedian(String beforeCursor, String prefix) {
        if (!usesPace() || prefix.length() > ownedLength || !WordText.ordinaryPrefix(beforeCursor, prefix)) {
            return WordPace.UNKNOWN;
        }
        return pace.median(prefix);
    }

    private Edit endWord(String beforeCursor) {
        if (joinedToken(beforeCursor) != null) return apply(beforeCursor, new Edit(0, SPACE), true);
        String prefix = WordText.prefix(beforeCursor);
        String folded = WordText.fold(prefix);
        // A capital inside a sentence often signals a name missing from the lexicon.
        boolean possibleName = !prefix.isEmpty() && Character.isUpperCase(prefix.codePointAt(0))
                && !WordText.sentenceStart(beforeCursor.substring(0, beforeCursor.length() - prefix.length()));
        boolean ordinary = WordText.ordinaryPrefix(beforeCursor, prefix);
        boolean eligible = autoCorrect && ordinary && !dismissedCorrections.contains(folded);
        // Space respects the visible winner when the centre suggests a tap-only repair.
        Spelling proposal = eligible && !prefix.isEmpty() && boundaryOffer(beforeCursor) == null
                ? offers(beforeCursor).repair : Spelling.NONE;
        int median = wordMedian(beforeCursor, prefix);
        if (!proposal.automatic || (possibleName && !proposal.word.startsWith("I'"))) {
            stage(beforeCursor, prefix.length(), prefix);
            Edit.Event event = ordinary && WordText.learnable(prefix) ? Edit.Event.WORD_COMMIT : Edit.Event.NONE;
            return commitWord(beforeCursor, new Edit(0, SPACE, event), median);
        }
        if (median != WordPace.UNKNOWN && predictor.pace().deliberate(median)) {
            return commitWord(beforeCursor, new Edit(0, SPACE, Edit.Event.PACE_PROTECTED), median);
        }
        String correction = WordText.matchCase(proposal.word, prefix, false);
        correctedPrefix = folded;
        stage(beforeCursor, prefix.length(), correction);
        // Preserve the edit's undo behavior even if case matching leaves the spelling unchanged.
        boolean changed = !correction.equals(prefix);
        if (changed) undoRejection = rejection(beforeCursor, prefix, correction);
        Edit edit = new Edit(prefix.length(), correction + SPACE,
                changed ? Edit.Event.AUTO_CORRECTION : Edit.Event.WORD_COMMIT);
        reverseLanguageEdit = new Edit(edit.insert.length(), prefix,
                changed ? Edit.Event.AUTO_OVERRIDE : Edit.Event.BACKSPACE);
        reverseOwnedLength = ownedLength;
        return commitWord(beforeCursor, edit, median);
    }

    private Edit commitWord(String beforeCursor, Edit edit, int median) {
        if (learn) pace.stage(edit, median);
        // A slower word might still be a typo. Exclude it from future training contexts.
        return apply(beforeCursor, edit, edit.event != Edit.Event.PACE_PROTECTED);
    }

    private Rejection rejection(String beforeCursor, String original, String correction) {
        if (!learn || !personal || addressMode || literalWord || original.isEmpty() || correction.isEmpty()
                || original.length() > ownedLength || !WordText.ordinaryPrefix(beforeCursor, original)) return null;
        return new Rejection(original, correction);
    }

    private void rememberRejection(Edit edit, Rejection rejection) {
        if (rejection == null) return;
        pendingRejectionEdit = edit;
        pendingRejection = rejection;
    }

    private Edit delete(String beforeCursor, int start, Edit.Event event) {
        if (start == beforeCursor.length()) {
            return Edit.NONE;
        }
        deleted.insert(0, beforeCursor.substring(start));
        Edit edit = new Edit(beforeCursor.length() - start, "", event);
        if (typoEdits != null && !literalWord && !addressMode) typoEdits.delete(beforeCursor, edit);
        return apply(beforeCursor, edit, false);
    }

    private void stage(String beforeCursor, int prefixLength, String text) {
        if (!learn || addressMode || prefixLength > ownedLength) {
            return;
        }
        String prior = beforeCursor.substring(0, beforeCursor.length() - prefixLength);
        String prefix = beforeCursor.substring(prior.length());
        if (!WordText.ordinaryPrefix(beforeCursor, prefix)) {
            return;
        }
        // Only teach the model from the suffix entered in this editing session.
        int ownedStart = beforeCursor.length() - ownedLength;
        lesson = new Lesson(WordText.context(prior.substring(ownedStart)), text);
    }

    private void confirmLesson() {
        if (lesson == null) {
            return;
        }
        for (String word : lesson.text.split(SPACE)) {
            if (!WordText.learnable(word)) {
                break;
            }
            predictor.learn(appId, lesson.context, word);
            lesson.context.add(WordText.fold(word));
            if (lesson.context.size() > WordText.CONTEXT_WORDS) {
                lesson.context.remove(0);
            }
        }
        lesson = null;
    }

    private void align(String beforeCursor) {
        if (!matches(beforeCursor)) {
            reset();
        }
        ownedLength = Math.min(ownedLength, beforeCursor.length());
    }

    private boolean matches(String beforeCursor) {
        return expectedTail == null || beforeCursor.endsWith(expectedTail);
    }

    /** Whether the host reports the tail from the last edit made by this editor. */
    public boolean followsEdit(String beforeCursor) {
        return expectedTail != null && matches(beforeCursor);
    }

    private Edit apply(String beforeCursor, Edit edit, boolean ownedInsert) {
        String edited = beforeCursor.substring(0, beforeCursor.length() - edit.remove) + edit.insert;
        if (shiftedSegment >= 0) {
            int tokenStart = JoinedToken.start(beforeCursor);
            if (tokenStart + shiftedSegment > beforeCursor.length() - edit.remove
                    || tokenStart != JoinedToken.start(edited)) {
                shiftedSegment = -1;
            }
        }
        ownedLength = ownedInsert ? Math.max(0, ownedLength - edit.remove) + edit.insert.length()
                : edit.insert.isEmpty() ? Math.max(0, ownedLength - edit.remove) : 0;
        ownedLength = Math.min(ownedLength, CONTEXT_LIMIT);
        if (lines != null && !addressMode) lines.stage(edit);
        expectedTail = edited.substring(Math.max(0, edited.length() - CONTEXT_LIMIT));
        return edit;
    }

    private void clearEditActions() {
        pendingSpace = false;
        generatedSpace = false;
        clearUndo();
        clearPendingFeedback();
        deletingWords = false;
        deleted.setLength(0);
    }

    private void clearUndo() {
        reverseLanguageEdit = null;
        restoreGeneratedSpace = false;
        restorePendingSpace = false;
        correctedPrefix = null;
        undoRejection = null;
    }

    private void clearPendingFeedback() {
        pace.discardPending();
        pendingRejectionEdit = null;
        pendingRejection = null;
    }

    private void clearTouches() {
        pace.clearWord();
        touches.clear();
        boundaryTouches.clear();
    }

    private void clearTypoEdits() {
        if (typoEdits != null) typoEdits.reset();
    }

    private static boolean needsSeparator(String before, String prefix) {
        if (!prefix.isEmpty() || before.isEmpty()) {
            return false;
        }
        int codePoint = before.codePointBefore(before.length());
        return !Character.isWhitespace(codePoint) && codePoint != '(' && codePoint != '“';
    }

    private static int scanBackward(String text, int end, boolean word) {
        int position = end;
        while (position > 0) {
            int codePoint = text.codePointBefore(position);
            if (WordText.wordCharacter(codePoint) != word) {
                break;
            }
            position -= Character.charCount(codePoint);
        }
        return position;
    }

    private static final class Rejection {
        final String original;
        final String correction;

        Rejection(String original, String correction) {
            this.original = original;
            this.correction = correction;
        }
    }

    private static final class Lesson {
        final List<String> context;
        final String text;

        Lesson(List<String> context, String text) {
            this.context = context;
            this.text = text;
        }
    }

    private static final class BoundaryOffer {
        final String source;
        final String dismissalKey;
        final String phrase;

        BoundaryOffer(String source, String dismissalKey, String phrase) {
            this.source = source;
            this.dismissalKey = dismissalKey;
            this.phrase = phrase;
        }

        String alternative(Suggestions ordinary, String prefix) {
            String exact = WordText.fold(prefix);
            String repaired = WordText.fold(phrase);
            for (int slot : SUGGESTION_RANK) {
                String choice = ordinary.slots[slot];
                String folded = WordText.fold(choice);
                if (!folded.isEmpty() && !folded.equals(exact) && !folded.equals(repaired)) return choice;
            }
            return "";
        }
    }
}
