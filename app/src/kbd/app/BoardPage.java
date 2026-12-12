package kbd.app;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import kbd.keys.KeyboardView;
import static android.view.ViewGroup.LayoutParams.*;

/** The preview and the guided trials use the same bottom origin as the IME. */
final class BoardPage {
    private static final int PADDING_DP = 18;
    final LinearLayout page;
    final LinearLayout content;
    final KeyboardView board;
    private final Ui ui;
    private final View gap;

    BoardPage(Setup activity) {
        ui = new Ui(activity);
        page = ui.stack();
        content = ui.stack();
        int pad = ui.dp(PADDING_DP);
        content.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(content);
        page.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        board = new KeyboardView(activity);
        board.setTraining(true);
        page.addView(board);
        gap = new View(activity);
        page.addView(gap);
    }

    void resize(int row, int bottom) { ui.sizeBoard(board, gap, row, bottom); }
}
