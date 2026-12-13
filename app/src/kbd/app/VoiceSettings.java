package kbd.app;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;
import kbd.ime.VoiceInput;

/** The provider and microphone grant can both change while Android settings are open. */
final class VoiceSettings {
    private final Setup activity;
    private final TextView status;

    VoiceSettings(Setup activity, Ui ui, LinearLayout body) {
        this.activity = activity;
        ui.add(body, ui.label("Voice typing", 20, Ui.TEXT), 18);
        status = ui.label("", 14, Ui.MUTED);
        ui.add(body, status, 6);
        ui.add(body, ui.button("Voice input settings", false, this::openSettings), 8);
        refresh();
    }

    void refresh() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            status.setText("On-device dictation requires Android 12 or later.");
        } else if (!VoiceInput.available(activity)) {
            status.setText("Android reports no on-device recogniser. Check the installed voice service. Kbd won't send audio online.");
        } else {
            String language = Locale.getDefault().getDisplayName();
            String grant = MicrophonePermission.granted(activity)
                ? "Microphone access granted." : "Tap the mic to grant access, then tap again to speak.";
            status.setText("On-device service detected · " + language + ". " + grant
                + " Open Try keyboard and look at the right of the suggestion row.");
        }
    }

    private void openSettings() {
        try {
            activity.startActivity(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS));
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(activity, "Search Android settings for voice input.", Toast.LENGTH_LONG).show();
        }
    }
}
