package git.artdeell.mojo.input.handleview;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Window;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import git.artdeell.mojo.input.ControlData;
import git.artdeell.mojo.utils.KeycodeUtils;

/**
 * ASTRA: edit the key sequence of one control button. A button can send up to 12 keys. For every key there is a
 * delay (ms after the button is pressed) and a hold time (ms the key stays down, 0 = until the button is released).
 * Two keys with the same code and different delays give a double click, for example right click at 0 ms with a
 * hold of 40 ms, and right click again at 120 ms. Changes are written to the button at once.
 */
public class AstraKeySequenceDialog extends Dialog {
    private static final int BG = 0xFF16181C;
    private static final int STROKE = 0xFF34373F;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int DIM = 0xFF96A2B0;
    private static final int ACCENT = 0xFF1BD96A;
    private static final int ON_ACCENT = 0xFF0B0D10;

    private final ControlData mData;
    private final ArrayAdapter<String> mAdapter;
    private final int mSpecialCount;
    private final Runnable mOnClose;

    public AstraKeySequenceDialog(Context context, ControlData data, ArrayAdapter<String> adapter,
                                  int specialCount, Runnable onClose) {
        super(context);
        mData = data;
        mAdapter = adapter;
        mSpecialCount = specialCount;
        mOnClose = onClose;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        Context context = getContext();
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable background = new GradientDrawable();
        background.setColor(BG);
        background.setCornerRadius(dp(18));
        background.setStroke(dp(1), STROKE);
        root.setBackground(background);

        TextView title = new TextView(context);
        title.setText("Key sequence");
        title.setTextColor(TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        root.addView(title);

        TextView help = new TextView(context);
        help.setText("Up to 12 keys. Delay is the time in ms after the button is pressed before the key goes down. "
                + "Hold is how long the key stays down in ms, and 0 means until the button is released. "
                + "For a double click, add the same mouse key twice with a hold time and a later delay.");
        help.setTextColor(DIM);
        help.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams helpParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        helpParams.setMargins(0, dp(4), 0, dp(10));
        root.addView(help, helpParams);

        LinearLayout header = row(context);
        header.addView(label(context, "#", 26, false));
        header.addView(label(context, "Key", 0, true));
        header.addView(label(context, "Delay ms", 72, false));
        header.addView(label(context, "Hold ms", 72, false));
        root.addView(header);

        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < ControlData.MAX_KEYS; i++) list.addView(buildRow(context, i));
        ScrollView scroll = new ScrollView(context);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView close = new TextView(context);
        close.setText("Done");
        close.setGravity(Gravity.CENTER);
        close.setTextColor(ON_ACCENT);
        close.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        close.setTypeface(close.getTypeface(), android.graphics.Typeface.BOLD);
        GradientDrawable button = new GradientDrawable();
        button.setColor(ACCENT);
        button.setCornerRadius(dp(14));
        close.setBackground(button);
        close.setOnClickListener(v -> dismiss());
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        closeParams.setMargins(0, dp(10), 0, 0);
        root.addView(close, closeParams);

        setContentView(root);
        Window window = getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            int width = (int) Math.min(context.getResources().getDisplayMetrics().widthPixels * 0.9f, dp(520));
            int height = (int) (context.getResources().getDisplayMetrics().heightPixels * 0.92f);
            window.setLayout(width, height);
        }
        setOnDismissListener(d -> {
            if (mOnClose != null) mOnClose.run();
        });
    }

    private LinearLayout buildRow(Context context, int index) {
        LinearLayout row = row(context);
        row.setPadding(0, dp(3), 0, dp(3));

        row.addView(label(context, String.valueOf(index + 1), 26, false));

        // The key is chosen in the grouped key picker
        TextView keyView = new TextView(context);
        keyView.setGravity(Gravity.CENTER_VERTICAL);
        keyView.setTextColor(TEXT);
        keyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        keyView.setPadding(dp(12), 0, dp(12), 0);
        GradientDrawable keyBackground = new GradientDrawable();
        keyBackground.setColor(0xFF202328);
        keyBackground.setCornerRadius(dp(12));
        keyView.setBackground(keyBackground);
        keyView.setText(keyLabel(mData.getKeycodeAt(index)));
        keyView.setOnClickListener(v -> new AstraKeyPickerDialog(getContext(), mAdapter, mSpecialCount,
                mData.getKeycodeAt(index), keycode -> {
                    mData.setKeycodeAt(index, keycode);
                    keyView.setText(keyLabel(keycode));
                }).show());
        LinearLayout.LayoutParams keyParams = new LinearLayout.LayoutParams(0, dp(40), 1f);
        keyParams.setMargins(0, 0, dp(6), 0);
        row.addView(keyView, keyParams);

        row.addView(numberField(context, mData.getDelayAt(index), value -> mData.setDelayAt(index, value)));
        row.addView(numberField(context, mData.getHoldAt(index), value -> mData.setHoldAt(index, value)));
        return row;
    }

    private interface IntListener {
        void onValue(int value);
    }

    private EditText numberField(Context context, int initial, IntListener listener) {
        EditText field = new EditText(context);
        field.setInputType(InputType.TYPE_CLASS_NUMBER);
        field.setSingleLine(true);
        field.setText(String.valueOf(initial));
        field.setTextColor(TEXT);
        field.setGravity(Gravity.CENTER);
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                int value = 0;
                try {
                    value = Math.min(60000, Integer.parseInt(s.toString().trim()));
                } catch (NumberFormatException ignored) {
                    // An empty box means 0
                }
                listener.onValue(value);
            }
        });
        field.setLayoutParams(new LinearLayout.LayoutParams(dp(72), dp(44)));
        return field;
    }

    private LinearLayout row(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private TextView label(Context context, String text, int widthDp, boolean stretch) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextColor(DIM);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        view.setGravity(stretch ? Gravity.START : Gravity.CENTER);
        view.setLayoutParams(stretch
                ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                : new LinearLayout.LayoutParams(dp(widthDp), ViewGroup.LayoutParams.WRAP_CONTENT));
        return view;
    }

    /** The readable name of a key code, "None" for an empty slot. Same index conversion as the button editor. */
    private String keyLabel(int keycode) {
        if (keycode == 0) return "None";
        int position = keycode < 0 ? keycode + mSpecialCount : KeycodeUtils.getIndexByValue(keycode) + mSpecialCount;
        String name = position >= 0 && position < mAdapter.getCount() ? mAdapter.getItem(position) : null;
        return name == null ? String.valueOf(keycode) : AstraKeyPickerDialog.labelFor(name, keycode);
    }

    private int dp(float value) {
        return (int) (value * getContext().getResources().getDisplayMetrics().density + 0.5f);
    }
}
