package git.artdeell.mojo.game;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * ASTRA: the menu on the right side while the control map is being edited (Add button, Save, Leave editor...).
 * It has the same look as the menu of the game, instead of the plain list of the old drawer.
 */
public class AstraEditorPanel extends LinearLayout {
    public interface Listener {
        void onAction(int position);
    }

    private static final int BG = 0xF216181C;
    private static final int STROKE = 0xFF34373F;
    private static final int ROW = 0xFF202328;
    private static final int ROW_PRESSED = 0xFF2B2E35;
    private static final int ACCENT = 0xFF1BD96A;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int DIM = 0xFF96A2B0;
    private static final int DANGER = 0xFFFF6B6B;

    /** Positions of the actions in the editor menu: 4 is Save and 6 is Leave editor */
    private static final int SAVE = 4;
    private static final int LEAVE = 6;

    public AstraEditorPanel(Context context, String[] labels, Listener listener) {
        super(context);
        setOrientation(VERTICAL);
        setPadding(dp(12), dp(12), dp(12), dp(12));
        setClickable(true);

        GradientDrawable background = new GradientDrawable();
        background.setColor(BG);
        background.setCornerRadius(dp(18));
        background.setStroke(dp(1), STROKE);
        setBackground(background);

        TextView title = new TextView(context);
        title.setText("Control map editor");
        title.setTextColor(TEXT);
        title.setTextSize(17);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setPadding(dp(4), dp(2), dp(4), 0);
        addView(title);

        TextView hint = new TextView(context);
        hint.setText("Tap a button on the screen to edit it.");
        hint.setTextColor(DIM);
        hint.setTextSize(12);
        hint.setPadding(dp(4), dp(2), dp(4), dp(10));
        addView(hint);

        LinearLayout list = new LinearLayout(context);
        list.setOrientation(VERTICAL);
        for (int i = 0; i < labels.length; i++) {
            final int position = i;
            int color = i == SAVE ? ACCENT : (i == LEAVE ? DANGER : TEXT);
            list.addView(row(context, labels[i], color, () -> listener.onAction(position)));
        }
        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(list, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(scroll, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private TextView row(Context context, String text, int color, Runnable action) {
        TextView row = new TextView(context);
        row.setText(text);
        row.setTextColor(color);
        row.setTextSize(15);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        row.setBackground(rowBackground());
        LayoutParams params = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(8));
        row.setLayoutParams(params);
        row.setOnClickListener(v -> action.run());
        return row;
    }

    private Drawable rowBackground() {
        GradientDrawable normal = new GradientDrawable();
        normal.setCornerRadius(dp(14));
        normal.setColor(ROW);
        GradientDrawable pressed = new GradientDrawable();
        pressed.setCornerRadius(dp(14));
        pressed.setColor(ROW_PRESSED);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, pressed);
        states.addState(new int[]{}, normal);
        return states;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
