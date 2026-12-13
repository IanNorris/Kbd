package kbd.keys;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import java.util.Locale;

final class KeyboardDrawing {
    private static final int BACKGROUND = 0xFF10192B;
    private static final int KEY_SURFACE = 0xFF19263D;
    private static final int ACTION_SURFACE = 0xFF223753;
    private static final int PRESSED_SURFACE = 0xFF304F76;
    private static final int LABEL = 0xFFF5F8FF;
    private static final int ACCENT = 0xFFBBD8FF;
    private static final int GESTURE_HINT = 0xFFA9C0DA;
    private static final int DIAGNOSTIC = 0xB87EC9FF;
    private static final float CARD_INSET = 0.055f;
    private static final float CARD_RADIUS = 0.16f;
    private static final float LABEL_SIZE = 0.52f;
    private static final float ACTION_LABEL_SIZE = 0.39f;
    private static final float GESTURE_HINT_SIZE = 0.27f;
    private static final float HOLD_HINT_X = 0.73f;
    private static final float GESTURE_HINT_LEFT = 0.24f;
    private static final float GESTURE_HINT_CENTER = 0.5f;
    private static final float GESTURE_HINT_RIGHT = 0.76f;
    private static final float GESTURE_HINT_TOP = 0.23f;
    private static final float GESTURE_HINT_BOTTOM = 0.77f;
    private static final Typeface FACE = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Path boundaries;
    private float cellWidth;
    private float rowHeight;
    private float cellSize;

    KeyboardDrawing() {
        paint.setTypeface(FACE);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    void invalidateBoundaries() {
        boundaries = null;
    }

    void draw(Canvas canvas, KeyboardView view, KeyboardTouches touches) {
        cellWidth = (float) view.getWidth() / KeyboardLayout.WIDTH;
        rowHeight = (float) view.getHeight() / KeyboardLayout.HEIGHT;
        cellSize = Math.min(cellWidth, rowHeight);
        if (cellSize <= 0) return;
        canvas.drawColor(BACKGROUND);
        String periodPreview = touches.periodPreview();
        for (KeyboardLayout.Key key : view.keys()) {
            String preview = KeyboardLayout.PERIOD.equals(key.code) ? periodPreview : null;
            key(canvas, view, key, !view.training() && touches.pressed(key), preview);
        }
        if (view.diagnostic()) diagnostic(canvas, view);
        KeyboardPicker picker = touches.picker();
        if (picker != null) picker(canvas, picker);
    }

    private void key(Canvas canvas, KeyboardView view, KeyboardLayout.Key key, boolean pressed,
            String preview) {
        boolean action = action(key.code);
        boolean active = KeyboardLayout.SHIFT.equals(key.code) && view.shifted();
        float inset = cellSize * CARD_INSET;
        card(canvas, key.left * cellWidth + inset, key.row * rowHeight + inset,
            key.right * cellWidth - inset, (key.row + 1) * rowHeight - inset,
            pressed || active || preview != null ? PRESSED_SURFACE : action ? ACTION_SURFACE : KEY_SURFACE);
        String label = preview == null ? label(view.mode(), key.code, view.shifted()) : preview;
        text(canvas, label, (key.left + key.right) * cellWidth / 2,
            (key.row + 0.5f) * rowHeight, action || preview != null ? ACCENT : LABEL,
            cellSize * (action ? ACTION_LABEL_SIZE : LABEL_SIZE));
        if (!view.training() && preview == null) hints(canvas, view.mode(), key);
    }

    private void hints(Canvas canvas, KeyboardLayout.Mode mode, KeyboardLayout.Key key) {
        if (KeyboardLayout.PERIOD.equals(key.code)) {
            hint(canvas, key, "↑'", GESTURE_HINT_CENTER, GESTURE_HINT_TOP);
            hint(canvas, key, "↓,", GESTURE_HINT_CENTER, GESTURE_HINT_BOTTOM);
            hint(canvas, key, "←!", GESTURE_HINT_LEFT, GESTURE_HINT_CENTER);
            hint(canvas, key, "?→", GESTURE_HINT_RIGHT, GESTURE_HINT_CENTER);
        } else if (mode == KeyboardLayout.Mode.LETTERS) {
            String symbol = KeyboardLayout.holdHint(key.code);
            if (symbol != null) hint(canvas, key, symbol, HOLD_HINT_X, GESTURE_HINT_TOP);
        }
    }

    private void hint(Canvas canvas, KeyboardLayout.Key key, String label,
            float horizontal, float vertical) {
        float x = (key.left + (key.right - key.left) * horizontal) * cellWidth;
        text(canvas, label, x, (key.row + vertical) * rowHeight,
            GESTURE_HINT, cellSize * GESTURE_HINT_SIZE);
    }

    private void picker(Canvas canvas, KeyboardPicker picker) {
        card(canvas, picker.left * cellWidth, picker.top * rowHeight,
            (picker.left + picker.width()) * cellWidth, picker.bottom() * rowHeight, ACTION_SURFACE);
        int selected = picker.highlightedChoice();
        for (int index = 0; index < picker.choices.length; index++) {
            float x = picker.centerOf(index) * cellWidth;
            float y = (picker.top + picker.bottom()) * rowHeight / 2;
            if (index == selected) {
                float half = cellSize * LABEL_SIZE;
                card(canvas, x - half, y - half, x + half, y + half, PRESSED_SURFACE);
            }
            text(canvas, picker.choices[index], x, y, LABEL, cellSize * LABEL_SIZE);
        }
    }

    private void card(Canvas canvas, float left, float top, float right, float bottom, int color) {
        paint.setColor(color);
        float radius = cellSize * CARD_RADIUS;
        canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);
    }

    private void text(Canvas canvas, String label, float x, float y, int color, float size) {
        paint.setColor(color);
        paint.setTextSize(size);
        canvas.drawText(label, x, y - (paint.ascent() + paint.descent()) / 2, paint);
    }

    private void diagnostic(Canvas canvas, KeyboardView view) {
        if (boundaries == null) boundaries = KeyboardBoundaries.sample(view);
        canvas.save();
        canvas.scale(cellWidth, rowHeight);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(0);
        paint.setColor(DIAGNOSTIC);
        canvas.drawPath(boundaries, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.restore();
    }

    private static boolean action(String code) {
        switch (code) {
            case KeyboardLayout.SHIFT:
            case KeyboardLayout.BACKSPACE:
            case KeyboardLayout.MODE:
            case KeyboardLayout.SYMBOL_PAGE:
            case KeyboardLayout.SETTINGS:
            case KeyboardLayout.ENTER:
            case KeyboardLayout.SPACE:
                return true;
            default:
                return false;
        }
    }

    private static String label(KeyboardLayout.Mode mode, String code, boolean shifted) {
        switch (code) {
            case KeyboardLayout.SHIFT: return shifted ? "⬆" : "⇧";
            case KeyboardLayout.BACKSPACE: return "⌫";
            case KeyboardLayout.MODE: return mode == KeyboardLayout.Mode.LETTERS ? code : "☺";
            case KeyboardLayout.SYMBOL_PAGE: return mode == KeyboardLayout.Mode.SYMBOLS ? "2/2" : "1/2";
            case KeyboardLayout.SETTINGS: return "⚙";
            case KeyboardLayout.SPACE: return "space";
            case KeyboardLayout.ENTER: return "↵";
            default: return shifted ? code : code.toLowerCase(Locale.ROOT);
        }
    }
}
