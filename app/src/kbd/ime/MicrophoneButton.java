package kbd.ime;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.widget.Button;
import kbd.app.Ui;

final class MicrophoneButton extends View {
    private static final int ICON_DP = 24;
    private static final int FACE_INSET_DP = 6;
    private static final float ICON_STROKE = 2f;
    private static final int RIPPLE = 0x448fc4ff;

    enum State {
        READY("Voice typing", "", Ui.PANEL, Ui.BLUE),
        LISTENING("Stop listening", "Listening…", Ui.MINT, Ui.INK),
        FINISHING("Cancel voice typing", "Finishing…", Ui.BLUE, Ui.INK);

        final String action;
        final String status;
        final int surface;
        final int icon;

        State(String action, String status, int surface, int icon) {
            this.action = action;
            this.status = status;
            this.surface = surface;
            this.icon = icon;
        }
    }

    private final GradientDrawable face = new GradientDrawable();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float iconPixels;
    private State state;

    MicrophoneButton(Context context) {
        super(context);
        Ui ui = new Ui(context);
        iconPixels = ui.dp(ICON_DP);
        paint.setStrokeWidth(ICON_STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        face.setShape(GradientDrawable.OVAL);
        setBackground(new InsetDrawable(new RippleDrawable(ColorStateList.valueOf(RIPPLE),
            face, null), ui.dp(FACE_INSET_DP)));
        setFocusable(true);
        setState(State.READY);
    }

    void setState(State state) {
        if (this.state == state) return;
        this.state = state;
        face.setColor(state.surface);
        setContentDescription(state.action);
        setTooltipText(state.action);
        invalidate();
    }

    @Override public CharSequence getAccessibilityClassName() {
        return Button.class.getName();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.save();
        canvas.translate((getWidth() - iconPixels) / 2, (getHeight() - iconPixels) / 2);
        canvas.scale(iconPixels / ICON_DP, iconPixels / ICON_DP);
        paint.setColor(state.icon);
        switch (state) {
            case READY:
                drawMic(canvas);
                break;
            case LISTENING:
                paint.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(6, 6, 18, 18, 2, 2, paint);
                break;
            case FINISHING:
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawLine(7, 7, 17, 17, paint);
                canvas.drawLine(17, 7, 7, 17, paint);
                break;
        }
        canvas.restore();
    }

    private void drawMic(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(9, 3, 15, 14, 3, 3, paint);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawArc(5, 4, 19, 18, 0, 180, false, paint);
        canvas.drawLine(12, 18, 12, 21, paint);
        canvas.drawLine(9, 21, 15, 21, paint);
    }
}
