package kbd.words;

import java.text.BreakIterator;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import kbd.spatial.SpatialModel;

/** Per-editor prediction, correction and deletion state. */
public final class Editor {
    public static final int CONTEXT_LIMIT = 512;
    private static final int SUGGESTION_SLOTS = 3;
    private static final int CENTRE_SLOT = 1;
    private static final String SPACE = " ";
    private final Predictor predictor;
    private final String appId;
    private final boolean literal;
    private final boolean learn;
    private final boolean personal;
    private final Set<String> dismissedCorrections = new HashSet<>();
    private final TouchWord touches = new TouchWord();
    private boolean autoCorrect = true;
    private boolean addressMode;
    private AddressBook addressBook;
    private int shiftedSegment = -1;
    private String expectedTail;
    private int ownedLength;
    private boolean pendingSpace;
    private boolean generatedSpace;
    private Edit reverseLanguageEdit;
    private int reverseOwnedLength;
    private String correctedPrefix;
    private Lesson lesson;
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
        if (literal || generatedSpace) return;
        int boundary = JoinedToken.shiftPosition(beforeCursor);
        if (boundary < 0) return;
        shiftedSegment = boundary;
        pendingSpace = false;
        lesson = null;
        touches.clear();
        expectedTail = beforeCursor.substring(Math.max(0, beforeCursor.length() - CONTEXT_LIMIT));
    }

    public String[] suggestions(String beforeCursor) {
        JoinedToken joined = joinedToken(beforeCursor);
        if (joined != null) return joined.options(predictor, appId, personal, addressBook).slots;
        return offers(beforeCursor).slots;
    }

    private JoinedToken joinedToken(String beforeCursor) {
        if (literal) return null;
        int boundary = matches(beforeCursor) ? shiftedSegment : -1;
        JoinedToken joined = JoinedToken.find(beforeCursor, addressMode, boundary, addressBook);
        // A familiar mixed-case name can occur in ordinary prose. Manual Shift still joins it.
        return joined != null && (boundary >= 0 || !joined.isKnownWord(predictor, personal)) ? joined : null;
    }

    private Suggestions offers(String beforeCursor) {
        if (literal) {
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

    public Edit type(String beforeCursor, String text) {
        return type(beforeCursor, text, null, Float.NaN, Float.NaN);
    }

    public Edit type(String beforeCursor, String text, SpatialModel map, float x, float y) {
        return type(beforeCursor, text, map, x, y, false);
    }

    /** The host can report a separator already present to the right of the cursor. */
    public Edit type(String beforeCursor, String text, SpatialModel map, float x, float y,
                     boolean whitespaceAfter) {
        align(beforeCursor);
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
        if (SPACE.equals(text) && !previousOffer) {
            if (previousGeneratedSpace) {
                // The existing space now belongs to the user and cannot be moved automatically.
                return Edit.NONE;
            }
            Edit edit = endWord(beforeCursor);
            touches.clear();
            return edit;
        }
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
        if (index < 0 || index >= SUGGESTION_SLOTS || literal) {
            return Edit.NONE;
        }
        JoinedToken joined = joinedToken(beforeCursor);
        if (joined != null) return acceptJoined(beforeCursor, index, joined);
        Suggestions offers = offers(beforeCursor);
        String choice = offers.slots[index];
        if (choice.isEmpty()) {
            return Edit.NONE;
        }
        boolean previousOffer = pendingSpace;
        String prefix = previousOffer ? "" : WordText.prefix(beforeCursor);
        String prior = beforeCursor.substring(0, beforeCursor.length() - prefix.length());
        String separator = previousOffer || needsSeparator(prior, prefix) ? SPACE : "";
        clearEditActions();
        boolean acceptedRepair = !prefix.isEmpty() && offers.repair.offers(choice);
        if (acceptedRepair) {
            correctedPrefix = WordText.fold(prefix);
        }
        touches.clear();
        confirmLesson();
        stage(beforeCursor, prefix.length(), choice);
        // An exact tap still commits the word. Count keeping its spelling only if a repair was visible.
        boolean keptSpelling = prefix.equals(choice) && Arrays.stream(offers.slots)
                .anyMatch(slot -> !slot.equals(choice) && offers.repair.offers(slot));
        Edit.Event event = acceptedRepair ? Edit.Event.TAPPED_REPAIR : Edit.Event.SUGGESTION;
        Edit edit = new Edit(prefix.length(), separator + choice, event, keptSpelling, index == CENTRE_SLOT);
        reverseLanguageEdit = new Edit(edit.insert.length(), prefix, Edit.Event.SUGGESTION_UNDO);
        reverseOwnedLength = ownedLength;
        pendingSpace = true;
        return apply(beforeCursor, edit, true);
    }

    private Edit acceptJoined(String beforeCursor, int index, JoinedToken joined) {
        JoinedToken.Options offers = joined.options(predictor, appId, personal, addressBook);
        String choice = offers.slots[index];
        if (choice.isEmpty()) return Edit.NONE;
        clearEditActions();
        touches.clear();
        confirmLesson();
        int remove = offers.remove[index];
        String prefix = beforeCursor.substring(beforeCursor.length() - remove);
        reverseLanguageEdit = new Edit(choice.length(), prefix, Edit.Event.SUGGESTION_UNDO);
        reverseOwnedLength = ownedLength;
        return apply(beforeCursor, new Edit(remove, choice, Edit.Event.SUGGESTION, false,
                index == CENTRE_SLOT), true);
    }

    public Edit backspace(String beforeCursor) {
        touches.clear();
        align(beforeCursor);
        lesson = null;
        if (reverseLanguageEdit != null) {
            Edit reverse = reverseLanguageEdit;
            if (correctedPrefix != null) {
                dismissedCorrections.add(correctedPrefix);
            }
            clearEditActions();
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
        touches.clear();
        align(beforeCursor);
        pendingSpace = false;
        generatedSpace = false;
        reverseLanguageEdit = null;
        correctedPrefix = null;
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
        touches.clear();
        align(beforeCursor);
        if (!canRedo()) {
            return Edit.NONE;
        }
        Edit edit = new Edit(0, deleted.toString(), Edit.Event.REDO);
        clearEditActions();
        return apply(beforeCursor, edit, false);
    }

    public boolean canRedo() {
        return deleted.length() != 0;
    }

    public boolean willUndoCompletion() {
        return reverseLanguageEdit != null;
    }

    /** Forgets state whose cursor position may have changed outside this editor. */
    public void reset() {
        touches.clear();
        clearEditActions();
        expectedTail = null;
        ownedLength = 0;
        shiftedSegment = -1;
        lesson = null;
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
        // A separate Space lookup must never silently commit a losing repair.
        Spelling proposal = eligible && !prefix.isEmpty() ? offers(beforeCursor).repair : Spelling.NONE;
        if (!proposal.automatic || (possibleName && !proposal.word.startsWith("I'"))) {
            stage(beforeCursor, prefix.length(), prefix);
            Edit.Event event = ordinary && WordText.learnable(prefix) ? Edit.Event.WORD_COMMIT : Edit.Event.NONE;
            return apply(beforeCursor, new Edit(0, SPACE, event), true);
        }
        String correction = WordText.matchCase(proposal.word, prefix, false);
        correctedPrefix = folded;
        stage(beforeCursor, prefix.length(), correction);
        // Preserve the edit's undo behavior even if case matching leaves the spelling unchanged.
        boolean changed = !correction.equals(prefix);
        Edit edit = new Edit(prefix.length(), correction + SPACE,
                changed ? Edit.Event.AUTO_CORRECTION : Edit.Event.WORD_COMMIT);
        reverseLanguageEdit = new Edit(edit.insert.length(), prefix,
                changed ? Edit.Event.AUTO_OVERRIDE : Edit.Event.BACKSPACE);
        reverseOwnedLength = ownedLength;
        return apply(beforeCursor, edit, true);
    }

    private Edit delete(String beforeCursor, int start, Edit.Event event) {
        if (start == beforeCursor.length()) {
            return Edit.NONE;
        }
        deleted.insert(0, beforeCursor.substring(start));
        return apply(beforeCursor, new Edit(beforeCursor.length() - start, "", event), false);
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
        expectedTail = edited.substring(Math.max(0, edited.length() - CONTEXT_LIMIT));
        return edit;
    }

    private void clearEditActions() {
        pendingSpace = false;
        generatedSpace = false;
        reverseLanguageEdit = null;
        correctedPrefix = null;
        deletingWords = false;
        deleted.setLength(0);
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

    private static final class Lesson {
        final List<String> context;
        final String text;

        Lesson(List<String> context, String text) {
            this.context = context;
            this.text = text;
        }
    }
}
