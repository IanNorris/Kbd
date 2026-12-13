package kbd.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.text.DateFormat;
import java.util.Date;
import static android.view.ViewGroup.LayoutParams.*;

public final class Setup extends Activity {
    private static final int SAVE_REPLAY = 20;
    private static final String EXPORT_INDEX = "export-index";
    private int exportIndex;
    private FrameLayout host;
    private Ui ui;
    private Profile profile;
    private boolean atHome;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ui = new Ui(this);
        profile = new Profile(this);
        if (saved != null) exportIndex = saved.getInt(EXPORT_INDEX);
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
        home();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(EXPORT_INDEX, exportIndex);
    }

    void exportReplay() {
        exportIndex = profile.current();
        Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/octet-stream")
            .addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_TITLE, "kbd-validation-" + exportIndex + ".kbd");
        startActivityForResult(create, SAVE_REPLAY);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == SAVE_REPLAY && result == RESULT_OK && data != null && data.getData() != null) {
            new ReplayExport(this).write(data.getData(), profile.export(exportIndex));
        }
    }

    void show(View page) {
        atHome = false;
        host.removeAllViews();
        host.addView(page, MATCH_PARENT, MATCH_PARENT);
        host.requestApplyInsets();
    }

    void enableKeyboard() {
        startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
    }

    void chooseKeyboard() {
        getSystemService(InputMethodManager.class).showInputMethodPicker();
    }

    @Override public void onBackPressed() {
        if (atHome) super.onBackPressed();
        else home();
    }

    void home() {
        LinearLayout body = ui.stack();
        int inset = ui.dp(22);
        body.setPadding(inset, inset, inset, inset);
        ui.add(body, ui.label("K B D    /    01", 13, Ui.MINT), 4);
        ui.add(body, ui.label("Your keyboard", 32, Ui.TEXT), 10);
        ui.add(body, ui.label("Fit the keys to your grip, then type a few phrases to teach Kbd where your thumbs land.", 16, Ui.MUTED), 6);
        ui.add(body, ui.button("Start calibration", true, () -> new Anchors(this).start()), 22);
        ui.add(body, ui.button("Adjust height and bottom gap", false, () -> new Geometry(this).manual()), 8);
        ui.add(body, ui.button("Practise at current height", false,
            () -> new Guided(this, profile.row(), profile.gap()).start()), 8);
        ui.add(body, ui.button("Try keyboard", false, () -> new LiveTyping(this).start()), 8);
        addVersions(body);
        ui.add(body, setting("Show touch boundaries", profile.diagnostic(), profile::setDiagnostic), 10);
        ui.add(body, setting("Incognito · pause word learning", profile.incognito(), profile::setIncognito), 0);
        ui.add(body, ui.label("Android keyboard", 20, Ui.TEXT), 18);
        ui.add(body, ui.label("Select Kbd for guided practice and testing. You can preview the keys before enabling Kbd.", 14, Ui.MUTED), 6);
        ui.add(body, ui.button("1   Enable Kbd in Android", false, this::enableKeyboard), 14);
        ui.add(body, ui.button("2   Choose keyboard", false, this::chooseKeyboard), 8);
        ui.add(body, ui.button("Preview without enabling", false, () -> new Sandbox(this).start()), 8);
        ui.add(body, ui.label("Hold Space and drag to move the cursor. Flick the dot down for a comma or up for an apostrophe. Hold ?123 for emoji.", 14, Ui.MUTED), 18);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        show(scroll);
        atHome = true;
    }

    private Switch setting(String name, boolean value, java.util.function.Consumer<Boolean> change) {
        Switch control = new Switch(this);
        control.setText(name);
        control.setTextSize(16);
        control.setMinHeight(ui.dp(48));
        control.setChecked(value);
        control.setOnCheckedChangeListener((v, selected) -> change.accept(selected));
        return control;
    }

    private void addVersions(LinearLayout body) {
        int current = profile.current();
        String title = current == 0 ? "Original layout" : "Layout " + current + "   ·   "
            + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(profile.date()));
        ui.add(body, ui.label(title, 18, Ui.TEXT), 24);
        ui.add(body, ui.label(profile.row() + " dp rows   /   " + profile.gap() + " dp gap   /   "
            + profile.model().samples() + " samples", 14, Ui.MUTED), 4);
        if (profile.count() == 0) return;
        LinearLayout nav = ui.line();
        ui.equal(nav, step("Previous", current - 1));
        ui.equal(nav, step("Next", current + 1));
        ui.add(body, nav, 10);
        if (!profile.replay().isEmpty()) {
            ui.add(body, ui.button("Replay validation", false, () -> new Results(this).saved()), 8);
        }
    }

    private Button step(String title, int index) {
        Button button = ui.button(title, false, () -> { profile.select(index); home(); });
        boolean enabled = index >= 0 && index <= profile.count();
        button.setEnabled(enabled);
        if (!enabled) button.setAlpha(0.4f);
        return button;
    }
}
