package android.os;

import java.util.ArrayList;
import java.util.HashMap;

public class Bundle {
    private final HashMap<String, ArrayList<String>> values = new HashMap<>();

    public void putStringArrayList(String key, ArrayList<String> value) {
        values.put(key, value);
    }

    public ArrayList<String> getStringArrayList(String key) {
        return values.get(key);
    }
}
