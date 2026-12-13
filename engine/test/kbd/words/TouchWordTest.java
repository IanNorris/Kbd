package kbd.words;

import kbd.chars.CharacterModel;
import kbd.chars.TouchDecoder;
import kbd.spatial.KeyLayout;
import kbd.spatial.SpatialModel;

public final class TouchWordTest {
    private static final float EDGE_DISTANCE = 0.05f;

    public static void main(String[] args) {
        TouchDecoder decoder = decoder("cat", "dog");
        separateWordsAndCapitalization(decoder);
        cachesByDecoder(decoder);
        discardsUnreliableTapEvidence(decoder);
        discardsStalePrefixAndMap(decoder);
        boundsLongWords(decoder);
        System.out.println("Touch word tests passed");
    }

    private static void separateWordsAndCapitalization(TouchDecoder decoder) {
        TouchWord word = new TouchWord();
        SpatialModel map = new SpatialModel();
        appendNearCat(word, map, "Vat");
        equal("cat", word.candidate("Vat", decoder));
        equal("cat", word.candidate("VAT", decoder));

        center(word, map, " ");
        KeyLayout.Key f = KeyLayout.key("F");
        word.append("F", map, f.left + EDGE_DISTANCE, f.centerY());
        center(word, map, "o");
        center(word, map, "g");
        equal("dog", word.candidate("Fog", decoder));

        word.clear();
        center(word, map, "c");
        center(word, map, "a");
        center(word, map, "t");
        equal("", word.candidate("cat", decoder));
    }

    private static void cachesByDecoder(TouchDecoder decoder) {
        TouchWord word = new TouchWord();
        SpatialModel map = new SpatialModel();
        appendNearCat(word, map, "vat");
        equal("", word.candidate("vat", null));
        String first = word.candidate("vat", decoder);
        equal("cat", first);
        if (first != word.candidate("VAT", decoder)) {
            throw new AssertionError("Expected the cached decoded string for the same physical run");
        }
        equal("", word.candidate("vat", decoder("vat")));
        equal("cat", word.candidate("vat", decoder));
    }

    private static void discardsUnreliableTapEvidence(TouchDecoder decoder) {
        TouchWord word = new TouchWord();
        SpatialModel map = new SpatialModel();
        for (String text : new String[]{null, "", "va", "ž", "7", "."}) {
            appendNearCat(word, map, "vat");
            word.append(text, map, 4.55f, 3.5f);
            equal("", word.candidate("vat", decoder));
        }
        appendNearCat(word, map, "vat");
        word.append("a", map, Float.NaN, Float.NaN);
        equal("", word.candidate("vat", decoder));

        appendNearCat(word, map, "vat");
        word.append("a", map, 1, Float.POSITIVE_INFINITY);
        equal("", word.candidate("vat", decoder));

        appendNearCat(word, map, "vat");
        word.append("a", null, 1, 2.5f);
        equal("", word.candidate("vat", decoder));

        appendNearCat(word, map, "vat");
        word.append("x", map, 1, 2.5f);
        equal("", word.candidate("vat", decoder));

        appendNearCat(word, map, "vat");
        word.append("a", map, -1, 2.5f);
        equal("", word.candidate("vat", decoder));

        appendNearCat(word, map, "vat");
        word.clear();
        equal("", word.candidate("vat", decoder));
    }

    private static void discardsStalePrefixAndMap(TouchDecoder decoder) {
        TouchWord word = new TouchWord();
        SpatialModel map = new SpatialModel();
        appendNearCat(word, map, "vat");
        equal("", word.candidate("at", decoder));
        equal("", word.candidate("vat", decoder));

        appendNearCat(word, map, "vat");
        equal("", word.candidate("vatx", decoder));
        equal("", word.candidate("vat", decoder));

        appendNearCat(word, map, "vat");
        map.learn("V", 4.55f, 3.5f);
        equal("", word.candidate("vat", decoder));

        SpatialModel replacement = new SpatialModel();
        appendNearCat(word, map, "vat");
        center(word, replacement, "s");
        equal("", word.candidate("vats", decoder));
        appendNearCat(word, replacement, "vat");
        equal("cat", word.candidate("vat", decoder));
    }

    private static void boundsLongWords(TouchDecoder decoder) {
        TouchWord word = new TouchWord();
        SpatialModel map = new SpatialModel();
        StringBuilder prefix = new StringBuilder();
        for (int i = 0; i < 33; i++) {
            center(word, map, "a");
            prefix.append('a');
        }
        equal("", word.candidate(prefix.toString(), decoder));
        appendNearCat(word, map, "vat");
        equal("", word.candidate("vat", decoder));
        center(word, map, " ");
        appendNearCat(word, map, "vat");
        equal("cat", word.candidate("vat", decoder));
    }

    private static void appendNearCat(TouchWord word, SpatialModel map, String text) {
        KeyLayout.Key v = KeyLayout.key("V");
        word.append(text.substring(0, 1), map, v.left + EDGE_DISTANCE, v.centerY());
        center(word, map, text.substring(1, 2));
        center(word, map, text.substring(2));
    }

    private static void center(TouchWord word, SpatialModel map, String text) {
        KeyLayout.Key key = KeyLayout.key(" ".equals(text) ? "Space" : text.toUpperCase(java.util.Locale.ROOT));
        word.append(text, map, key.centerX(), key.centerY());
    }

    private static TouchDecoder decoder(String... training) {
        CharacterModel.Trainer trainer = new CharacterModel.Trainer();
        for (int repetitions = 0; repetitions < 80; repetitions++) {
            for (String word : training) {
                trainer.addWord(word);
            }
        }
        return new TouchDecoder(trainer.build());
    }

    private static void equal(String expected, String actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }
}
