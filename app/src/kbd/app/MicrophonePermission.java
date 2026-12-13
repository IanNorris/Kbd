package kbd.app;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Toast;

/** Requests microphone access from a foreground activity on behalf of the keyboard. */
public final class MicrophonePermission extends Activity {
    private static final int REQUEST_MICROPHONE = 1;
    private static final String TAP_AGAIN = "Microphone access is on. Tap the microphone again to dictate.";

    public static boolean granted(Context context) {
        return context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    public static void open(Context context) {
        context.startActivity(new Intent(context, MicrophonePermission.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    @Override
    protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        if (granted(this)) {
            finishWithMessage(TAP_AGAIN);
        } else if (savedState == null) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_MICROPHONE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode != REQUEST_MICROPHONE) {
            return;
        }
        if (granted(this)) {
            // Return to the editor before the user explicitly starts recording.
            finishWithMessage(TAP_AGAIN);
        } else if (results.length == 0 || shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            finishWithMessage("Microphone access is off. Tap the microphone again to request access.");
        } else {
            finishWithMessage("Allow microphone access for Kbd in Android settings to use voice typing.");
        }
    }

    private void finishWithMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        finish();
    }
}
