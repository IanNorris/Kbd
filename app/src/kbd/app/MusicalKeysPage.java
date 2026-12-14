package kbd.app;

import android.app.AlertDialog;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import kbd.keys.ClassicMelodies;
import kbd.keys.ToneVolume;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;

final class MusicalKeysPage {
    private static final int PAGE_INSET_DP = 22;
    private static final int PANEL_INSET_DP = 14;
    private static final int CONTROL_HEIGHT_DP = 48;
    private final Setup activity;
    private final Profile profile;
    private final Ui ui;

    MusicalKeysPage(Setup activity, Profile profile) {
        this.activity = activity;
        this.profile = profile;
        ui = new Ui(activity);
    }

    void show() {
        LinearLayout body = ui.stack();
        int inset = ui.dp(PAGE_INSET_DP);
        body.setPadding(inset, inset, inset, inset);
        ui.add(body, ui.button("Back to settings", false, activity::home), 0);
        TextView title = ui.label("Musical keys", 28, Ui.TEXT);
        title.setAccessibilityHeading(true);
        ui.add(body, title, 18);

        LinearLayout options = ui.stack();
        boolean enabled = profile.keySounds();
        options.setVisibility(enabled ? View.VISIBLE : View.GONE);
        ui.add(body, activity.setting("Musical key sounds", enabled, value -> {
            profile.setKeySounds(value);
            options.setVisibility(value ? View.VISIBLE : View.GONE);
        }), 8);

        LinearLayout volume = ui.panel(PANEL_INSET_DP);
        addToneVolume(volume);
        ui.add(volume, activity.setting("Soft piano", profile.softPiano(), profile::setSoftPiano), 2);
        ui.add(options, volume, 0);

        LinearLayout style = ui.panel(PANEL_INSET_DP);
        TextView styleHeading = ui.label("Sound style", 17, Ui.MINT);
        styleHeading.setAccessibilityHeading(true);
        ui.add(style, styleHeading, 0);
        addSoundStyles(style);
        ui.add(options, style, 10);
        ui.add(body, options, 4);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        activity.show(scroll);
    }

    private void addToneVolume(LinearLayout volume) {
        String title = "Tone volume";
        int percent = profile.toneVolume();
        TextView label = ui.label(title + " · " + percent + "%", 17, Ui.MINT);
        // The slider exposes the same label and value to accessibility services.
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        SeekBar slider = new SeekBar(activity);
        slider.setContentDescription(title);
        slider.setStateDescription(percent + "%");
        slider.setMax(ToneVolume.MAX_PERCENT);
        slider.setProgress(percent);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                String value = progress + "%";
                label.setText(title + " · " + value);
                bar.setStateDescription(value);
                if (fromUser) profile.setToneVolume(progress);
            }

            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        ui.add(volume, label, 0);
        volume.addView(slider, MATCH_PARENT, ui.dp(CONTROL_HEIGHT_DP));
        ui.add(volume, ui.label("Follows Android’s system sound volume. Do Not Disturb, silent mode and"
            + " vibrate mode mute key sounds.", 14, Ui.MUTED), 0);
    }

    private void addSoundStyles(LinearLayout style) {
        RadioGroup choices = new RadioGroup(activity);
        RadioButton classics = soundOption(choices, "Classic melodies");
        RadioButton trailer = soundOption(choices, "Kbd trailer");
        RadioButton chromatic = soundOption(choices, "Chromatic · pitch by key");
        RadioButton selected = !profile.melody() ? chromatic : profile.classics() ? classics : trailer;
        choices.check(selected.getId());
        ui.add(style, choices, 2);

        LinearLayout playlist = ui.stack();
        TextView summary = ui.label(classicSummary(profile.classicSelection()), 14, Ui.MUTED);
        summary.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(playlist, ui.button("Choose classic melodies", false, () -> chooseClassicMelodies(summary)), 0);
        ui.add(playlist, summary, 4);
        playlist.setVisibility(selected == classics ? View.VISIBLE : View.GONE);
        choices.setOnCheckedChangeListener((group, id) -> {
            boolean playClassics = id == classics.getId();
            profile.selectSound(id != chromatic.getId(), playClassics);
            playlist.setVisibility(playClassics ? View.VISIBLE : View.GONE);
        });
        ui.add(style, playlist, 4);
        ui.add(style, ui.label("Melodies follow your typing rhythm. Choosing a suggestion plays the extra letters.",
            14, Ui.MUTED), 8);
    }

    private RadioButton soundOption(RadioGroup group, String title) {
        RadioButton button = new RadioButton(activity);
        button.setId(View.generateViewId());
        button.setText(title);
        button.setTextSize(16);
        button.setMinHeight(ui.dp(CONTROL_HEIGHT_DP));
        group.addView(button);
        return button;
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
        AlertDialog dialog = new AlertDialog.Builder(activity)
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
}
