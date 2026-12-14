package kbd.app;

import android.app.AlertDialog;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import kbd.words.Predictor;
import static android.view.WindowManager.LayoutParams.FLAG_SECURE;

final class DictionaryPage {
    private static final int RESULT_LIMIT = 12;
    private static final float DISABLED_ALPHA = 0.45f;
    private final Setup activity;
    private final Profile profile;
    private final Ui ui;
    private EditText search;
    private Button add;
    private Button clear;
    private TextView status;
    private LinearLayout saved;
    private LinearLayout learned;
    private Dictionary dictionary;
    private boolean busy;

    DictionaryPage(Setup activity, Profile profile) {
        this.activity = activity;
        this.profile = profile;
        ui = new Ui(activity);
    }

    void show() {
        activity.getWindow().addFlags(FLAG_SECURE);
        LinearLayout body = ui.stack();
        int inset = ui.dp(22);
        body.setPadding(inset, inset, inset, inset);
        body.setFocusableInTouchMode(true);
        body.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
        ui.add(body, ui.button("Back to settings", false, this::leave), 0);
        TextView title = ui.label("Personal dictionary", 28, Ui.TEXT);
        title.setAccessibilityHeading(true);
        ui.add(body, title, 18);
        ui.add(body, ui.label("Hold the centre suggestion to type one word literally. Tap Literal to exit early.",
            15, Ui.MUTED), 6);
        LinearLayout training = ui.line();
        ui.equal(training, ui.button("Import training text", false, () -> {
            if (!busy) activity.importText();
        }));
        ui.equal(training, ui.button("Personal typos", false, () -> {
            if (!busy) new TypoPage(activity, profile).show();
        }));
        ui.add(body, training, 12);
        add = ui.button("Add a word", true, () -> edit(null));
        ui.add(body, add, 16);
        clear = ui.button("Clear correction feedback", false, this::confirmClear);
        ui.add(body, clear, 8);
        status = ui.label("", 14, Ui.MINT);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.add(body, status, 8);
        search = field("Search words");
        ui.add(body, search, 8);
        saved = section(body, "Saved words");
        learned = section(body, "Learned words");
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                filter();
            }
            @Override public void afterTextChanged(Editable text) {}
        });
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        activity.show(scroll);
        body.requestFocus();
        activity.onPageBack(this::leave);
        work("Loading dictionary…", () -> Predictor.decode(profile.language()),
            "", "Could not load the dictionary.", null);
    }

    private void leave() {
        if (!busy) activity.home();
    }

    private LinearLayout section(LinearLayout body, String title) {
        TextView heading = ui.label(title, 19, Ui.MINT);
        heading.setAccessibilityHeading(true);
        ui.add(body, heading, 18);
        LinearLayout list = ui.stack();
        ui.add(body, list, 2);
        return list;
    }

    private void filter() {
        if (dictionary == null) return;
        String query = fold(search.getText().toString().trim());
        results(saved, dictionary.saved, query, true);
        results(learned, dictionary.learned, query, false);
    }

    private void results(LinearLayout list, List<Word> words, String query, boolean manual) {
        list.removeAllViews();
        int matches = 0;
        for (Word word : words) {
            if (!word.key.contains(query)) continue;
            if (++matches > RESULT_LIMIT) continue;
            Button row = ui.button(word.spelling, false, () -> {
                if (busy) return;
                if (manual) manage(word.spelling);
                else confirmForget(word.spelling);
            });
            row.setMinHeight(ui.dp(48));
            row.setContentDescription((manual ? "Manage saved word " : "Forget learned word ") + word.spelling);
            ui.add(list, row, 5);
        }
        if (matches == 0) {
            String empty = query.isEmpty() ? "No " + (manual ? "saved" : "learned") + " words yet." : "No matches.";
            ui.add(list, ui.label(empty, 14, Ui.MUTED), 5);
        } else if (matches > RESULT_LIMIT) {
            ui.add(list, ui.label("Showing " + RESULT_LIMIT + " of " + matches + ". Refine your search.",
                14, Ui.MUTED), 5);
        }
    }

    private void manage(String word) {
        showPrivate(new AlertDialog.Builder(activity)
            .setTitle(word)
            .setItems(new String[] {"Edit spelling", "Forget word"}, (dialog, which) -> {
                if (which == 0) edit(word);
                else confirmForget(word);
            })
            .setNegativeButton("Cancel", null));
    }

    private void edit(String old) {
        boolean adding = old == null;
        EditText word = field("Word");
        if (!adding) {
            word.setText(old);
            word.selectAll();
        }
        LinearLayout fields = ui.stack();
        int inset = ui.dp(24);
        fields.setPadding(inset, 0, inset, 0);
        ui.add(fields, word, 0);
        AlertDialog dialog = new AlertDialog.Builder(activity)
            .setTitle(adding ? "Add a word" : "Edit saved spelling")
            .setView(fields)
            .setNegativeButton("Cancel", null)
            .setPositiveButton(adding ? "Add" : "Save", null)
            .create();
        dialog.getWindow().addFlags(FLAG_SECURE);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
            | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.setOnDismissListener(ignored -> word.setText(null));
        word.requestFocus();
        dialog.show();
        Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        Runnable submit = () -> {
            if (busy) return;
            String spelling = word.getText().toString().trim();
            if (spelling.equals(old)) {
                dialog.dismiss();
                return;
            }
            if (!Predictor.isPersonalWord(spelling)) {
                word.setError("Enter one word up to 32 characters long, using letters and internal apostrophes.");
                return;
            }
            save.setEnabled(false);
            Predicate<Predictor> change = adding
                ? model -> model.addWord(spelling)
                : model -> model.renameWord(old, spelling);
            String error = adding
                ? "This spelling is already saved or the saved dictionary is full."
                : "Another word uses this spelling or the original entry changed.";
            update(change, "Word saved", error, failure -> {
                if (!dialog.isShowing()) return;
                if (failure == null) dialog.dismiss();
                else {
                    save.setEnabled(true);
                    word.setError(failure);
                }
            });
        };
        save.setOnClickListener(ignored -> submit.run());
        word.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            submit.run();
            return true;
        });
    }

    private void confirmForget(String word) {
        showPrivate(new AlertDialog.Builder(activity)
            .setTitle("Forget “" + word + "”?")
            .setMessage("Kbd will remove this word from its saved and learned vocabulary.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Forget", (dialog, which) ->
                update(model -> model.forgetWord(word), "Word forgotten", "This word is no longer in the dictionary.", null)));
    }

    private void confirmClear() {
        showPrivate(new AlertDialog.Builder(activity)
            .setTitle("Clear correction feedback?")
            .setMessage("Kbd will forget which corrections you’ve rejected.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear", (dialog, which) -> update(model -> {
                model.clearRejections();
                return true;
            }, "Correction feedback cleared", "Could not clear correction feedback.", null)));
    }

    private void showPrivate(AlertDialog.Builder builder) {
        AlertDialog dialog = builder.create();
        dialog.getWindow().addFlags(FLAG_SECURE);
        dialog.show();
    }

    private EditText field(String hint) {
        EditText field = new EditText(activity);
        field.setSingleLine();
        field.setHint(hint);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        field.setSaveEnabled(false);
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        field.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO);
        return field;
    }

    private void update(Predicate<Predictor> change, String success, String failure,
                        Consumer<String> complete) {
        work("Saving dictionary…", () -> profile.editDictionary(change), success, failure, complete);
    }

    private void work(String progress, Supplier<Predictor> operation, String success, String failure,
                      Consumer<String> complete) {
        busy = true;
        controls();
        status.setText(progress);
        new Thread(() -> {
            Dictionary result;
            try {
                Predictor model = operation.get();
                result = model == null ? null : new Dictionary(model);
            } catch (RuntimeException unavailable) {
                finish(null, "Could not read or update the dictionary.", complete);
                return;
            }
            finish(result, result == null ? failure : success, complete);
        }, "kbd-dictionary").start();
    }

    private void finish(Dictionary result, String message, Consumer<String> complete) {
        activity.runOnUiThread(() -> {
            if (!status.isAttachedToWindow() || activity.isFinishing() || activity.isDestroyed()) return;
            busy = false;
            if (result != null) {
                dictionary = result;
                filter();
            }
            controls();
            status.setText(message);
            if (complete != null) complete.accept(result == null ? message : null);
        });
    }

    private void controls() {
        enabled(add, !busy && dictionary != null);
        int count = dictionary == null ? 0 : dictionary.rejections;
        clear.setText(count == 0 ? "Clear correction feedback" : "Clear correction feedback (" + count + ")");
        enabled(clear, !busy && count > 0);
    }

    private static void enabled(Button button, boolean enabled) {
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1 : DISABLED_ALPHA);
    }

    private static String fold(String word) {
        return word.toLowerCase(Locale.ROOT).replace('’', '\'');
    }

    private static final class Dictionary {
        final List<Word> saved;
        final List<Word> learned;
        final int rejections;

        Dictionary(Predictor model) {
            saved = words(model.savedWords());
            learned = words(model.learnedWords());
            rejections = model.rejectionCount();
        }

        private static List<Word> words(List<String> spellings) {
            List<Word> words = new ArrayList<>(spellings.size());
            for (String spelling : spellings) words.add(new Word(spelling));
            return words;
        }
    }

    private static final class Word {
        final String spelling;
        final String key;

        Word(String spelling) {
            this.spelling = spelling;
            key = fold(spelling);
        }
    }
}
