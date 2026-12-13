package kbd.app;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;
import java.io.IOException;

public final class ReplayShare {
    private ReplayShare() {}

    public static void open(Setup activity, String filename, String data) {
        new Thread(() -> {
            if (data == null || data.isEmpty()) {
                activity.runOnUiThread(() -> report(activity, "No replay to share"));
                return;
            }
            try {
                String path = ReplayShareStore.stage(activity.getCacheDir(), filename, data);
                Uri uri = new Uri.Builder()
                    .scheme("content")
                    .authority(activity.getPackageName() + ReplayProvider.AUTHORITY_SUFFIX)
                    .encodedPath(path)
                    .build();
                activity.runOnUiThread(() -> chooseReceiver(activity, filename, uri));
            } catch (IOException | IllegalArgumentException | SecurityException unavailable) {
                activity.runOnUiThread(() -> report(activity, "Could not prepare the replay"));
            }
        }, "share-replay").start();
    }

    private static void chooseReceiver(Setup activity, String filename, Uri uri) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        Intent send = new Intent(Intent.ACTION_SEND)
            .setType(ReplayProvider.MIME_TYPE)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(new ClipData(filename, new String[] {ReplayProvider.MIME_TYPE}, new ClipData.Item(uri)));
        try {
            activity.startActivity(Intent.createChooser(send, "Share replay"));
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            report(activity, "Could not open Android sharing");
        }
    }

    private static void report(Setup activity, String message) {
        if (!activity.isFinishing() && !activity.isDestroyed()) {
            Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
        }
    }
}
