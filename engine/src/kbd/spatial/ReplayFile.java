package kbd.spatial;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Portable calibration file shared by the keyboard and the diagnostic CLI. */
public final class ReplayFile {
    private static final String HEADER = "kbd-replay-1\t";
    private final String encodedModel;
    private final List<String> encodedTrials;

    private ReplayFile(String encodedModel, List<String> encodedTrials) {
        this.encodedModel = encodedModel;
        this.encodedTrials = encodedTrials;
    }

    public static String encode(SpatialModel model, String replay) {
        String header = HEADER + Base64.getEncoder().encodeToString(
                model.encode().getBytes(StandardCharsets.UTF_8));
        return replay.isEmpty() ? header : header + '\n' + replay;
    }

    public static ReplayFile decode(String text) {
        String[] lines = text.split("\r?\n");
        if (lines.length == 0 || !lines[0].startsWith(HEADER)) {
            throw new IllegalArgumentException("Unknown replay file format");
        }
        String encodedModel = new String(
                Base64.getDecoder().decode(lines[0].substring(HEADER.length())),
                StandardCharsets.UTF_8);
        if (encodedModel.isEmpty()) {
            throw new IllegalArgumentException("Replay file has no model");
        }
        SpatialModel.decode(encodedModel);
        List<String> encodedTrials = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            Trial.decode(lines[i]);
            encodedTrials.add(lines[i]);
        }
        return new ReplayFile(encodedModel, encodedTrials);
    }

    public SpatialModel model() {
        return SpatialModel.decode(encodedModel);
    }

    public int trialCount() {
        return encodedTrials.size();
    }

    public Trial trialAt(int index) {
        return Trial.decode(encodedTrials.get(index));
    }
}
