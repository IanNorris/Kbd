package kbd.app;

import android.net.Uri;
import android.widget.Toast;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

final class ReplayExport {
    private final Setup activity;

    ReplayExport(Setup activity) { this.activity = activity; }

    void write(Uri destination, String data) {
        // A document provider may back its picker with slow remote storage.
        new Thread(() -> {
            try (OutputStream out = activity.getContentResolver().openOutputStream(destination, "wt")) {
                if (out == null) throw new IOException("Provider unavailable");
                out.write(data.getBytes(StandardCharsets.UTF_8));
            } catch (IOException | SecurityException | IllegalArgumentException unavailable) {
                report("Could not write the replay. Try a local folder.");
                return;
            }
            report("Replay saved");
        }, "save-replay").start();
    }

    private void report(String message) {
        activity.runOnUiThread(() -> Toast.makeText(activity, message, Toast.LENGTH_SHORT).show());
    }
}
