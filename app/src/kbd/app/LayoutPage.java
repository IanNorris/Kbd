package kbd.app;

import android.content.ComponentName;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.DateFormat;
import java.util.Date;
import kbd.ime.KeyboardService;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Entry point for Android setup, fitting, and choosing a saved layout. */
final class LayoutPage {
    private static final int PAGE_INSET_DP = 22;
    private static final int SECTION_GAP_DP = 24;
    private static final int ACTION_GAP_DP = 8;
    private static final int ACTION_HEIGHT_DP = 48;
    private static final float DISABLED_ALPHA = 0.45f;
    private final Setup activity;
    private final Profile profile;
    private final Ui ui;

    LayoutPage(Setup activity, Profile profile) {
        this.activity = activity;
        this.profile = profile;
        ui = new Ui(activity);
    }

    void show() {
        showAt(0);
    }

    private void showAt(int scrollY) {
        ScrollView scroll = new ScrollView(activity);
        LinearLayout body = ui.stack();
        int inset = ui.dp(PAGE_INSET_DP);
        body.setPadding(inset, inset, inset, inset);
        scroll.addView(body);
        Runnable returnHere = () -> showAt(scroll.getScrollY());
        addHeader(body);
        addAndroidSetup(body, scroll, returnHere);
        addFitting(body, returnHere);
        addControls(body, returnHere);
        addHistory(body, returnHere);
        activity.show(scroll);
        activity.onPageBack(activity::home);
        if (scrollY > 0) scroll.post(() -> scroll.scrollTo(0, scrollY));
    }

    private void addHeader(LinearLayout body) {
        LinearLayout header = ui.line();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(action("Back", false, activity::home), WRAP_CONTENT, WRAP_CONTENT);
        LinearLayout.LayoutParams title = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        title.setMarginStart(ui.dp(PAGE_INSET_DP));
        header.addView(heading("Layouts", 32), title);
        ui.add(body, header, 0);
    }

    private void addAndroidSetup(LinearLayout body, ScrollView scroll, Runnable back) {
        ui.add(body, heading("Android keyboard", 20), SECTION_GAP_DP);
        String enableTitle = "Enable Kbd in Android";
        String chooseTitle = "Choose Kbd as the keyboard";
        Button enable = action(enableTitle, false, activity::enableKeyboard);
        Button choose = action(chooseTitle, false, activity::chooseKeyboard);
        ui.add(body, enable, ACTION_GAP_DP);
        ui.add(body, choose, ACTION_GAP_DP);
        ui.add(body, action("Preview without enabling", false,
            () -> new Sandbox(activity, profile, back).start()), ACTION_GAP_DP);

        Runnable refresh = () -> {
            String enabledId = enabledKeyboardId();
            boolean enabled = enabledId != null;
            boolean selected = enabled && enabledId.equals(Settings.Secure.getString(
                activity.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD));
            setComplete(enable, enableTitle, enabled);
            setComplete(choose, chooseTitle, selected);
            setAvailable(choose, enabled);
        };
        refresh.run();
        // The system picker can close without calling Activity.onResume.
        ViewTreeObserver.OnWindowFocusChangeListener windowFocus = focused -> {
            if (focused) refresh.run();
        };
        scroll.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {
                view.getViewTreeObserver().addOnWindowFocusChangeListener(windowFocus);
            }

            @Override public void onViewDetachedFromWindow(View view) {
                view.getViewTreeObserver().removeOnWindowFocusChangeListener(windowFocus);
            }
        });
    }

    private String enabledKeyboardId() {
        InputMethodManager keyboard = activity.getSystemService(InputMethodManager.class);
        ComponentName service = new ComponentName(activity, KeyboardService.class);
        for (InputMethodInfo method : keyboard.getEnabledInputMethodList()) {
            if (service.equals(method.getComponent())) return method.getId();
        }
        return null;
    }

    private void addFitting(LinearLayout body, Runnable back) {
        ui.add(body, heading("Fit and practise", 20), SECTION_GAP_DP);
        ui.add(body, ui.label("Fit the keyboard to your grip, then practise to teach Kbd where your thumbs land.",
            15, Ui.MUTED), 4);
        ui.add(body, step("Start grip calibration", profile.gripComplete(), true,
            () -> new Anchors(activity, profile, back).start()), ACTION_GAP_DP);
        ui.add(body, step("Practise at current height", profile.practiceComplete(false), false,
            () -> new Guided(activity, profile, back, profile.row(), profile.gap()).start()), ACTION_GAP_DP);
        ui.add(body, step("Refine Shift and inner keys", profile.practiceComplete(true), false,
            () -> Guided.refine(activity, profile, back).start()), ACTION_GAP_DP);
    }

    private void addControls(LinearLayout body, Runnable back) {
        ui.add(body, heading("Layout controls", 20), SECTION_GAP_DP);
        ui.add(body, action("Adjust height and bottom gap", false,
            () -> new Geometry(activity, profile, back).manual()), ACTION_GAP_DP);
        ui.add(body, activity.setting("Show touch boundaries", profile.diagnostic(), profile::setDiagnostic), 0);
        ui.add(body, activity.setting("Comma key left of Space", profile.commaLeftOfSpace(),
            profile::setCommaLeftOfSpace), 0);
        ui.add(body, activity.setting("Haptic feedback on every key", profile.keyHaptics(),
            profile::setKeyHaptics), 0);
        ui.add(body, ui.label("Delete always gives feedback when Android haptics are enabled.",
            14, Ui.MUTED), 0);
        ui.add(body, action("Long-press delay", false,
            () -> new HoldTimingDialog(activity, profile).show()), ACTION_GAP_DP);
    }

    private void addHistory(LinearLayout body, Runnable refresh) {
        ui.add(body, heading("Layout history", 20), SECTION_GAP_DP);
        int current = profile.current();
        String title = current == 0 ? "Original layout" : "Layout " + current + " · "
            + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(profile.date()));
        ui.add(body, ui.label(title, 17, Ui.TEXT), 8);
        ui.add(body, ui.label(profile.row() + " dp rows · " + profile.gap() + " dp gap · "
            + profile.model().samples() + " samples", 14, Ui.MUTED), 4);
        if (profile.count() > 0) {
            LinearLayout actions = ui.line();
            ui.equal(actions, historyStep("Previous", current - 1, refresh));
            ui.equal(actions, historyStep("Next", current + 1, refresh));
            ui.add(body, actions, ACTION_GAP_DP);
        }
    }

    private Button historyStep(String title, int index, Runnable refresh) {
        Button button = action(title, false, () -> {
            profile.select(index);
            refresh.run();
        });
        setAvailable(button, index >= 0 && index <= profile.count());
        return button;
    }

    private TextView heading(String title, int size) {
        TextView view = ui.label(title, size, Ui.TEXT);
        view.setAccessibilityHeading(true);
        return view;
    }

    private Button action(String title, boolean primary, Runnable onClick) {
        Button button = ui.button(title, primary, onClick);
        button.setMinHeight(ui.dp(ACTION_HEIGHT_DP));
        return button;
    }

    private Button step(String title, boolean done, boolean primary, Runnable onClick) {
        Button button = action(title, primary, onClick);
        setComplete(button, title, done);
        return button;
    }

    private static void setComplete(Button button, String title, boolean done) {
        button.setText(done ? "✓  " + title : title);
        button.setContentDescription(title);
        button.setStateDescription(done ? "Complete" : "Incomplete");
    }

    private static void setAvailable(Button button, boolean available) {
        button.setEnabled(available);
        button.setAlpha(available ? 1f : DISABLED_ALPHA);
    }
}
