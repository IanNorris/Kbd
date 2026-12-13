package android.util;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

public final class SparseArray<T> {
    private final TreeMap<Integer, T> entries = new TreeMap<>();

    public T get(int key) { return entries.get(key); }
    public void put(int key, T value) { entries.put(key, value); }
    public void remove(int key) { entries.remove(key); }
    public void clear() { entries.clear(); }
    public int size() { return entries.size(); }
    public int keyAt(int index) { return new ArrayList<>(entries.keySet()).get(index); }
    public T valueAt(int index) { return values().get(index); }
    public int indexOfValue(T value) { return values().indexOf(value); }

    private List<T> values() { return new ArrayList<>(entries.values()); }
}
