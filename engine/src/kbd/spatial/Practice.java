package kbd.spatial;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Guided touch practice followed by a replayable held-out evaluation. */
public final class Practice {
    private static final List<String> TRAINING = Arrays.asList(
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
    private static final List<String> HELD_OUT = Arrays.asList(
            "Nina can call Tom at nine.",
            "An owl can land on a branch.",
            "Ask Ava to bring ten maps.");
    private final SpatialModel model = new SpatialModel();
    private final List<Trial> evaluation = new ArrayList<>();
    private SpatialModel heldOutModel;
    private int index;
    private Trial current = new Trial(TRAINING.get(0));

    public Trial current() {
        return current;
    }

    public SpatialModel model() {
        return model;
    }

    public int number() {
        return Math.min(index + 1, total());
    }

    public int total() {
        return TRAINING.size() + HELD_OUT.size();
    }

    public boolean evaluating() {
        return index >= TRAINING.size() && !complete();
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
        } else {
            current.train(model);
        }
        index++;
        if (index == TRAINING.size()) {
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
        return evaluating() ? HELD_OUT.get(index - TRAINING.size()) : TRAINING.get(index);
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

    private int errors(SpatialModel recognition) {
        int errors = 0;
        for (Trial trial : evaluation) {
            errors += trial.errors(recognition);
        }
        return errors;
    }
}
