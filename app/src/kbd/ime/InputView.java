package kbd.ime;

import android.content.Context;
import android.content.res.Configuration;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.widget.LinearLayout;

final class InputView extends LinearLayout {
    private static final int NAVIGATION_BARS = WindowInsets.Type.navigationBars();
    private static final int SYSTEM_BARS = WindowInsets.Type.systemBars();
    private static final int VISIBLE_SYSTEM_EDGES = SYSTEM_BARS | WindowInsets.Type.displayCutout();
    private final WindowManager windowManager;
    private final int[] position = new int[2];
    private final Runnable updateClearance = this::updateClearance;
    private final ViewTreeObserver.OnGlobalLayoutListener layoutListener = this::scheduleUpdate;
    private WindowInsets dispatchedInsets;
    private WindowMetrics metrics;

    InputView(Context context, WindowManager windowManager) {
        super(context);
        this.windowManager = windowManager;
        setOrientation(VERTICAL);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnGlobalLayoutListener(layoutListener);
        requestApplyInsets();
    }

    @Override protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnGlobalLayoutListener(layoutListener);
        removeCallbacks(updateClearance);
        dispatchedInsets = null;
        metrics = null;
        super.onDetachedFromWindow();
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        dispatchedInsets = insets;
        metrics = null;
        scheduleUpdate();
        return super.onApplyWindowInsets(insets);
    }

    @Override protected void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        metrics = null;
        scheduleUpdate();
    }

    private void scheduleUpdate() {
        removeCallbacks(updateClearance);
        post(updateClearance);
    }

    private void updateClearance() {
        if (!isAttachedToWindow() || !isLaidOut() || !isShown()) return;
        if (metrics == null) metrics = windowManager.getCurrentWindowMetrics();
        // Framework IME views can consume navigation insets before dispatch reaches the input view.
        int navigation = Math.max(bottom(dispatchedInsets), rootNavigationBottom());
        navigation = Math.max(navigation, bottom(metrics.getWindowInsets()));
        getLocationOnScreen(position);
        int inputBottom = position[1] + getHeight();
        int required = BottomClearance.required(metrics.getBounds().bottom, inputBottom, navigation);
        if (required != getPaddingBottom()) {
            setPadding(getPaddingLeft(), getPaddingTop(), getPaddingRight(), required);
        }
    }

    private static int bottom(WindowInsets insets) {
        return insets == null ? 0 : insets.getInsets(NAVIGATION_BARS).bottom;
    }

    private int rootNavigationBottom() {
        WindowInsets insets = getRootWindowInsets();
        if (insets == null) return 0;
        // Embedded IME navigation buttons also use the visible system edge, capped at the stable bar.
        int embedded = Math.min(insets.getInsets(VISIBLE_SYSTEM_EDGES).bottom,
            insets.getInsetsIgnoringVisibility(SYSTEM_BARS).bottom);
        return Math.max(bottom(insets), embedded);
    }
}
