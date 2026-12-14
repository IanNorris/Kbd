package kbd.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;
import java.text.NumberFormat;
import java.util.function.Predicate;
import kbd.words.Predictor;
import kbd.words.TextTraining;
import static android.view.WindowManager.LayoutParams.FLAG_SECURE;

final class TextImportPage {
    static final int OPEN_TEXT = 41;
    private static final String WORKER_NAME = "kbd-text-import";
    private final Setup activity;
    private final Profile profile;
    private final Ui ui;
    private TextView status;
    private TextView summary;
    private Button pick, remove, apply, cancel;
    private Mode mode = Mode.LOADING;
    private boolean installed;
    private Thread reader;
    private TextTraining pending;

    private enum Mode { LOADING, READY, PICKING, READING, SAVING }

    TextImportPage(Setup activity, Profile profile) {
        this.activity = activity;
        this.profile = profile;
        ui = new Ui(activity);
    }

    void show() {
        activity.getWindow().addFlags(FLAG_SECURE);
        LinearLayout body = ui.stack();
        int pad = ui.dp(22);
        body.setPadding(pad, pad, pad, pad);
        body.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
        action(body, "Back to dictionary", false, this::leave, 0);
        TextView title = ui.label("Import training text", 28, Ui.TEXT);
        title.setAccessibilityHeading(true);
        ui.add(body, title, 18);
        ui.add(body, ui.label("Choose a UTF-8 text file with one message per line. Adjacent lines can continue each other. Leave a blank line to start fresh. Use text you wrote. The file can be up to "
            + TextTraining.MAX_FILE_MIB + " MiB and contain up to " + number(TextTraining.MAX_WORDS) + " usable words.", 15, Ui.MUTED), 6);
        ui.add(body, ui.label("Kbd reads the file on this device and saves only word and phrase counts if you apply. Suggestions and training backups can reveal words and phrases from the file.",
            15, Ui.MUTED), 8);
        ui.add(body, ui.label("Kbd skips lines that look like they contain links, email addresses, passwords or long numbers. Check the file for anything you want to exclude.",
            15, Ui.MUTED), 8);
        pick = action(body, "Choose text file", true, this::pick, 14);
        remove = action(body, "Remove imported training", false, this::confirmRemove, 8);
        status = ui.label("Checking saved training…", 15, Ui.MINT);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(body, status, 10);
        summary = ui.label("", 15, Ui.TEXT);
        ui.add(body, summary, 8);
        apply = action(body, "Apply training", true, this::apply, 12);
        cancel = action(body, "Cancel import", false, this::cancel, 8);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        activity.show(scroll);
        activity.onPageBack(this::leave);
        render();
        new Thread(() -> {
            try {
                boolean found = Predictor.decode(profile.language()).hasTraining();
                finish(() -> {
                    installed = found;
                    ready(found ? "Imported training is saved." : "");
                });
            } catch (RuntimeException failure) {
                finish(() -> ready("Could not check saved training."));
            }
        }, WORKER_NAME).start();
    }

    boolean result(int request, int result, Intent data) {
        if (request != OPEN_TEXT) return false;
        if (mode != Mode.PICKING || !active()) return true;
        Uri uri = data == null ? null : data.getData();
        if (result == Activity.RESULT_OK && uri != null && ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) {
            read(uri);
        } else {
            ready(result == Activity.RESULT_OK ? "Could not open the selected file." : "File selection cancelled.");
        }
        return true;
    }

    private void pick() {
        if (mode != Mode.READY || pending != null) return;
        mode = Mode.PICKING;
        status.setText("");
        render();
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .setType("text/plain")
            .addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_LOCAL_ONLY, true);
        try {
            activity.startActivityForResult(intent, OPEN_TEXT);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            ready("Could not open the file picker.");
        }
    }

    private void read(Uri uri) {
        mode = Mode.READING;
        status.setText("Reading the file…");
        render();
        reader = new Thread(() -> {
            Thread worker = Thread.currentThread();
            TextTraining training = null;
            String message;
            try {
                training = readFile(uri);
                message = "Review before applying";
            } catch (TextTraining.NoWords empty) {
                message = empty.getMessage() + " " + number(empty.lineCount()) + " lines read, "
                    + number(empty.skippedLineCount()) + " skipped and " + number(empty.blankLineCount()) + " blank.";
            } catch (TextTraining.InvalidText | TextTraining.LimitExceeded rejected) {
                message = rejected.getMessage();
            } catch (IOException | RuntimeException failure) {
                message = "Could not read the selected file.";
            }
            TextTraining preview = training;
            String result = message;
            finish(() -> {
                if (reader != worker) return;
                reader = null;
                pending = preview;
                ready(result);
            });
        }, WORKER_NAME);
        reader.start();
    }

    private TextTraining readFile(Uri uri) throws IOException {
        try (InputStream stream = activity.getContentResolver().openInputStream(uri)) {
            if (stream == null) throw new IOException();
            return TextTraining.read(stream);
        }
    }

    private void leave() {
        if (mode == Mode.SAVING) return;
        discard();
        activity.dictionary();
    }

    private void cancel() {
        discard();
        ready("Import cancelled.");
    }

    private void discard() {
        pending = null;
        if (reader != null) {
            reader.interrupt();
            reader = null;
        }
    }

    private void apply() {
        if (mode != Mode.READY || pending == null) return;
        TextTraining training = pending;
        change(model -> {
            model.replaceTraining(training);
            return true;
        }, "Imported training applied.", "Could not save the import.");
    }

    private void confirmRemove() {
        if (mode != Mode.READY || !installed) return;
        AlertDialog dialog = new AlertDialog.Builder(activity)
            .setTitle("Remove imported training?")
            .setMessage("Kbd will remove the vocabulary and phrase counts from your text import.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Remove", (ignored, which) -> change(model -> {
                model.clearTraining();
                return true;
            }, "Imported training removed.", "Could not remove imported training."))
            .create();
        dialog.getWindow().addFlags(FLAG_SECURE);
        dialog.show();
    }

    private void change(Predicate<Predictor> edit, String success, String failure) {
        mode = Mode.SAVING;
        status.setText("Saving training…");
        render();
        new Thread(() -> {
            try {
                boolean found = profile.editDictionary(edit).hasTraining();
                finish(() -> {
                    installed = found;
                    pending = null;
                    ready(success);
                });
            } catch (RuntimeException unavailable) {
                finish(() -> ready(failure));
            }
        }, WORKER_NAME).start();
    }

    private boolean active() {
        return status != null && status.isAttachedToWindow() && !activity.isFinishing() && !activity.isDestroyed();
    }

    private void finish(Runnable update) {
        activity.runOnUiThread(() -> {
            if (active()) update.run();
        });
    }

    private void ready(String message) {
        mode = Mode.READY;
        status.setText(message);
        render();
    }

    private void render() {
        boolean ready = mode == Mode.READY;
        visible(pick, ready && pending == null);
        visible(remove, ready && pending == null && installed);
        visible(summary, ready && pending != null);
        visible(apply, ready && pending != null);
        visible(cancel, mode == Mode.READING || (ready && pending != null));
        apply.setText(installed ? "Replace imported training" : "Apply training");
        summary.setText(pending == null ? "" : describe(pending));
    }

    private static String describe(TextTraining training) {
        return number(training.messageCount()) + " message lines used, " + number(training.skippedLineCount())
            + " skipped and " + number(training.blankLineCount()) + " blank\n"
            + number(training.wordCount()) + " word observations\n"
            + number(training.vocabularyCount()) + " retained words and " + number(training.transitionCount())
            + " word combinations and openings\n"
            + "Applying replaces any earlier text import.";
    }

    private Button action(LinearLayout body, String title, boolean primary, Runnable onClick, int top) {
        Button button = ui.button(title, primary, onClick);
        button.setMinHeight(ui.dp(48));
        ui.add(body, button, top);
        return button;
    }

    private static String number(int value) { return NumberFormat.getIntegerInstance().format(value); }
    private static void visible(View view, boolean show) { view.setVisibility(show ? View.VISIBLE : View.GONE); }
}
