package kbd.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import static android.view.ViewGroup.LayoutParams.*;

public final class Setup extends Activity {
    private static final int SAVE_DOCUMENT = 20;
    private static final String BINARY_TYPE = "application/octet-stream";
    private String pendingExport;
    private FrameLayout host;
    private Ui ui;
    private Profile profile;
    private boolean atHome;
    private Runnable pageBack;
    private BackupPage backup;
    private TextImportPage textImport;

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (Intent.ACTION_APPLICATION_PREFERENCES.equals(intent.getAction())) home();
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ui = new Ui(this);
        profile = new Profile(this);
        host = new FrameLayout(this);
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        host.setOnApplyWindowInsetsListener((view, insets) -> {
            // The IME's total height already includes the navigation area.
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        setContentView(host);
        if (profile.needsLayoutSetup()) layouts();
        else home();
    }

    void layouts() {
        profile.markLayoutVisited();
        new LayoutPage(this, profile).show();
    }

    void dictionary() {
        textImport = null;
        new DictionaryPage(this, profile).show();
    }

    void importText() {
        textImport = new TextImportPage(this, profile);
        textImport.show();
    }

    void backup() {
        backup = new BackupPage(this, profile);
        backup.show();
    }

    void exportTypingCounts(String contents) {
        requestExport("kbd-typing-stats.kbd", contents, BINARY_TYPE);
    }

    void exportDiagnostic(String contents) {
        requestExport("kbd-diagnostic.kbd", contents, BINARY_TYPE);
    }

    void exportTypos(String contents) {
        requestExport("kbd-typos.txt", contents, "text/plain");
    }

    private void requestExport(String filename, String contents, String type) {
        // A replay can include deleted text. Keep it out of Android's saved activity state.
        pendingExport = contents;
        Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(type)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_TITLE, filename);
        try {
            startActivityForResult(create, SAVE_DOCUMENT);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            pendingExport = null;
            Toast.makeText(this, "Could not open the file picker", Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (textImport != null && textImport.result(request, result, data)) return;
        if (request != SAVE_DOCUMENT) {
            if (backup != null) backup.result(request, result, data);
            else Toast.makeText(this, "File selection interrupted. Please try again.", Toast.LENGTH_SHORT).show();
            return;
        }
        String contents = pendingExport;
        pendingExport = null;
        if (result != RESULT_OK) return;
        if (data == null || data.getData() == null || contents == null) {
            Toast.makeText(this, "Export interrupted. No data was written.", Toast.LENGTH_SHORT).show();
            return;
        }
        new ReplayExport(this).write(data.getData(), contents);
    }

    void onPageBack(Runnable action) { pageBack = action; }

    void show(View page) {
        pendingExport = null;
        pageBack = null;
        atHome = false;
        host.removeAllViews();
        host.addView(page, MATCH_PARENT, MATCH_PARENT);
        host.requestApplyInsets();
    }

    String appVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException unavailable) {
            return "unknown";
        }
    }

    void enableKeyboard() {
        startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
    }

    void chooseKeyboard() {
        getSystemService(InputMethodManager.class).showInputMethodPicker();
    }

    @Override public void onBackPressed() {
        if (pageBack != null) pageBack.run();
        else if (atHome) super.onBackPressed();
        else home();
    }

    void home() {
        backup = null;
        textImport = null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        new SettingsHome(this, profile).show();
        atHome = true;
    }

    Switch setting(String name, boolean value, java.util.function.Consumer<Boolean> change) {
        Switch control = new Switch(this);
        control.setText(name);
        control.setTextSize(16);
        control.setMinHeight(ui.dp(48));
        control.setChecked(value);
        control.setOnCheckedChangeListener((v, selected) -> change.accept(selected));
        return control;
    }
}
