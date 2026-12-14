package kbd.app;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import static android.view.ViewGroup.LayoutParams.*;

public final class Ui {
    public static final int INK = 0xff10192b, PAPER = 0xff0b1220, TEXT = 0xfff0f5ff,
        MUTED = 0xffb3c2da, BLUE = 0xff98c4ff, MINT = 0xffa1e8d3, PANEL = 0xff1c2c44;
    public static final int STRIP_DP = 48;
    private static final int PANEL_RADIUS_DP = 14;
    private static final int DIVIDER_COLOR = 0xff26344b;
    private static final int ROW_COUNT = 5;
    private final Context context;

    public Ui(Context context) { this.context = context; }

    public int dp(int value) {
        return Math.round(context.getResources().getDisplayMetrics().density * value);
    }

    public LinearLayout stack() { return layout(LinearLayout.VERTICAL); }
    public LinearLayout line() { return layout(LinearLayout.HORIZONTAL); }

    LinearLayout panel(int insetDp) {
        LinearLayout panel = stack();
        int inset = dp(insetDp);
        panel.setPadding(inset, inset, inset, inset);
        GradientDrawable background = new GradientDrawable();
        background.setColor(INK);
        background.setCornerRadius(dp(PANEL_RADIUS_DP));
        panel.setBackground(background);
        panel.setClipToOutline(true);
        return panel;
    }

    void divider(LinearLayout body, int insetDp) {
        View rule = new View(context);
        rule.setBackgroundColor(DIVIDER_COLOR);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, dp(1));
        params.leftMargin = params.rightMargin = dp(insetDp);
        body.addView(rule, params);
    }

    private LinearLayout layout(int orientation) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(orientation);
        return layout;
    }

    public TextView label(String text, int size, int color) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    public Button button(String text, boolean primary, Runnable action) {
        Button button = new Button(context);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(8), dp(6), dp(8), dp(6));
        button.setTextColor(primary ? INK : TEXT);
        GradientDrawable face = new GradientDrawable();
        face.setColor(primary ? BLUE : PANEL);
        face.setCornerRadius(dp(14));
        button.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x448fc4ff), face, null));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    public void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.topMargin = dp(top);
        parent.addView(child, params);
    }

    public void equal(LinearLayout parent, View child) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, MATCH_PARENT, 1);
        if (parent.getChildCount() > 0) params.leftMargin = dp(6);
        parent.addView(child, params);
    }

    public void sizeBoard(View keyboard, View spacer, int row, int gap) {
        int screen = context.getResources().getDisplayMetrics().heightPixels;
        // Short windows still need room for the editor and the suggestion strip.
        int available = Math.max(1, Math.round(screen * 0.70f) - dp(STRIP_DP));
        int height = Math.min(dp(row * ROW_COUNT), available);
        keyboard.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, height));
        spacer.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, Math.min(dp(gap), available - height)));
    }
}
