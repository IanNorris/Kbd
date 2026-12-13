package android.app;

import android.content.Context;
import android.os.Bundle;

public class Activity extends Context {
    public int permissionRequests;
    public int requestCode;
    public boolean rationale;
    public boolean finished;

    public void create() {
        onCreate(null);
    }

    protected void onCreate(Bundle state) {}

    public void requestPermissions(String[] permissions, int requestCode) {
        checkSelfPermission(permissions[0]);
        permissionRequests++;
        this.requestCode = requestCode;
    }

    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {}

    public boolean shouldShowRequestPermissionRationale(String permission) {
        checkSelfPermission(permission);
        return rationale;
    }

    public void finish() {
        finished = true;
    }
}
