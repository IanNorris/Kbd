package kbd.words;

public final class PersonalTyposTest {
    public static void main(String[] args) {
        requiresConsistentExamples();
        acceptsSingleKeyboardErrors();
        boundsHistory();
    }

    private static void requiresConsistentExamples() {
        PersonalTypos typos = new PersonalTypos();
        assert typos.record("Ambeint", "Ambient");
        assert typos.record("ambeint", "ambient");
        assert typos.correction("ambeint").isEmpty();
        assert typos.record("ambeint", "ambient");
        assert typos.correction("Ambeint").equals("ambient");
        assert typos.record("ambeint", "ambent");
        assert typos.correction("ambeint").isEmpty();
        assert typos.record("ambeint", "ambient");

        PersonalTypos restored = new PersonalTypos();
        typos.forEach(restored::restore);
        assert restored.size() == 2;
        assert restored.correction("ambeint").isEmpty();
        assert restored.remove("Ambeint", "Ambent");
        assert restored.correction("ambeint").equals("ambient");
        restored.forEach((original, replacement, count) -> {
            assert original.equals("ambeint");
            assert replacement.equals("ambient");
            assert count == 4;
        });
        assert restored.forget("ambient");
        assert restored.size() == 0;
        typos.clear();
        assert typos.size() == 0;
    }

    private static void acceptsSingleKeyboardErrors() {
        for (String[] pair : new String[][] {
                {"ambeint", "ambient"}, {"ambent", "ambient"}, {"ammbient", "ambient"},
                {"amvient", "ambient"}, {"Keyboarrd", "Keyboard"}, {"helloo", "hello"}}) {
            assert PersonalTypos.validPair(pair[0], pair[1]) : pair[0];
        }
        for (String[] pair : new String[][] {
                {"air", "Air"}, {"keyboar", "keyboard"}, {"cat", "cats"}, {"abc", "pbc"},
                {"AMBEINT", "AMBIENT"}, {"amBeint", "ambient"}, {"am6ient", "ambient"},
                {"went", "tried"}, {"am bient", "ambient"}, {"ambient.", "ambient"}}) {
            assert !PersonalTypos.validPair(pair[0], pair[1]) : pair[0];
        }
    }

    private static void boundsHistory() {
        PersonalTypos typos = new PersonalTypos();
        typos.restore("ambeint", "ambient", 3);
        typos.restore("ambeint", "ambent", 1);
        for (char first = 'a'; first <= 'z'; first++) {
            for (char second = 'a'; second <= 'z'; second++) {
                String prefix = new String(new char[]{first, second});
                typos.restore(prefix + "ba", prefix + "ab", 3);
            }
        }
        assert typos.size() == 256;
        assert typos.correction("ambeint").isEmpty();
        assert typos.correction("zzba").equals("zzab");
        typos.restore("ababa", "abbba", Integer.MAX_VALUE);
        assert typos.size() == 256;
    }
}
