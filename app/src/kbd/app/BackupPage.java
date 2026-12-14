package kbd.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Map;
import kbd.backup.BackupFile;
import static android.view.WindowManager.LayoutParams.FLAG_SECURE;

final class BackupPage {
    private static final int CREATE = 31, OPEN = 32;
    private static final String FILE_TYPE = "application/octet-stream";
    private static final String TRAINING = "Training · layouts, vocabulary and history";
    private final Setup activity;
    private final Ui ui;
    private final BackupStore store;
    private TextView status;
    private boolean busy;
    private byte[] pending;

    BackupPage(Setup activity, Profile profile) {
        this.activity = activity;
        ui = new Ui(activity);
        store = new BackupStore(profile);
    }

    void show() {
        activity.getWindow().addFlags(FLAG_SECURE);
        LinearLayout body = ui.stack();
        int pad = ui.dp(22);
        body.setPadding(pad, pad, pad, pad);
        ui.add(body, ui.button("Back to settings", false, this::leave), 0);
        ui.add(body, ui.label("Backup and restore", 28, Ui.TEXT), 18);
        ui.add(body, ui.label("Save a copy", 19, Ui.MINT), 20);
        CheckBox settings = choice(body, "Keyboard settings");
        CheckBox training = choice(body, TRAINING);
        ui.add(body, ui.label("Training includes dated layouts, learned touch maps, personal and app-specific predictions, imported word counts and phrases, personal typo pairs, learned line continuations, email addresses, domains and emoji favourites. Test recordings and validation replays stay separate.", 15, Ui.MUTED), 4);
        CheckBox protect = choice(body, "Protect with a password");
        ui.add(body, ui.label("Without a password, anyone with the file can read your data.", 15, Ui.MUTED), 4);
        ui.add(body, ui.button("Export backup", true, () -> {
            if (!busy) export(settings.isChecked(), training.isChecked(), protect.isChecked());
        }), 12);
        ui.add(body, ui.label("Restore a copy", 19, Ui.MINT), 26);
        ui.add(body, ui.label("Choose a Kbd backup to inspect. You can select what to replace before restoring.", 15, Ui.MUTED), 6);
        ui.add(body, ui.button("Open backup", false, () -> {
            if (!busy) pick(OPEN);
        }), 12);
        status = ui.label("", 16, Ui.MINT);
        status.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(body, status, 16);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        activity.show(scroll);
        activity.onPageBack(this::leave);
    }

    private CheckBox choice(LinearLayout parent, String title) {
        CheckBox box = new CheckBox(activity);
        box.setText(title);
        box.setTextSize(16);
        box.setMinHeight(ui.dp(48));
        box.setChecked(true);
        ui.add(parent, box, 4);
        return box;
    }

    private void leave() {
        if (!busy) activity.home();
    }

    private void export(boolean settings, boolean training, boolean protect) {
        if (!settings && !training) {
            message("Select settings, training or both.");
        } else if (protect) {
            BackupPassword.ask(activity, true, password -> prepare(settings, training, password));
        } else {
            new AlertDialog.Builder(activity).setTitle("Save an unencrypted backup?")
                .setMessage("Anyone who gets the file will be able to read the selected data.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save unencrypted", (d, w) -> prepare(settings, training, new char[0])).show();
        }
    }

    private void prepare(boolean settings, boolean training, char[] password) {
        work("Preparing backup…", "Could not prepare this profile.", () -> {
            byte[] bytes;
            try {
                bytes = BackupFile.encode(store.snapshot(settings, training), password);
            } finally {
                Arrays.fill(password, '\0');
            }
            return () -> {
                pending = bytes;
                pick(CREATE);
            };
        });
    }

    private void pick(int request) {
        Intent intent = request == CREATE
            ? new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(FILE_TYPE)
                .putExtra(Intent.EXTRA_TITLE, "Kbd-backup.kbd")
            : new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*");
        try {
            activity.startActivityForResult(intent.addCategory(Intent.CATEGORY_OPENABLE), request);
        } catch (ActivityNotFoundException | SecurityException e) {
            pending = null;
            message("Could not open the file picker.");
        }
    }

    void result(int request, int result, Intent data) {
        if (request != CREATE && request != OPEN) return;
        byte[] bytes = pending;
        pending = null;
        if (result != Activity.RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (request == OPEN) read(uri);
        else if (bytes != null) write(uri, bytes);
        else message("Export interrupted. Please try again.");
    }

    private void write(Uri uri, byte[] bytes) {
        work("Saving backup…", "Could not save the backup. Try another folder.", () -> {
            try (OutputStream out = activity.getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new IOException();
                out.write(bytes);
            }
            return () -> message("Backup saved");
        });
    }

    private void read(Uri uri) {
        work("Reading backup…", "Could not read a supported Kbd backup.", () -> {
            byte[] bytes;
            try (InputStream in = activity.getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IOException();
                bytes = BackupFile.read(in);
            }
            boolean locked = BackupFile.encrypted(bytes);
            return () -> {
                if (locked) BackupPassword.ask(activity, false, password -> inspect(bytes, password));
                else inspect(bytes, new char[0]);
            };
        });
    }

    private void inspect(byte[] bytes, char[] password) {
        String error = password.length == 0 ? "Invalid backup." : "Wrong password or damaged backup.";
        work("Checking backup…", error, () -> {
            try {
                Map<String, Object> data = BackupFile.decode(bytes, password);
                BackupData.validate(data);
                return () -> review(data);
            } finally {
                Arrays.fill(password, '\0');
            }
        });
    }

    private void review(Map<String, Object> data) {
        LinearLayout fields = ui.stack();
        int pad = ui.dp(20);
        fields.setPadding(pad, 0, pad, 0);
        CheckBox settings = data.containsKey(BackupData.INCOGNITO) ? choice(fields, "Keyboard settings") : null;
        CheckBox training = data.containsKey(BackupData.COUNT) ? choice(fields, TRAINING) : null;
        if (training != null) {
            ui.add(fields, ui.label("Saved layouts in file · " + data.get(BackupData.COUNT)
                + "\nReplacing training also removes the validation replays linked to your current layouts.",
                15, Ui.MUTED), 4);
        }
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Replace selected data?")
            .setMessage("This overwrites the selected data on this device. Save a backup first if you want to keep it.")
            .setView(fields).setNegativeButton("Cancel", null).setPositiveButton("Replace", null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            boolean preferences = settings != null && settings.isChecked();
            boolean history = training != null && training.isChecked();
            if (!preferences && !history) {
                Toast.makeText(activity, "Choose something to restore", Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            work("Restoring…", "Could not restore the backup.", () -> {
                store.restore(BackupData.select(data, preferences, history));
                return () -> {
                    activity.home();
                    Toast.makeText(activity, "Backup restored", Toast.LENGTH_SHORT).show();
                };
            });
        });
    }

    private interface Task { Runnable run() throws IOException; }

    private void work(String label, String error, Task task) {
        busy = true;
        status.setText(label);
        new Thread(() -> {
            try {
                finish(task.run());
            } catch (IOException | RuntimeException failure) {
                finish(() -> message(error));
            }
        }, "kbd-backup").start();
    }

    private void finish(Runnable action) {
        activity.runOnUiThread(() -> {
            if (activity.isDestroyed() || activity.isFinishing() || !status.isAttachedToWindow()) return;
            busy = false;
            status.setText("");
            action.run();
        });
    }

    private void message(String text) {
        status.setText(text);
        Toast.makeText(activity, text, Toast.LENGTH_SHORT).show();
    }
}
