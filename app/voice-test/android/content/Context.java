package android.content;

import android.Manifest;
import android.content.pm.PackageManager;
import java.util.ArrayList;
import java.util.List;

public class Context {
    public boolean microphone;
    public final List<Intent> activities = new ArrayList<>();
    public final List<String> toasts = new ArrayList<>();

    public int checkSelfPermission(String permission) {
        if (!Manifest.permission.RECORD_AUDIO.equals(permission)) {
            throw new AssertionError("Unexpected permission " + permission);
        }
        return microphone ? PackageManager.PERMISSION_GRANTED : PackageManager.PERMISSION_DENIED;
    }

    public void startActivity(Intent intent) {
        activities.add(intent);
    }
}
