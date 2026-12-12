package kbd.app;

import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.widget.*;
import java.util.*;
import kbd.spatial.AnchorFit;
import static android.view.ViewGroup.LayoutParams.*;

final class Anchors {
    private static final int ROUNDS = 3;
    private static final String[] LANDMARKS = {"T", "P", "A", "Shift", "Enter", "Space", "Space"};
    private final Setup activity;
    private final Ui ui;
    private final AnchorFit fit = new AnchorFit();
    private final List<String> prompts = new ArrayList<>();
    private TextView progress;
    private TextView target;
    private int index;

    Anchors(Setup activity) {
        this.activity = activity;
        ui = new Ui(activity);
        for (int round = 0; round < ROUNDS; round++) {
            List<String> keys = new ArrayList<>(Arrays.asList(LANDMARKS));
            Collections.shuffle(keys);
            prompts.addAll(keys);
        }
    }

    void start() {
        LinearLayout page = ui.stack();
        int pad = ui.dp(18);
        page.setPadding(pad, pad, pad, 0);
        LinearLayout controls = ui.line();
        progress = ui.label("", 14, Ui.MINT);
        ui.equal(controls, progress);
        ui.equal(controls, ui.button("Skip to preview", false, () -> new Geometry(activity).preview(null)));
        ui.add(page, controls, 0);
        TextView guide = ui.label("Hold your phone naturally. Tap where you expect this key. Use either thumb for Space.", 17, Ui.MUTED);
        guide.setGravity(Gravity.CENTER);
        ui.add(page, guide, 12);
        target = ui.label("", 40, Ui.TEXT);
        target.setGravity(Gravity.CENTER);
        ui.add(page, target, 4);
        page.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_UP && index < prompts.size()) {
                fit.add(prompts.get(index++), v.getHeight() - event.getY());
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (index == prompts.size()) new Geometry(activity).preview(fit);
                else refresh();
            }
            return true;
        });
        refresh();
        activity.show(page);
    }

    private void refresh() {
        progress.setText("Grip   ·   " + (index + 1) + " / " + prompts.size());
        target.setText(prompts.get(index));
    }
}
