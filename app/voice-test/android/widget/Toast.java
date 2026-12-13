package android.widget;

import android.content.Context;

public class Toast {
    public static final int LENGTH_LONG = 1;
    private final Context context;
    private final String text;

    private Toast(Context context, String text) {
        this.context = context;
        this.text = text;
    }

    public static Toast makeText(Context context, String text, int duration) {
        return new Toast(context, text);
    }

    public void show() {
        context.toasts.add(text);
    }
}
