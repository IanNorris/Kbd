package kbd.app;

import android.app.AlertDialog;
import android.view.View;
import android.widget.Button;
import kbd.words.Predictor;

/** Reads the saved pace only when the user opens its details. */
final class PaceDialog {
    private static final String DESCRIPTION = "After learning from " + Predictor.PACE_WARMUP_WORDS
        + " ordinary words you type, Kbd keeps unusually slow words as typed when you press Space."
        + " You can still tap the middle suggestion to correct them.";
    private final Setup activity;
    private final Profile profile;
    private AlertDialog dialog;
    private Button reset;

    PaceDialog(Setup activity, Profile profile) {
        this.activity = activity;
        this.profile = profile;
    }

    void show() {
        dialog = new AlertDialog.Builder(activity)
            .setTitle("Typing speed")
            .setMessage(DESCRIPTION)
            .setNeutralButton("Reset typing speed", null)
            .setPositiveButton("Done", null)
            .show();
        View message = dialog.findViewById(android.R.id.message);
        if (message != null) message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        reset = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
        reset.setOnClickListener(button -> confirmReset());
        update(false);
    }

    private void confirmReset() {
        new AlertDialog.Builder(activity)
            .setTitle("Reset your learned typing speed?")
            .setMessage("Kbd will relearn your usual speed from the next " + Predictor.PACE_WARMUP_WORDS
                + " ordinary words you type with pace learning active.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Reset", (confirmation, which) -> update(true))
            .show();
    }

    private void update(boolean clear) {
        showStatus(clear ? "Resetting typing speed…" : "Loading typing speed…", false);
        // The predictor contains the full dictionary. Decode it off the UI thread, even for reads.
        new Thread(() -> {
            try {
                Predictor model = clear ? profile.editDictionary(latest -> {
                    latest.resetPace();
                    return true;
                }) : Predictor.decode(profile.language());
                int count = model.paceSamples();
                int gap = model.typicalGapMs();
                String status = gap > 0 ? "Usual time between letters · " + gap + " ms"
                    : "Learning progress · " + count + " of " + Predictor.PACE_WARMUP_WORDS + " words";
                activity.runOnUiThread(() -> showStatus(status, count > 0));
            } catch (RuntimeException unavailable) {
                String message = clear ? "Could not reset typing speed." : "Could not load typing speed.";
                activity.runOnUiThread(() -> showStatus(message, clear));
            }
        }, "kbd-typing-speed").start();
    }

    private void showStatus(String status, boolean canReset) {
        if (!dialog.isShowing() || activity.isFinishing() || activity.isDestroyed()) return;
        String paused = !profile.adaptivePace() ? "\nTyping speed adaptation is off."
            : profile.incognito() ? "\nIncognito pauses typing speed adaptation." : "";
        dialog.setMessage(DESCRIPTION + "\n\n" + status + paused);
        reset.setEnabled(canReset);
    }
}
