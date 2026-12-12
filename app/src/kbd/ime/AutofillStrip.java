package kbd.ime;

import android.content.Context;
import android.os.Bundle;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InlineSuggestion;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.view.inputmethod.InlineSuggestionsResponse;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.inline.InlineContentView;
import android.widget.inline.InlinePresentationSpec;
import androidx.autofill.inline.UiVersions;
import androidx.autofill.inline.v1.InlineSuggestionUi;
import java.util.Collections;
import java.util.List;
import kbd.app.Ui;

public final class AutofillStrip extends FrameLayout {
    private static final int MAX_CHIP_WIDTH_DP = 260;
    private static final int MAX_SUGGESTIONS = 8;
    private static final int CHIP_GAP_DP = 4;
    private static final Size CONTENT_SIZE = new Size(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);

    private final View normalStrip;
    private final LinearLayout inlineStrip;
    private final HorizontalScrollView scroll;
    private final LinearLayout suggestions;
    private final LinearLayout pinned;
    private final int height;
    private int generation;

    public AutofillStrip(Context context, View normalStrip) {
        super(context);
        this.normalStrip = normalStrip;
        height = new Ui(context).dp(Ui.STRIP_DP);
        addView(normalStrip, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        inlineStrip = horizontal(context);
        addView(inlineStrip, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        scroll = new HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        inlineStrip.addView(scroll, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1));

        suggestions = horizontal(context);
        scroll.addView(suggestions, new FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT,
            LayoutParams.MATCH_PARENT));
        pinned = horizontal(context);
        inlineStrip.addView(pinned, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,
            LayoutParams.MATCH_PARENT));
        inlineStrip.setVisibility(GONE);
    }

    public static InlineSuggestionsRequest request(Context context) {
        Ui ui = new Ui(context);
        int height = ui.dp(Ui.STRIP_DP);
        int width = ui.dp(MAX_CHIP_WIDTH_DP);
        Bundle style = UiVersions.newStylesBuilder()
            .addStyle(InlineSuggestionUi.newStyleBuilder().build()).build();
        InlinePresentationSpec spec = new InlinePresentationSpec.Builder(
            new Size(0, 0), new Size(width, height)).setStyle(style).build();
        return new InlineSuggestionsRequest.Builder(Collections.singletonList(spec))
            .setMaxSuggestionCount(MAX_SUGGESTIONS).build();
    }

    public boolean show(InlineSuggestionsResponse response) {
        clear();
        List<InlineSuggestion> items = response.getInlineSuggestions();
        int responseGeneration = generation;
        for (InlineSuggestion item : items) {
            FrameLayout slot = reserveSlot(item);
            item.inflate(getContext(), CONTENT_SIZE, getContext().getMainExecutor(),
                content -> showContent(responseGeneration, slot, content));
        }
        return !items.isEmpty();
    }

    public void clear() {
        // Provider content arrives asynchronously and may outlive the focused field.
        generation++;
        inlineStrip.setVisibility(GONE);
        suggestions.removeAllViews();
        pinned.removeAllViews();
        scroll.scrollTo(0, 0);
        normalStrip.setVisibility(VISIBLE);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int fixedHeight = resolveSize(height, heightMeasureSpec);
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(fixedHeight, MeasureSpec.EXACTLY));
    }

    @Override
    protected void onDetachedFromWindow() {
        clear();
        super.onDetachedFromWindow();
    }

    private FrameLayout reserveSlot(InlineSuggestion item) {
        FrameLayout slot = new FrameLayout(getContext());
        slot.setVisibility(GONE);
        LinearLayout container = item.getInfo().isPinned() ? pinned : suggestions;
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        params.setMarginEnd(new Ui(getContext()).dp(CHIP_GAP_DP));
        container.addView(slot, params);
        return slot;
    }

    private void showContent(int responseGeneration, FrameLayout slot, InlineContentView content) {
        if (responseGeneration != generation || content == null) return;
        slot.addView(content, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        slot.setVisibility(VISIBLE);
        normalStrip.setVisibility(INVISIBLE);
        inlineStrip.setVisibility(VISIBLE);
    }

    private static LinearLayout horizontal(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

}
