package kbd.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.ActivityNotFoundException;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.text.DateFormat;
import java.util.Date;
import kbd.keys.ClassicMelodies;
import kbd.keys.ToneVolume;
import static android.view.ViewGroup.LayoutParams.*;

public final class Setup extends Activity {
    private static final int VOLUME_TOUCH_HEIGHT_DP = 48;
    private static final int SAVE_REPLAY = 20;
    private static final String PENDING_EXPORT = "pending-export";
    private static final float DISABLED_ALPHA = 0.45f;
    private String pendingExport;
    private boolean privateExport;
    private FrameLayout host;
    private Ui ui;
    private Profile profile;
    private boolean atHome;
    private boolean clearingLines;
    private Runnable pageBack;
    private VoiceSettings voiceSettings;
    private BackupPage backup;
    private TextImportPage textImport;

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (Intent.ACTION_APPLICATION_PREFERENCES.equals(intent.getAction())) home();
    }

    @Override protected void onResume() {
        super.onResume();
        if (atHome && voiceSettings != null) voiceSettings.refresh();
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ui = new Ui(this);
        profile = new Profile(this);
        if (saved != null) pendingExport = saved.getString(PENDING_EXPORT);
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
        if (!privateExport && pendingExport != null) out.putString(PENDING_EXPORT, pendingExport);
    }

    void exportReplay(String filename, String contents) {
        requestExport(filename, contents, false);
    }

    void exportDiagnostic(String contents) {
        // A diagnostic can contain deleted text. Never put it in Android's saved activity state.
        requestExport("kbd-diagnostic.kbd", contents, true);
    }

    void exportTypos(String contents) {
        requestExport("kbd-typos.txt", contents, true);
    }

    private void requestExport(String filename, String contents, boolean sensitive) {
        privateExport = sensitive;
        pendingExport = contents;
        Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .setType(filename.endsWith(".txt") ? "text/plain" : ReplayProvider.MIME_TYPE)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_TITLE, filename);
        try {
            startActivityForResult(create, SAVE_REPLAY);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            pendingExport = null;
            Toast.makeText(this, "Could not open the file picker", Toast.LENGTH_SHORT).show();
        }
    }

    void addSavedReplayActions(LinearLayout body) {
        int index = profile.current();
        String data = profile.replay().isEmpty() ? null : profile.export(index);
        addReplayActions(body, "kbd-validation-" + index + ".kbd", data);
    }

    void addReplayActions(LinearLayout body, String filename, String data) {
        LinearLayout actions = ui.line();
        boolean available = data != null;
        Button export = ui.button("Export replay", false, () -> exportReplay(filename, data));
        Button share = ui.button("Share replay", false, () -> ReplayShare.open(this, filename, data));
        for (Button button : new Button[]{export, share}) {
            ui.equal(actions, button);
            button.setEnabled(available);
            if (!available) button.setAlpha(DISABLED_ALPHA);
        }
        ui.add(body, actions, 10);
        String note = available
            ? "Unencrypted touch maps and validation taps for this layout. Everyday text stays private."
            : "Save a practice result to enable export and sharing.";
        ui.add(body, ui.label(note, 14, Ui.MUTED), 6);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (textImport != null && textImport.result(request, result, data)) return;
        if (request != SAVE_REPLAY) {
            if (backup != null) backup.result(request, result, data);
            else Toast.makeText(this, "File selection interrupted. Please try again.", Toast.LENGTH_SHORT).show();
            return;
        }
        String contents = pendingExport;
        pendingExport = null;
        if (result == RESULT_OK && data != null && data.getData() != null && contents != null) {
            new ReplayExport(this).write(data.getData(), contents);
        }
    }

    void onPageBack(Runnable action) { pageBack = action; }

    void show(View page) {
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
        LinearLayout body = ui.stack();
        int inset = ui.dp(22);
        body.setPadding(inset, inset, inset, inset);
        ui.add(body, ui.label("K B D    /    01", 13, Ui.MINT), 4);
        ui.add(body, ui.label("Your keyboard", 32, Ui.TEXT), 10);
        ui.add(body, ui.label("Fit the keys to your grip, then type a few phrases to teach Kbd where your thumbs land.", 16, Ui.MUTED), 6);
        ui.add(body, ui.button("Start calibration", true, () -> new Anchors(this).start()), 22);
        ui.add(body, ui.button("Refine Shift and inner keys", false,
            () -> Guided.refine(this, profile).start()), 8);
        ui.add(body, ui.button("Adjust height and bottom gap", false, () -> new Geometry(this).manual()), 8);
        ui.add(body, ui.button("Practise at current height", false,
            () -> new Guided(this, profile.row(), profile.gap()).start()), 8);
        ui.add(body, ui.button("Try keyboard", false, () -> new LiveTyping(this).start()), 8);
        ui.add(body, ui.button("Free typing test", true, () -> new FreeTypingTest(this).start()), 8);
        ui.add(body, ui.button("Prediction insights", false, () -> new PredictionInsights(this, profile).show()), 8);
        ui.add(body, ui.button("Diagnostic test", false, () -> new DiagnosticTest(this).intro()), 8);
        ui.add(body, ui.button("Backup and restore", false, () -> {
            backup = new BackupPage(this, profile);
            backup.show();
        }), 8);
        addVersions(body);
        ui.add(body, setting("Show touch boundaries", profile.diagnostic(), profile::setDiagnostic), 10);
        ui.add(body, setting("Comma key left of Space", profile.commaLeftOfSpace(),
            profile::setCommaLeftOfSpace), 0);
        ui.add(body, setting("Haptic feedback on every key", profile.keyHaptics(), profile::setKeyHaptics), 0);
        ui.add(body, ui.label("Delete always gives feedback when Android haptics are enabled.", 14, Ui.MUTED), 2);
        ui.add(body, ui.button("Long-press delay", false, () -> new HoldTimingDialog(this, profile).show()), 8);
        addKeySoundSettings(body);
        ui.add(body, setting("Auto-correct on Space", profile.autoCorrect(), profile::setAutoCorrect), 0);
        ui.add(body, ui.label("For corrections, the middle shows the suggestion and the left keeps your spelling. Backspace undoes a correction.", 14, Ui.MUTED), 2);
        ui.add(body, setting("Adapt to typing speed", profile.adaptivePace(), profile::setAdaptivePace), 0);
        ui.add(body, ui.button("Typing speed", false, () -> new PaceDialog(this, profile).show()), 2);
        ui.add(body, ui.button("Personal dictionary", false, () -> new DictionaryPage(this, profile).show()), 8);
        ui.add(body, ui.button("Import training text", false, () -> {
            textImport = new TextImportPage(this, profile);
            textImport.show();
        }), 8);
        ui.add(body, ui.button("Personal typos", false, () -> new TypoPage(this, profile).show()), 8);
        ui.add(body, setting("Incognito · pause local training", profile.incognito(), profile::setIncognito), 0);
        ui.add(body, setting("Learn line continuations", profile.learnLines(), profile::setLearnLines), 0);
        ui.add(body, ui.label("Type the same two lines three times in one app. Kbd can then offer"
            + " “↵ Ava” as soon as you type “Cheers,”. Kbd saves short next lines on this device from"
            + " the first example. Training backups can include them.",
            14, Ui.MUTED), 2);
        ui.add(body, ui.button("Clear learned lines", false, this::confirmClearLearnedLines), 8);
        ui.add(body, setting("Remember domains and email addresses", profile.rememberAddresses(),
            profile::setRememberAddresses), 0);
        ui.add(body, ui.label("After two uses Kbd can suggest addresses on this device. Incognito pauses this history.", 14, Ui.MUTED), 2);
        ui.add(body, ui.button("Forget saved addresses", false, this::forgetAddresses), 8);
        voiceSettings = new VoiceSettings(this, ui, body);
        ui.add(body, ui.label("Android keyboard", 20, Ui.TEXT), 18);
        ui.add(body, ui.label("Select Kbd for guided practice and testing. You can preview the keys before enabling Kbd.", 14, Ui.MUTED), 6);
        ui.add(body, ui.button("1   Enable Kbd in Android", false, this::enableKeyboard), 14);
        ui.add(body, ui.button("2   Choose keyboard", false, this::chooseKeyboard), 8);
        ui.add(body, ui.button("Preview without enabling", false, () -> new Sandbox(this).start()), 8);
        ui.add(body, ui.label("Hold Space and drag to move the cursor. Flick the dot down for a comma or up for an apostrophe. Flick right for ? and left for !. Tap ?123 twice for emoji. Hold it for settings.", 14, Ui.MUTED), 18);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        show(scroll);
        atHome = true;
    }

    private void confirmClearLearnedLines() {
        if (clearingLines) return;
        new AlertDialog.Builder(this)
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
            runOnUiThread(() -> {
                clearingLines = false;
                if (!isFinishing() && !isDestroyed()) Toast.makeText(this, result, Toast.LENGTH_SHORT).show();
            });
        }, "kbd-clear-lines").start();
    }

    private void forgetAddresses() {
        new AlertDialog.Builder(this)
            .setTitle("Forget saved addresses?")
            .setMessage("This clears the domains and email addresses Kbd has learned.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Forget", (dialog, which) -> {
                profile.saveAddressHistory("");
                Toast.makeText(this, "Saved addresses cleared", Toast.LENGTH_SHORT).show();
            }).show();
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

    private void addKeySoundSettings(LinearLayout body) {
        LinearLayout options = ui.stack();
        options.setPadding(ui.dp(16), 0, 0, 0);
        addToneVolume(options);
        ui.add(options, setting("Soft piano", profile.softPiano(), profile::setSoftPiano), 0);
        RadioGroup styles = new RadioGroup(this);
        RadioButton classics = soundOption(styles, "Classic melodies");
        RadioButton trailer = soundOption(styles, "Kbd trailer");
        RadioButton chromatic = soundOption(styles, "Chromatic · pitch by key");
        RadioButton selected = !profile.melody() ? chromatic : profile.classics() ? classics : trailer;
        styles.check(selected.getId());
        LinearLayout playlist = ui.stack();
        TextView summary = ui.label(classicSummary(profile.classicSelection()), 14, Ui.MUTED);
        summary.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(playlist, summary, 2);
        ui.add(playlist, ui.button("Choose classic melodies", false, () -> chooseClassicMelodies(summary)), 6);
        playlist.setVisibility(selected == classics ? View.VISIBLE : View.GONE);
        styles.setOnCheckedChangeListener((group, id) -> {
            boolean playClassics = id == classics.getId();
            profile.selectSound(id != chromatic.getId(), playClassics);
            playlist.setVisibility(playClassics ? View.VISIBLE : View.GONE);
        });
        ui.add(options, styles, 0);
        ui.add(options, playlist, 0);
        ui.add(options, ui.label("Melodies follow your typing rhythm. Choosing a suggestion plays the extra letters.",
            14, Ui.MUTED), 2);

        boolean enabled = profile.keySounds();
        options.setVisibility(enabled ? View.VISIBLE : View.GONE);
        ui.add(body, setting("Musical key sounds", enabled, value -> {
            profile.setKeySounds(value);
            options.setVisibility(value ? View.VISIBLE : View.GONE);
        }), 0);
        ui.add(body, options, 0);
    }

    private void addToneVolume(LinearLayout options) {
        String title = "Tone volume";
        int percent = profile.toneVolume();
        TextView label = ui.label(title + "   " + percent + "%", 15, Ui.MINT);
        // The slider already exposes both the label and current percentage to accessibility services.
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        SeekBar slider = new SeekBar(this);
        slider.setContentDescription(title);
        slider.setStateDescription(percent + "%");
        slider.setMax(ToneVolume.MAX_PERCENT);
        slider.setProgress(percent);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                String value = progress + "%";
                label.setText(title + "   " + value);
                bar.setStateDescription(value);
                if (fromUser) profile.setToneVolume(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        ui.add(options, label, 6);
        options.addView(slider, MATCH_PARENT, ui.dp(VOLUME_TOUCH_HEIGHT_DP));
        ui.add(options, ui.label("Relative to Android’s system sound volume. Do Not Disturb, silent mode, and vibrate mode mute key sounds.",
            14, Ui.MUTED), 2);
    }

    private static String classicSummary(int selection) {
        int count = Integer.bitCount(selection);
        return count == 1 ? ClassicMelodies.title(Integer.numberOfTrailingZeros(selection))
            : count + " melodies selected";
    }

    private void chooseClassicMelodies(TextView summary) {
        String[] titles = new String[ClassicMelodies.count()];
        boolean[] checked = new boolean[titles.length];
        // Keep the draft independent of the saved playlist until Save is tapped.
        int[] draft = {profile.classicSelection()};
        for (int score = 0; score < titles.length; score++) {
            titles[score] = ClassicMelodies.title(score);
            checked[score] = (draft[0] & ClassicMelodies.bit(score)) != 0;
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("Choose one or more melodies")
            .setMultiChoiceItems(titles, checked, (picker, score, selected) -> {
                int bit = ClassicMelodies.bit(score);
                draft[0] = selected ? draft[0] | bit : draft[0] & ~bit;
                ((AlertDialog) picker).getButton(AlertDialog.BUTTON_POSITIVE)
                    .setEnabled(ClassicMelodies.validSelection(draft[0]));
            })
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", (picker, which) -> {
                profile.setClassicSelection(draft[0]);
                summary.setText(classicSummary(draft[0]));
            }).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(ClassicMelodies.validSelection(draft[0]));
    }

    private RadioButton soundOption(RadioGroup group, String title) {
        RadioButton button = new RadioButton(this);
        button.setId(View.generateViewId());
        button.setText(title);
        button.setTextSize(16);
        button.setMinHeight(ui.dp(48));
        group.addView(button);
        return button;
    }

    private void addVersions(LinearLayout body) {
        int current = profile.current();
        String title = current == 0 ? "Original layout" : "Layout " + current + "   ·   "
            + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(profile.date()));
        ui.add(body, ui.label(title, 18, Ui.TEXT), 24);
        ui.add(body, ui.label(profile.row() + " dp rows   /   " + profile.gap() + " dp gap   /   "
            + profile.model().samples() + " samples", 14, Ui.MUTED), 4);
        addSavedReplayActions(body);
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
