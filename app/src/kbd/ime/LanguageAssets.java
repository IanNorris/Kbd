package kbd.ime;

import android.content.Context;
import android.content.res.AssetManager;
import android.os.Handler;
import android.os.Looper;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import kbd.chars.CharacterModel;
import kbd.chars.TouchDecoder;
import kbd.words.Predictor;
import kbd.words.WordLexicon;
import kbd.words.WordMarkov;

/** Loads the optional stock language tools once per process. */
public final class LanguageAssets {
    private static final String CHARACTER_ASSET = "mixed.kch";
    private static final String WORD_ASSET = "mixed.kwd";
    private static final String MARKOV_ASSET = "mixed.kwm";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final List<Consumer<Tools>> waiting = new ArrayList<>();
    private static volatile Tools cached;

    private LanguageAssets() {}

    public static void install(Context context, Predictor predictor, Runnable refresh) {
        AssetManager assets = context.getApplicationContext().getAssets();
        MAIN.post(() -> subscribe(assets, tools -> {
            predictor.setLanguageTools(tools.decoder, tools.lexicon, tools.markov);
            refresh.run();
        }));
    }

    /** A background comparison must use the same pack as the live keyboard. */
    static boolean installCached(Predictor predictor) {
        Tools tools = cached;
        if (tools == null) return false;
        predictor.setLanguageTools(tools.decoder, tools.lexicon, tools.markov);
        return true;
    }

    private static void subscribe(AssetManager assets, Consumer<Tools> subscriber) {
        if (cached != null) {
            subscriber.accept(cached);
            return;
        }
        waiting.add(subscriber);
        if (waiting.size() == 1) {
            new Thread(() -> load(assets), "kbd-language-assets").start();
        }
    }

    private static void load(AssetManager assets) {
        Tools tools = new Tools(readDecoder(assets), readLexicon(assets), readMarkov(assets));
        // Cache failures too, so an asset-free build keeps using its stock tools.
        MAIN.post(() -> publish(tools));
    }

    private static void publish(Tools tools) {
        cached = tools;
        for (Consumer<Tools> subscriber : waiting) subscriber.accept(tools);
        waiting.clear();
    }

    private static TouchDecoder readDecoder(AssetManager assets) {
        try (InputStream stream = assets.open(CHARACTER_ASSET)) {
            return new TouchDecoder(CharacterModel.read(stream));
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    private static WordLexicon readLexicon(AssetManager assets) {
        try (InputStream stream = assets.open(WORD_ASSET)) {
            return WordLexicon.read(stream);
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    private static WordMarkov readMarkov(AssetManager assets) {
        try (InputStream stream = assets.open(MARKOV_ASSET)) {
            return WordMarkov.read(stream);
        } catch (IOException | RuntimeException ignored) {
            return WordMarkov.empty();
        }
    }

    private static final class Tools {
        final TouchDecoder decoder;
        final WordLexicon lexicon;
        final WordMarkov markov;

        Tools(TouchDecoder decoder, WordLexicon lexicon, WordMarkov markov) {
            this.decoder = decoder;
            this.lexicon = lexicon;
            this.markov = markov;
        }
    }
}
