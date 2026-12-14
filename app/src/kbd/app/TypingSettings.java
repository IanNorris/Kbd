package kbd.app;

import android.app.AlertDialog;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

final class TypingSettings {
    private static final int PAGE_INSET_DP = 22;
    private final Setup activity;
    private final Profile profile;
    private final Ui ui;
    private boolean clearingLines;

    TypingSettings(Setup activity, Profile profile) {
        this.activity = activity;
        this.profile = profile;
        ui = new Ui(activity);
    }

    void show() {
        LinearLayout body = ui.stack();
        int inset = ui.dp(PAGE_INSET_DP);
        body.setPadding(inset, inset, inset, inset);
        ui.add(body, ui.button("Back to settings", false, activity::home), 0);
        TextView title = ui.label("Typing and prediction", 28, Ui.TEXT);
        title.setAccessibilityHeading(true);
        ui.add(body, title, 18);
        ui.add(body, activity.setting("Auto-correct on Space", profile.autoCorrect(), profile::setAutoCorrect), 0);
        ui.add(body, ui.label("For corrections, the middle shows the suggestion and the left keeps your spelling. Backspace undoes a correction.", 14, Ui.MUTED), 2);
        ui.add(body, activity.setting("Adapt to typing speed", profile.adaptivePace(), profile::setAdaptivePace), 0);
        ui.add(body, ui.button("Typing speed", false, () -> new PaceDialog(activity, profile).show()), 2);
        ui.add(body, activity.setting("Learn line continuations", profile.learnLines(), profile::setLearnLines), 0);
        ui.add(body, ui.label("Type the same two lines three times in one app. Kbd can then offer"
            + " “↵ Ava” as soon as you type “Cheers,”. Kbd saves short next lines on this device from"
            + " the first example. Training backups can include them.",
            14, Ui.MUTED), 2);
        ui.add(body, ui.button("Clear learned lines", false, this::confirmClearLearnedLines), 8);
        ui.add(body, activity.setting("Remember domains and email addresses", profile.rememberAddresses(),
            profile::setRememberAddresses), 0);
        ui.add(body, ui.label("After two uses Kbd can suggest addresses on this device. Incognito pauses this history.", 14, Ui.MUTED), 2);
        ui.add(body, ui.button("Forget saved addresses", false, this::forgetAddresses), 8);
        ui.add(body, ui.label("Shortcuts", 18, Ui.MINT), 20);
        ui.add(body, ui.label("Hold Space and drag to move the cursor. Flick the dot down for a comma, up for an apostrophe, right for ? or left for !. Tap ?123 twice for emoji. Hold it for settings.", 15, Ui.MUTED), 6);
        ScrollView page = new ScrollView(activity);
        page.addView(body);
        activity.show(page);
    }

    private void confirmClearLearnedLines() {
        if (clearingLines) return;
        new AlertDialog.Builder(activity)
            .setTitle("Clear learned lines?")
            .setMessage("Kbd will remove its saved line continuations from this device.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear", (dialog, which) -> clearLearnedLines())
            .show();
    }

    private void clearLearnedLines() {
        clearingLines = true;
        new Thread(() -> {
            String message;
            try {
                profile.editDictionary(model -> {
                    model.clearLineContinuations();
                    return true;
                });
                message = "Learned lines cleared";
            } catch (RuntimeException unavailable) {
                message = "Could not clear learned lines";
            }
            String result = message;
            activity.runOnUiThread(() -> {
                clearingLines = false;
                if (!activity.isFinishing() && !activity.isDestroyed()) Toast.makeText(activity, result, Toast.LENGTH_SHORT).show();
            });
        }, "kbd-clear-lines").start();
    }

    private void forgetAddresses() {
        new AlertDialog.Builder(activity)
            .setTitle("Forget saved addresses?")
            .setMessage("This clears the domains and email addresses Kbd has learned.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Forget", (dialog, which) -> {
                profile.saveAddressHistory("");
                Toast.makeText(activity, "Saved addresses cleared", Toast.LENGTH_SHORT).show();
            }).show();
    }
}
