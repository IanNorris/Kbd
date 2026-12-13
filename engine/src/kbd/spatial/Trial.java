package kbd.spatial;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.function.Predicate;

/** A guided phrase and its raw touch history. Replay uses a frozen alignment. */
public final class Trial {
    private static final String VERSION = "trial-1";
    private static final double RETRY_MISS_WEIGHT = 0.30;
    private static final String SHIFT = "Shift";
    private static final String BACKSPACE = "Backspace";
    private static final String GAP = "Gap";
    static final String QUESTION_MARK = "?";
    private final String prompt;
    private final List<String> expected = new ArrayList<>();
    private final List<Integer> characterEnds = new ArrayList<>();
    private final List<Tap> taps = new ArrayList<>();
    private final List<Attempt> active = new ArrayList<>();
    private Tap possibleRetry;
    private boolean previousWasBackspace;
    private TrialAlignment alignment;

    public Trial(String prompt) {
        if (prompt == null) {
            throw new IllegalArgumentException("Missing prompt");
        }
        this.prompt = prompt;
        addExpectedActions();
    }

    private void addExpectedActions() {
        characterEnds.add(0);
        for (int i = 0; i < prompt.length(); i++) {
            char character = prompt.charAt(i);
            if (character >= 'A' && character <= 'Z') {
                addExpected(SHIFT, i);
                addExpected(String.valueOf(character), i + 1);
            } else if (character >= 'a' && character <= 'z') {
                addExpected(String.valueOf(Character.toUpperCase(character)), i + 1);
            } else if (character == ' ') {
                addExpected("Space", i + 1);
            } else if (character == '\n') {
                addExpected("Enter", i + 1);
            } else {
                String key = String.valueOf(character);
                if (KeyLayout.key(key) == null && !QUESTION_MARK.equals(key)) {
                    throw new IllegalArgumentException("Unsupported prompt character: " + character);
                }
                addExpected(key, i + 1);
            }
        }
    }

    private void addExpected(String action, int characterEnd) {
        expected.add(action);
        characterEnds.add(characterEnd);
    }

    public String prompt() {
        return prompt;
    }

    public void tap(String detectedKey, float x, float y) {
        tap(detectedKey, x, y, System.currentTimeMillis());
    }

    /** Event time is supplied by the recorder to preserve the device's time base. */
    public void tap(String detectedKey, float x, float y, long eventTimeMillis) {
        String key = detectedKey == null || detectedKey.isEmpty() ? GAP : detectedKey;
        if ((!GAP.equals(key) && !QUESTION_MARK.equals(key) && KeyLayout.key(key) == null)
                || !Float.isFinite(x) || !Float.isFinite(y)) {
            throw new IllegalArgumentException("Invalid trial tap");
        }
        Tap tap = new Tap(key, x, y, eventTimeMillis);
        taps.add(tap);
        alignment = null;
        if (BACKSPACE.equals(key)) {
            erase();
        } else {
            boolean isShift = SHIFT.equals(key);
            active.add(new Attempt(tap, isShift ? null : possibleRetry));
            if (!isShift) {
                possibleRetry = null;
            }
        }
        previousWasBackspace = BACKSPACE.equals(key);
    }

    private void erase() {
        if (active.isEmpty()) {
            possibleRetry = null;
            return;
        }
        Tap erased = active.remove(active.size() - 1).tap;
        if (SHIFT.equals(erased.key)) {
            possibleRetry = null;
            return;
        }
        if (!active.isEmpty() && SHIFT.equals(active.get(active.size() - 1).tap.key)) {
            active.remove(active.size() - 1);
        }
        // Multiple deletions can indicate a transposition or a wording change.
        possibleRetry = previousWasBackspace ? null : erased;
    }

    public int tapCount() {
        return taps.size();
    }

    public Tap tapAt(int index) {
        return taps.get(index);
    }

    List<Tap> retainedTaps() {
        List<Tap> retained = new ArrayList<>(active.size());
        for (Attempt attempt : active) {
            retained.add(attempt.tap);
        }
        return retained;
    }

    String[] intendedByRetainedTap() {
        String[] intended = new String[active.size()];
        int[] matches = alignment().matches();
        for (int action = 0; action < matches.length; action++) {
            if (matches[action] >= 0) {
                intended[matches[action]] = expected.get(action);
            }
        }
        return intended;
    }

    /** Index immediately after the last confidently aligned prompt character. */
    public int progress() {
        return characterEnds.get(alignment().progressActions());
    }

    private TrialAlignment alignment() {
        if (alignment == null) {
            alignment = new TrialAlignment(expected, active);
        }
        return alignment;
    }

    public void train(SpatialModel model) {
        train(model, key -> true);
    }

    void train(SpatialModel model, Predicate<String> eligible) {
        int[] matches = alignment().matches();
        for (int action = 0; action < matches.length; action++) {
            String key = expected.get(action);
            if (matches[action] < 0 || !eligible.test(key)) {
                continue;
            }
            Attempt attempt = active.get(matches[action]);
            Tap tap = attempt.tap;
            if (TrialAlignment.canLearn(tap, key)) {
                model.learn(key, tap.x, tap.y);
            }
            Tap miss = attempt.corrected;
            if (miss != null && key.equals(tap.key) && TrialAlignment.canLearn(miss, key)) {
                model.learn(key, miss.x, miss.y, RETRY_MISS_WEIGHT);
            }
        }
    }

    public int errors(SpatialModel model) {
        return evaluate(model).errors();
    }

    /** Scores uniquely aligned strikes and omissions with a fixed denominator across models. */
    public Evaluation evaluate(SpatialModel model) {
        int[] matches = alignment().matches();
        Evaluation result = new Evaluation();
        for (int action = 0; action < matches.length; action++) {
            String key = expected.get(action);
            result.intended.merge(key, 1, Integer::sum);
            int match = matches[action];
            if (match == TrialAlignment.OMITTED) {
                result.omitted.merge(key, 1, Integer::sum);
            } else if (match == TrialAlignment.AMBIGUOUS) {
                result.ambiguous++;
            } else {
                Attempt attempt = active.get(match);
                result.record(key, recognize(model, attempt.tap));
                Tap miss = attempt.corrected;
                if (miss != null && key.equals(attempt.tap.key) && TrialAlignment.canLearn(miss, key)) {
                    result.correctedAttempts++;
                    if (!key.equals(recognize(model, miss))) {
                        result.correctedMisses++;
                    }
                }
            }
        }
        result.insertions = alignment().insertions();
        return result;
    }

    static String recognize(SpatialModel model, Tap tap) {
        if (QUESTION_MARK.equals(tap.key)) {
            return QUESTION_MARK;
        }
        String actual = model == null
                ? SpatialModel.baseline(tap.x, tap.y)
                : model.predict(tap.x, tap.y);
        return actual == null ? GAP : actual;
    }

    public String encode() {
        StringBuilder text = new StringBuilder(VERSION).append('\t');
        text.append(Base64.getEncoder().encodeToString(prompt.getBytes(StandardCharsets.UTF_8)));
        for (Tap tap : taps) {
            text.append('\t').append(tap.key)
                    .append(',').append(tap.x)
                    .append(',').append(tap.y)
                    .append(',').append(tap.timeMillis);
        }
        return text.toString();
    }

    public static Trial decode(String encoded) {
        if (encoded == null) {
            throw new IllegalArgumentException("Missing trial");
        }
        String[] records = encoded.split("\t", -1);
        if (records.length < 2 || !VERSION.equals(records[0])) {
            throw new IllegalArgumentException("Unknown trial format");
        }
        Trial trial = new Trial(new String(Base64.getDecoder().decode(records[1]), StandardCharsets.UTF_8));
        for (int i = 2; i < records.length; i++) {
            String[] fields = records[i].split(",");
            if (fields.length != 4) {
                throw new IllegalArgumentException("Invalid trial record");
            }
            trial.tap(fields[0], Float.parseFloat(fields[1]), Float.parseFloat(fields[2]),
                    Long.parseLong(fields[3]));
        }
        return trial;
    }

    public static final class Tap {
        public final String key;
        public final float x;
        public final float y;
        public final long timeMillis;

        private Tap(String key, float x, float y, long timeMillis) {
            this.key = key;
            this.x = x;
            this.y = y;
            this.timeMillis = timeMillis;
        }
    }

    static final class Attempt {
        final Tap tap;
        final Tap corrected;

        Attempt(Tap tap, Tap corrected) {
            this.tap = tap;
            this.corrected = corrected;
        }
    }
}
