package kbd.app;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;
import kbd.ime.VoiceInput;

final class VoiceSettings {
    private static final int PAGE_INSET_DP = 22;
    private final Setup activity;
    private final Ui ui;
    private TextView status;
    private TextView permission;
    private Button access;

    VoiceSettings(Setup activity) {
        this.activity = activity;
        ui = new Ui(activity);
    }

    void show() {
        LinearLayout body = ui.stack();
        int inset = ui.dp(PAGE_INSET_DP);
        body.setPadding(inset, inset, inset, inset);
        ui.add(body, ui.button("Back to settings", false, activity::home), 0);
        TextView title = ui.label("Voice typing", 28, Ui.TEXT);
        title.setAccessibilityHeading(true);
        ui.add(body, title, 18);
        ui.add(body, ui.label("Kbd uses Android’s on-device speech recogniser. Tap the microphone beside the suggestions to dictate.", 16, Ui.MUTED), 8);
        LinearLayout speech = ui.panel(16);
        ui.add(body, speech, 18);
        ui.add(speech, ui.label(Locale.getDefault().getDisplayName(), 18, Ui.MINT), 0);
        status = ui.label("", 15, Ui.TEXT);
        ui.add(speech, status, 6);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && VoiceInput.available(activity)) {
            new SpeechPack(activity, ui).attach(speech);
        }
        permission = ui.label("", 16, Ui.TEXT);
        ui.add(body, permission, 20);
        access = ui.button("Allow microphone access", false, () -> MicrophonePermission.open(activity));
        ui.add(body, access, 8);
        ui.add(body, ui.button("Kbd app info and permissions", false, this::appSettings), 8);
        ui.add(body, ui.button("Try keyboard", true, () -> new LiveTyping(activity).start()), 20);
        ScrollView scroll = new ScrollView(activity) {
            @Override public void onWindowFocusChanged(boolean focused) {
                super.onWindowFocusChanged(focused);
                if (focused && isAttachedToWindow()) refresh();
            }
        };
        scroll.addView(body);
        activity.show(scroll);
        refresh();
    }

    private void refresh() {
        boolean available = VoiceInput.available(activity);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            status.setText("On-device dictation requires Android 12 or later.");
        } else if (!available) {
            status.setText("Android reports no on-device recogniser. Install or enable an offline speech recognition service, then reopen Voice typing.");
        } else {
            status.setText("On-device speech recognition available.");
        }
        boolean granted = MicrophonePermission.granted(activity);
        permission.setText(granted ? "Microphone access granted" : "Microphone access is off");
        access.setVisibility(available && !granted ? View.VISIBLE : View.GONE);
    }

    private void appSettings() {
        Intent details = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", activity.getPackageName(), null));
        try {
            activity.startActivity(details);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(activity, "Open Apps in Android settings and choose Kbd, then Permissions.", Toast.LENGTH_LONG).show();
        }
    }
}
