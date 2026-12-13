package kbd.app;

import android.app.AlertDialog;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import kbd.keys.HoldDelay;

final class HoldTimingDialog {
    private static final int TOUCH_HEIGHT_DP = 48;
    private static final int CONTENT_INSET_DP = 24;
    private static final int FINE_STEP_MS = 1;
    private static final long NO_TOUCH = -1;
    private static final String TEST_HINT = "Touch and release the test key to measure your press.";

    private final Setup activity;
    private final Profile profile;
    private final Ui ui;
    private int draftMs;
    private TextView value;
    private SeekBar slider;
    private Button less;
    private Button more;
    private TextView testResult;
    private int testThresholdMs;
    private long testDurationMs = NO_TOUCH;

    HoldTimingDialog(Setup activity, Profile profile) {
        this.activity = activity;
        this.profile = profile;
        ui = new Ui(activity);
    }

    void show() {
        LinearLayout body = ui.stack();
        int inset = ui.dp(CONTENT_INSET_DP);
        body.setPadding(inset, ui.dp(8), inset, ui.dp(12));

        value = ui.label("", 18, Ui.MINT);
        // The slider exposes the current delay and whether it follows Android.
        value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        ui.add(body, value, 0);
        slider = new SeekBar(activity);
        slider.setMin(HoldDelay.MIN_MS);
        slider.setMax(HoldDelay.MAX_MS);
        slider.setMinimumHeight(ui.dp(TOUCH_HEIGHT_DP));
        slider.setContentDescription("Adjust long-press delay");
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) select(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        ui.add(body, slider, 2);

        less = button("−1 ms", () -> step(-FINE_STEP_MS));
        less.setContentDescription("Decrease delay by one millisecond");
        more = button("+1 ms", () -> step(FINE_STEP_MS));
        more.setContentDescription("Increase delay by one millisecond");
        addPair(body, less, more);
        Button quick = button("Quick · " + milliseconds(HoldDelay.QUICK_PRESET_MS),
            () -> select(HoldDelay.QUICK_PRESET_MS));
        Button reset = button("Android default", () -> select(HoldDelay.DEVICE_DEFAULT_MS));
        addPair(body, quick, reset);

        Button testKey = button("Test key", this::showTestResult);
        testKey.setOnTouchListener(this::measurePress);
        testResult = ui.label(TEST_HINT, 14, Ui.MUTED);
        testResult.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(body, testKey, 16);
        ui.add(body, testResult, 6);

        select(profile.holdDelayMs());
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        new AlertDialog.Builder(activity)
            .setTitle("Long-press delay")
            .setView(scroll)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", (dialog, which) -> profile.setHoldDelayMs(draftMs))
            .show();
    }

    private Button button(String text, Runnable action) {
        Button button = ui.button(text, false, action);
        button.setMinimumHeight(ui.dp(TOUCH_HEIGHT_DP));
        return button;
    }

    private void addPair(LinearLayout body, Button left, Button right) {
        LinearLayout row = ui.line();
        ui.equal(row, left);
        ui.equal(row, right);
        ui.add(body, row, 6);
    }

    private void step(int deltaMs) {
        select(Math.min(HoldDelay.MAX_MS, Math.max(HoldDelay.MIN_MS, effectiveMs() + deltaMs)));
    }

    private int effectiveMs() {
        return HoldDelay.effectiveMs(draftMs, ViewConfiguration.getLongPressTimeout());
    }

    private void select(int ms) {
        draftMs = ms;
        int effectiveMs = effectiveMs();
        String description = milliseconds(effectiveMs);
        if (ms == HoldDelay.DEVICE_DEFAULT_MS) description = "Android default · " + description;
        value.setText(description);
        slider.setProgress(effectiveMs);
        slider.setStateDescription(description);
        setStepState(less, effectiveMs > HoldDelay.MIN_MS, description);
        setStepState(more, effectiveMs < HoldDelay.MAX_MS, description);
    }

    private static void setStepState(Button button, boolean enabled, String description) {
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.45f);
        button.setStateDescription(description);
    }

    private boolean measurePress(View key, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                testThresholdMs = effectiveMs();
                key.setPressed(true);
                break;
            case MotionEvent.ACTION_UP:
                if (key.isPressed() && (event.getFlags() & MotionEvent.FLAG_CANCELED) == 0) {
                    // Use input timestamps so delayed delivery does not lengthen the measured press.
                    testDurationMs = event.getEventTime() - event.getDownTime();
                    key.performClick();
                    testDurationMs = NO_TOUCH;
                }
                key.setPressed(false);
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_POINTER_DOWN:
                key.setPressed(false);
                break;
            default:
                break;
        }
        return true;
    }

    private void showTestResult() {
        if (testDurationMs == NO_TOUCH) {
            testResult.setText(TEST_HINT);
            return;
        }
        String outcome = testDurationMs >= testThresholdMs ? "Hold" : "Tap";
        testResult.setText("Last press · " + milliseconds(testDurationMs) + " · " + outcome);
    }

    private static String milliseconds(long ms) {
        return ms + " ms";
    }
}
