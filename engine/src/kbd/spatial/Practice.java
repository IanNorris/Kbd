package kbd.spatial;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Guided touch practice followed by a replayable held-out evaluation. */
public final class Practice {
    private static final List<String> FOCUSED_TRAINING = Arrays.asList(
            "Fred and Dave found five gifts.",
            "Ask Faye if Dad can drive.",
            "Dad left a red folder by the desk.",
            "Have Jude find a big bag of figs.",
            "Tell Ava that Hugh fixed the dark gate.",
            "Jack gave Faye the gift today.",
            "Give David a fresh loaf of bread.",
            "Jill jogs by the farm just before dusk.");
    private static final List<String> FOCUSED_HELD_OUT = Arrays.asList(
            "Find a red gift for David.",
            "Ask Fred if Jude found the old jar.",
            "Faye gave Hugh the folded map.",
            "What time is it Mr. Wolf?");
    private static final Set<String> FOCUSED_KEYS = new HashSet<>(Arrays.asList(
            "Shift", "A", "D", "F", "G", "H", "J", "K", "R", "T", "Y", "U", "V", "B"));
    private static final List<String> FULL_TRAINING = appendFocus(FOCUSED_TRAINING,
            "Can Nina meet Tom at noon.",
            "Split the atom in two.",
            "Nina can nap on the train.",
            "Ask Tom to meet at noon.",
            "Pack my box with five dozen jugs.",
            "A quick fox jumps over the lazy dog.",
            "Meet at 10 and bring 23456789.",
            "An empty room can echo.",
            "Nina and Tom can plan a trip.",
            "Can Nina meet Tom at noon.",
            "Split the atom in two.",
            "Ask Tom to meet at noon.");
    private static final List<String> FULL_HELD_OUT = appendFocus(FOCUSED_HELD_OUT,
            "Nina can call Tom at nine.",
            "An owl can land on a branch.",
            "Ask Ava to bring ten maps.");
    private final List<String> training, heldOut;
    private final SpatialModel model, previousModel;
    private final List<Trial> evaluation = new ArrayList<>();
    private SpatialModel heldOutModel;
    private int index;
    private Trial current;

    public Practice() {
        this(FULL_TRAINING, FULL_HELD_OUT, null);
    }

    public static Practice refine(SpatialModel existing) {
        return new Practice(FOCUSED_TRAINING, FOCUSED_HELD_OUT, Objects.requireNonNull(existing).encode());
    }

    private Practice(List<String> training, List<String> heldOut, String existing) {
        this.training = training;
        this.heldOut = heldOut;
        model = SpatialModel.decode(existing);
        previousModel = existing == null ? null : SpatialModel.decode(existing);
        current = new Trial(prompt());
    }

    private static List<String> appendFocus(List<String> focus, String... prompts) {
        List<String> full = new ArrayList<>(Arrays.asList(prompts));
        full.addAll(focus);
        return full;
    }

    public Trial current() {
        return current;
    }

    public SpatialModel model() {
        return model;
    }

    /** A fresh copy of the model that started refinement, or null during full calibration. */
    public SpatialModel previousModel() {
        return previousModel == null ? null : SpatialModel.decode(previousModel.encode());
    }

    public int number() {
        return Math.min(index + 1, total());
    }

    public int total() {
        return training.size() + heldOut.size();
    }

    public boolean evaluating() {
        return index >= training.size() && !complete();
    }

    public boolean complete() {
        return index == total();
    }

    public void next() {
        if (complete()) {
            return;
        }
        if (evaluating()) {
            evaluation.add(Trial.decode(current.encode()));
        } else if (previousModel == null) {
            current.train(model);
        } else {
            current.train(model, FOCUSED_KEYS::contains);
        }
        index++;
        if (index == training.size()) {
            heldOutModel = SpatialModel.decode(model.encode());
        }
        current = complete() ? null : new Trial(prompt());
    }

    public void retry() {
        if (!complete()) {
            current = new Trial(prompt());
        }
    }

    private String prompt() {
        return evaluating() ? heldOut.get(index - training.size()) : training.get(index);
    }

    /** Each line is one completed held-out trial, suitable for Trial.decode. */
    public String replay() {
        StringBuilder replay = new StringBuilder();
        for (Trial trial : evaluation) {
            if (replay.length() != 0) {
                replay.append('\n');
            }
            replay.append(trial.encode());
        }
        return replay.toString();
    }

    public int stockErrors() {
        return errors(null);
    }

    public int trainedErrors() {
        return errors(heldOutModel);
    }

    /** On full calibration there is no previous model, so this returns the stock score. */
    public int previousErrors() {
        return errors(previousModel);
    }

    private int errors(SpatialModel recognition) {
        int errors = 0;
        for (Trial trial : evaluation) {
            errors += trial.errors(recognition);
        }
        return errors;
    }
}
