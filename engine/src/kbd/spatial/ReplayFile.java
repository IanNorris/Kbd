package kbd.spatial;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Portable calibration file shared by the keyboard and the diagnostic CLI. */
public final class ReplayFile {
    private static final String STANDARD_VERSION = "kbd-replay-1";
    private static final String REFINEMENT_VERSION = "kbd-replay-2";
    private final String encodedModel;
    private final String encodedPrevious;
    private final List<String> encodedTrials;

    private ReplayFile(String encodedModel, String encodedPrevious, List<String> encodedTrials) {
        this.encodedModel = encodedModel;
        this.encodedPrevious = encodedPrevious;
        this.encodedTrials = encodedTrials;
    }

    public static String encode(SpatialModel model, String replay) {
        return encode(model, replay, null);
    }

    public static String encode(SpatialModel model, String replay, SpatialModel previous) {
        String version = previous == null ? STANDARD_VERSION : REFINEMENT_VERSION;
        String header = version + '\t' + pack(model);
        if (previous != null) {
            header += '\t' + pack(previous);
        }
        return replay.isEmpty() ? header : header + '\n' + replay;
    }

    private static String pack(SpatialModel model) {
        return Base64.getEncoder().encodeToString(model.encode().getBytes(StandardCharsets.UTF_8));
    }

    public static ReplayFile decode(String text) {
        String[] lines = text.split("\r?\n");
        if (lines.length == 0) {
            throw new IllegalArgumentException("Unknown replay file format");
        }
        String[] header = lines[0].split("\t", -1);
        boolean standard = header.length == 2 && STANDARD_VERSION.equals(header[0]);
        boolean refinement = header.length == 3 && REFINEMENT_VERSION.equals(header[0]);
        if (!standard && !refinement) {
            throw new IllegalArgumentException("Unknown replay file format");
        }
        String encodedModel = unpack(header[1]);
        String encodedPrevious = refinement ? unpack(header[2]) : null;
        List<String> encodedTrials = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            Trial.decode(lines[i]);
            encodedTrials.add(lines[i]);
        }
        return new ReplayFile(encodedModel, encodedPrevious, encodedTrials);
    }

    private static String unpack(String field) {
        if (field.isEmpty()) {
            throw new IllegalArgumentException("Replay file has no model");
        }
        String encoded = new String(Base64.getDecoder().decode(field), StandardCharsets.UTF_8);
        SpatialModel.decode(encoded);
        return encoded;
    }

    public SpatialModel model() {
        return SpatialModel.decode(encodedModel);
    }

    /** Returns a fresh copy of the comparison model, if the export contains one. */
    public SpatialModel previousModel() {
        return encodedPrevious == null ? null : SpatialModel.decode(encodedPrevious);
    }

    public int trialCount() {
        return encodedTrials.size();
    }

    public Trial trialAt(int index) {
        return Trial.decode(encodedTrials.get(index));
    }
}
