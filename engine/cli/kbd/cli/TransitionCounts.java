package kbd.cli;

/** A desktop counter for packed, nonzero n-gram keys. */
final class TransitionCounts {
    private static final int INITIAL_CAPACITY = 4096;
    private static final int MAX_CAPACITY = 1 << 26;
    private static final long MIX = 0xff51afd7ed558ccdL;
    private long[] keys = new long[INITIAL_CAPACITY];
    private int[] counts = new int[INITIAL_CAPACITY];
    private int size;

    void increment(long key) {
        int slot = find(keys, key);
        if (keys[slot] == 0) {
            if (size >= keys.length - keys.length / 3) {
                grow();
                slot = find(keys, key);
            }
            keys[slot] = key;
            size++;
        }
        counts[slot] = Math.addExact(counts[slot], 1);
    }

    int get(long key) {
        return counts[find(keys, key)];
    }

    long[] keys() {
        long[] used = new long[size];
        int index = 0;
        for (long key : keys) {
            if (key != 0) used[index++] = key;
        }
        return used;
    }

    private void grow() {
        if (keys.length >= MAX_CAPACITY) throw new IllegalArgumentException("Too many distinct word transitions");
        long[] expanded = new long[keys.length * 2];
        int[] expandedCounts = new int[expanded.length];
        for (int index = 0; index < keys.length; index++) {
            long key = keys[index];
            if (key == 0) continue;
            int slot = find(expanded, key);
            expanded[slot] = key;
            expandedCounts[slot] = counts[index];
        }
        keys = expanded;
        counts = expandedCounts;
    }

    private static int find(long[] table, long key) {
        long hash = (key ^ (key >>> 33)) * MIX;
        int mask = table.length - 1;
        int slot = (int) (hash ^ (hash >>> 33)) & mask;
        while (table[slot] != 0 && table[slot] != key) slot = (slot + 1) & mask;
        return slot;
    }
}
