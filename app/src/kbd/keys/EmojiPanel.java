package kbd.keys;

import android.content.Context;
import kbd.app.Profile;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import kbd.spatial.KeyLayout;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

final class EmojiPanel extends LinearLayout {
    private static final String ASSET = "emoji.tsv";
    private static final int MAX_FAVOURITES = 12;
    private static final int INITIAL_RESULTS = 24;
    private static final int STRIP_PAGE_SIZE = 24;
    private static final int BACKGROUND = 0xFF10192B;
    private static final int KEY_SURFACE = 0xFF19263D;
    private static final int ACTION_SURFACE = 0xFF223753;
    private static final int LABEL = 0xFFF5F8FF;
    private static final int ACCENT = 0xFFBBD8FF;
    private static final int MUTED = 0xFFADBED6;
    private static final int RIPPLE = 0x448FC4FF;
    private static final int SEARCH_BAR_ROWS = 1;
    private static final int EMOJI_HEIGHT = 40;
    private static final int EMOJI_WIDTH = 43;
    private static final int KEY_GAP = 3;
    private static final int CORNER_RADIUS = 7;
    private static final int BOTTOM_ROW_HEIGHT = 1;
    private static final float MODE_KEY_WIDTH = KeyLayout.key(KeyboardLayout.MODE).width;
    private static final String[] LETTERS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
    private static final String DIGITS = "1234567890";

    private final EmojiSession session;
    private final TextView alphabetButton;
    private final TextView query;
    private final LinearLayout browsing;
    private final LinearLayout searching;
    private final LinearLayout browseActions;
    private final LinearLayout searchActions;
    private final LinearLayout favouritesGroup;
    private final EmojiStrip favourites;
    private final TextView favouritesHint;
    private final GridView grid;
    private final GridAdapter rows = new GridAdapter();
    private final TextView noResults;
    private final EmojiStrip results;
    private final TextView[] firstRow = new TextView[LETTERS[0].length()];
    private final TextView digitToggle;
    private EmojiCatalogue catalogue = EmojiCatalogue.defaults(new Paint()::hasGlyph);
    private boolean loadingStarted;
    private boolean learns;
    private boolean haptics;
    private boolean digits;
    private Runnable searchListener = () -> {};

    EmojiPanel(Context context, Consumer<String> emit, Runnable alphabet, Runnable settings) {
        super(context);
        Profile profile = new Profile(context);
        session = new EmojiSession(emit, profile::emoji, profile::saveEmoji);
        setOrientation(VERTICAL);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        setBackgroundColor(BACKGROUND);
        setAccessibilityPaneTitle("Emoji");

        // Keep the footer on the regular keyboard's last row at every board height.
        FrameLayout content = new FrameLayout(context);
        content.setPadding(dp(6), dp(4), dp(6), 0);
        addView(content, new LayoutParams(MATCH_PARENT, 0, KeyboardLayout.HEIGHT - BOTTOM_ROW_HEIGHT));

        browsing = column();
        content.addView(browsing, MATCH_PARENT, MATCH_PARENT);
        favouritesGroup = column();
        browsing.addView(favouritesGroup, MATCH_PARENT, WRAP_CONTENT);

        TextView heading = text("Favourites", 12, ACCENT);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setPadding(dp(4), 0, 0, 0);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        heading.setAccessibilityHeading(true);
        favouritesGroup.addView(heading, MATCH_PARENT, dp(21));
        favourites = new EmojiStrip(context);
        favouritesGroup.addView(favourites, MATCH_PARENT, dp(EMOJI_HEIGHT));
        favouritesHint = text("Your most-used emoji appear here", 13, MUTED);
        favouritesHint.setGravity(Gravity.CENTER_VERTICAL);
        favouritesHint.setPadding(dp(7), 0, dp(7), 0);
        favouritesGroup.addView(favouritesHint, MATCH_PARENT, dp(EMOJI_HEIGHT));

        grid = new GridView(context);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(EMOJI_WIDTH));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setHorizontalSpacing(dp(KEY_GAP));
        grid.setVerticalSpacing(dp(KEY_GAP));
        grid.setDrawSelectorOnTop(true);
        grid.setSelector(new RippleDrawable(ColorStateList.valueOf(RIPPLE), null, surface(LABEL)));
        grid.setAdapter(rows);
        grid.setOnItemClickListener((parent, cell, position, id) -> {
            if (!session.searching()) pick((EmojiCatalogue.Entry) cell.getTag(), cell);
        });
        LayoutParams gridParams = new LayoutParams(MATCH_PARENT, 0, 1);
        gridParams.topMargin = dp(5);
        browsing.addView(grid, gridParams);

        searching = column();
        content.addView(searching, MATCH_PARENT, MATCH_PARENT);

        LinearLayout toolbar = new LinearLayout(context);
        // Share the available height with the letters so short boards retain room for descenders.
        searching.addView(toolbar, new LayoutParams(MATCH_PARENT, 0, SEARCH_BAR_ROWS));
        query = text("Search emoji", 14, MUTED);
        query.setBackground(surface(ACTION_SURFACE));
        query.setGravity(Gravity.CENTER_VERTICAL);
        query.setPadding(dp(12), 0, dp(8), 0);
        query.setEllipsize(TextUtils.TruncateAt.END);
        addToolbarControl(toolbar, query, 0);
        addToolbarControl(toolbar, control("×", "Clear emoji search", v -> {
            if (session.clearQuery()) queryChanged(v);
        }), 38);
        addToolbarControl(toolbar, control("Browse", "Browse emoji", v -> changeMode(false, v)), 59);

        results = new EmojiStrip(context);
        LayoutParams resultsParams = new LayoutParams(MATCH_PARENT, dp(EMOJI_HEIGHT));
        resultsParams.topMargin = dp(4);
        searching.addView(results, resultsParams);
        noResults = text("No emoji found", 13, MUTED);
        noResults.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        searching.addView(noResults, new LayoutParams(resultsParams));
        LinearLayout keyboard = column();
        searching.addView(keyboard, new LayoutParams(MATCH_PARENT, 0, LETTERS.length));
        buildLetterRows(keyboard);

        LinearLayout footer = new LinearLayout(context);
        addView(footer, new LayoutParams(MATCH_PARENT, 0, BOTTOM_ROW_HEIGHT));
        alphabetButton = control("ABC", "Letters. Touch and hold for settings", v -> {
            if (!session.opened()) return;
            tick(v);
            alphabet.run();
        });
        alphabetButton.setOnLongClickListener(v -> {
            if (!session.opened()) return false;
            settings.run();
            return true;
        });
        // Inset the key face while keeping the full mode-key area tappable.
        alphabetButton.setBackground(new InsetDrawable(alphabetButton.getBackground(), dp(KEY_GAP)));
        footer.addView(alphabetButton, new LayoutParams(0, MATCH_PARENT, MODE_KEY_WIDTH));

        FrameLayout actions = new FrameLayout(context);
        actions.setPadding(0, dp(KEY_GAP), dp(6), dp(KEY_GAP));
        footer.addView(actions, new LayoutParams(0, MATCH_PARENT, KeyboardLayout.WIDTH - MODE_KEY_WIDTH));

        browseActions = new LinearLayout(context);
        actions.addView(browseActions, MATCH_PARENT, MATCH_PARENT);
        addToolbarControl(browseActions, control("Search emoji", "Search emoji", v -> changeMode(true, v)), 0);
        addToolbarControl(browseActions, control("⌫", "Delete from message", v -> {
            if (!session.opened() || session.searching()) return;
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            session.delete();
        }), 46);

        searchActions = new LinearLayout(context);
        actions.addView(searchActions, MATCH_PARENT, MATCH_PARENT);
        digitToggle = control("123", "Numbers for emoji search", v -> {
            if (!session.searching()) return;
            tick(v);
            setDigits(!digits);
        });
        addQueryKey(searchActions, digitToggle, 1.5f);
        addQueryKey(searchActions, control("space", "Space in emoji search", v -> type(' ', v)), 6);
        addQueryKey(searchActions, control("⌫", "Delete from emoji search", v -> {
            if (session.searching() && session.delete()) queryChanged(v);
        }), 1.5f);
        renderMode();
    }

    void open(boolean learn, boolean haptics) {
        session.open(learn);
        updatePreferences(learn, haptics);
        grid.setSelection(0);
        renderMode();
        loadCatalogue();
    }

    void close() {
        session.close();
        cancelPendingInputEvents();
        favourites.show(Collections.emptyList());
        results.show(Collections.emptyList());
        renderMode();
    }

    void updatePreferences(boolean learn, boolean haptics) {
        boolean learningChanged = learn != learns;
        learns = learn;
        this.haptics = haptics;
        alphabetButton.setHapticFeedbackEnabled(haptics);
        session.setLearning(learn);
        if (learningChanged && session.opened()) refreshFavourites();
    }

    void setSearchListener(Runnable listener) {
        searchListener = listener;
    }


    private void loadCatalogue() {
        if (loadingStarted) return;
        loadingStarted = true;
        Context context = getContext().getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        // Reading names and checking the system font for new sequences can take several frames.
        new Thread(() -> {
            try (InputStreamReader source = new InputStreamReader(
                    context.getAssets().open(ASSET), StandardCharsets.UTF_8)) {
                Paint font = new Paint();
                EmojiCatalogue full = EmojiCatalogue.read(source, font::hasGlyph);
                main.post(() -> {
                    catalogue = full;
                    rows.notifyDataSetChanged();
                    if (session.searching()) refreshSearch();
                    else if (session.opened()) refreshFavourites();
                });
            } catch (IOException ignored) {
                // The built-in catalogue also makes development builds usable without the asset.
            }
        }, "Kbd emoji catalogue").start();
    }

    private void renderMode() {
        boolean active = session.searching();
        browsing.setVisibility(active ? GONE : VISIBLE);
        searching.setVisibility(active ? VISIBLE : GONE);
        browseActions.setVisibility(active ? GONE : VISIBLE);
        searchActions.setVisibility(active ? VISIBLE : GONE);
        if (active) {
            setDigits(false);
            refreshSearch();
        } else {
            refreshFavourites();
        }
    }

    private void changeMode(boolean search, View source) {
        if (!session.opened() || session.searching() == search) return;
        tick(source);
        session.setSearching(search);
        renderMode();
        if (search) searchListener.run();
    }

    private void refreshFavourites() {
        boolean visible = session.opened() && learns;
        favouritesGroup.setVisibility(visible ? VISIBLE : GONE);
        List<EmojiCatalogue.Entry> items = new ArrayList<>();
        for (String glyph : session.favourites()) {
            EmojiCatalogue.Entry entry = catalogue.find(glyph);
            if (entry != null) items.add(entry);
            if (items.size() == MAX_FAVOURITES) break;
        }
        favourites.show(items);
        favourites.setVisibility(items.isEmpty() ? GONE : VISIBLE);
        favouritesHint.setVisibility(items.isEmpty() ? VISIBLE : GONE);
    }

    private void refreshSearch() {
        String text = session.query();
        query.setText(text.isEmpty() ? "Search emoji" : text);
        query.setContentDescription(text.isEmpty() ? "Emoji search query" : "Emoji search query: " + text);
        query.setTextColor(text.isEmpty() ? MUTED : LABEL);
        List<EmojiCatalogue.Entry> matches = catalogue.search(text);
        if (text.isEmpty() && matches.size() > INITIAL_RESULTS) {
            matches = matches.subList(0, INITIAL_RESULTS);
        }
        results.show(matches);
        results.setVisibility(matches.isEmpty() ? GONE : VISIBLE);
        noResults.setVisibility(matches.isEmpty() ? VISIBLE : GONE);
    }

    private void buildLetterRows(LinearLayout keyboard) {
        for (int rowIndex = 0; rowIndex < LETTERS.length; rowIndex++) {
            LinearLayout row = queryRow(keyboard);
            String letters = LETTERS[rowIndex];
            if (letters.length() < firstRow.length) {
                float inset = (firstRow.length - letters.length()) / 2f;
                addQueryKey(row, new View(getContext()), inset);
                addLetters(row, letters);
                addQueryKey(row, new View(getContext()), inset);
            } else {
                for (int i = 0; i < firstRow.length; i++) {
                    int column = i;
                    TextView key = queryKey(letters.charAt(i),
                        v -> type((digits ? DIGITS : LETTERS[0]).charAt(column), v));
                    firstRow[i] = key;
                    addQueryKey(row, key, 1);
                }
            }
        }
    }

    private void addLetters(LinearLayout row, String letters) {
        for (int i = 0; i < letters.length(); i++) {
            char letter = letters.charAt(i);
            addQueryKey(row, queryKey(letter, v -> type(letter, v)), 1);
        }
    }

    private void setDigits(boolean active) {
        digits = active;
        String labels = active ? DIGITS : LETTERS[0];
        for (int index = 0; index < firstRow.length; index++) {
            firstRow[index].setText(String.valueOf(labels.charAt(index)));
        }
        digitToggle.setText(active ? "qwe" : "123");
        digitToggle.setContentDescription(active ? "Letters for emoji search" : "Numbers for emoji search");
    }

    private void type(char letter, View key) {
        if (session.type(letter)) queryChanged(key);
    }

    private void queryChanged(View key) {
        tick(key);
        refreshSearch();
    }

    private void pick(EmojiCatalogue.Entry emoji, View cell) {
        if (!session.opened() || emoji == null) return;
        tick(cell);
        session.select(emoji.glyph);
        // Keep favourite buttons in place while the user may be tapping a sequence of emoji.
        if (session.opened() && learns && !session.searching() && favouritesHint.isShown()) {
            refreshFavourites();
        }
    }

    private void tick(View view) {
        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    private TextView control(String label, String description, OnClickListener action) {
        TextView button = text(label, 14, ACCENT);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setContentDescription(description);
        button.setBackground(ripple(ACTION_SURFACE));
        button.setFocusable(true);
        button.setOnClickListener(action);
        return button;
    }

    private TextView queryKey(char label, OnClickListener action) {
        TextView key = text(String.valueOf(label), 15, LABEL);
        key.setBackground(ripple(KEY_SURFACE));
        key.setFocusable(true);
        key.setOnClickListener(action);
        return key;
    }

    private void addToolbarControl(LinearLayout toolbar, TextView control, int width) {
        LayoutParams params = new LayoutParams(dp(width), MATCH_PARENT, width == 0 ? 1 : 0);
        if (toolbar.getChildCount() > 0) params.leftMargin = dp(KEY_GAP);
        toolbar.addView(control, params);
    }

    private LinearLayout queryRow(LinearLayout keyboard) {
        LinearLayout row = new LinearLayout(getContext());
        LayoutParams params = new LayoutParams(MATCH_PARENT, 0, 1);
        params.topMargin = dp(KEY_GAP);
        keyboard.addView(row, params);
        return row;
    }

    private void addQueryKey(LinearLayout row, View key, float weight) {
        LayoutParams params = new LayoutParams(0, MATCH_PARENT, weight);
        if (row.getChildCount() > 0) params.leftMargin = dp(KEY_GAP);
        row.addView(key, params);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(getContext());
        layout.setOrientation(VERTICAL);
        return layout;
    }

    private TextView text(String label, int size, int color) {
        TextView view = new TextView(getContext());
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine();
        view.setIncludeFontPadding(false);
        return view;
    }

    private void bindEmoji(TextView cell, EmojiCatalogue.Entry emoji) {
        cell.setText(emoji.glyph);
        cell.setContentDescription(emoji.name);
        cell.setTag(emoji);
    }

    private GradientDrawable surface(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(CORNER_RADIUS));
        return shape;
    }

    private RippleDrawable ripple(int color) {
        return new RippleDrawable(ColorStateList.valueOf(RIPPLE), surface(color), null);
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    private final class GridAdapter extends BaseAdapter {
        @Override public int getCount() {
            return catalogue.all().size();
        }

        @Override public EmojiCatalogue.Entry getItem(int position) {
            return catalogue.all().get(position);
        }

        @Override public long getItemId(int position) {
            return position;
        }

        @Override public View getView(int position, View recycled, ViewGroup parent) {
            TextView cell = (TextView) recycled;
            if (cell == null) {
                cell = text("", 24, LABEL);
                cell.setBackground(surface(KEY_SURFACE));
                cell.setLayoutParams(new AbsListView.LayoutParams(MATCH_PARENT, dp(EMOJI_HEIGHT)));
            }
            bindEmoji(cell, getItem(position));
            return cell;
        }
    }

    private final class EmojiStrip extends HorizontalScrollView {
        private final LinearLayout cells;
        private List<EmojiCatalogue.Entry> entries = Collections.emptyList();
        private int added;

        EmojiStrip(Context context) {
            super(context);
            setHorizontalScrollBarEnabled(false);
            setHorizontalFadingEdgeEnabled(true);
            setFadingEdgeLength(dp(12));
            cells = new LinearLayout(context);
            addView(cells, WRAP_CONTENT, MATCH_PARENT);
        }

        void show(List<EmojiCatalogue.Entry> next) {
            entries = next;
            added = 0;
            cells.removeAllViews();
            scrollTo(0, 0);
            appendPage();
        }

        @Override protected void onScrollChanged(int left, int top, int oldLeft, int oldTop) {
            super.onScrollChanged(left, top, oldLeft, oldTop);
            if (left + getWidth() >= cells.getWidth() - dp(EMOJI_WIDTH * 3)) appendPage();
        }

        private void appendPage() {
            int limit = Math.min(added + STRIP_PAGE_SIZE, entries.size());
            while (added < limit) {
                EmojiCatalogue.Entry emoji = entries.get(added++);
                TextView cell = text("", 24, LABEL);
                bindEmoji(cell, emoji);
                cell.setBackground(ripple(KEY_SURFACE));
                cell.setFocusable(true);
                cell.setOnClickListener(v -> pick(emoji, v));
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(EMOJI_WIDTH), MATCH_PARENT);
                if (cells.getChildCount() > 0) params.leftMargin = dp(KEY_GAP);
                cells.addView(cell, params);
            }
        }
    }
}
