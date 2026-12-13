package kbd.app;

import android.app.AlertDialog;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.util.function.Consumer;

final class BackupPassword {
    private BackupPassword() {}

    static void ask(Setup activity, boolean exporting, Consumer<char[]> submit) {
        Ui ui = new Ui(activity);
        LinearLayout fields = ui.stack();
        int inset = ui.dp(24);
        fields.setPadding(inset, 0, inset, 0);
        fields.setSaveFromParentEnabled(false);
        fields.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        fields.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
        EditText password = field(activity, "Backup password", exporting
            ? EditorInfo.IME_ACTION_NEXT : EditorInfo.IME_ACTION_DONE);
        ui.add(fields, password, 0);
        EditText confirmation = exporting
            ? field(activity, "Confirm backup password", EditorInfo.IME_ACTION_DONE) : null;
        if (confirmation != null) ui.add(fields, confirmation, 8);

        AlertDialog dialog = new AlertDialog.Builder(activity)
            .setTitle(exporting ? "Encrypt backup" : "Unlock backup")
            .setMessage("A forgotten backup password cannot be recovered.")
            .setView(fields)
            .setNegativeButton("Cancel", null)
            .setPositiveButton(exporting ? "Continue" : "Unlock", null)
            .create();
        Window window = dialog.getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
            | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.setOnDismissListener(ignored -> clear(password, confirmation));
        password.requestFocus();
        dialog.show();
        Runnable accept = () -> accept(dialog, password, confirmation, submit);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(ignored -> accept.run());
        EditText last = confirmation == null ? password : confirmation;
        last.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            accept.run();
            return true;
        });
    }

    private static EditText field(Setup activity, String hint, int action) {
        EditText field = new EditText(activity);
        field.setSingleLine();
        field.setHint(hint);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD
            | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImeOptions(action | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        field.setSaveEnabled(false);
        return field;
    }

    private static void accept(AlertDialog dialog, EditText password, EditText confirmation,
            Consumer<char[]> submit) {
        Editable text = password.getText();
        if (text.length() == 0) {
            password.setError("Enter a backup password");
            password.requestFocus();
            return;
        }
        if (confirmation != null && !TextUtils.equals(text, confirmation.getText())) {
            confirmation.setError("Passwords must match");
            confirmation.requestFocus();
            return;
        }
        // Copy directly from the editable buffer and transfer the array to the backup operation.
        char[] secret = new char[text.length()];
        text.getChars(0, text.length(), secret, 0);
        clear(password, confirmation);
        dialog.dismiss();
        submit.accept(secret);
    }

    private static void clear(EditText password, EditText confirmation) {
        password.setText(null);
        if (confirmation != null) confirmation.setText(null);
    }
}
