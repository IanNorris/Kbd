package demo.kbd.editor;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;

/** An empty field for filming. All predictions and input come from the installed IME. */
public final class Editor extends Activity {
    private static final int INK = 0xff18263e;
    private static final int MINT = 0xffaff5da;
    private static final int INSET = 46;
    private static final int TYPE_SIZE = 26;
    EditText field;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        field = new EditText(this);
        String mode = getIntent().getStringExtra("mode");
        int variation = "email".equals(mode) ? InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            : "web".equals(mode) ? InputType.TYPE_TEXT_VARIATION_URI
            : "password".equals(mode) ? InputType.TYPE_TEXT_VARIATION_PASSWORD
            : InputType.TYPE_TEXT_FLAG_MULTI_LINE;
        field.setInputType(InputType.TYPE_CLASS_TEXT | variation);
        field.setTypeface(Typeface.MONOSPACE);
        field.setTextSize(TYPE_SIZE);
        field.setTextColor(MINT);
        field.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        field.setBackgroundColor(INK);
        field.setPadding(INSET, INSET, INSET, INSET);
        setContentView(field);
        field.requestFocus();
    }
}
