package git.artdeell.mojo.game;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.widget.SwitchCompat;

import git.artdeell.mojo.R;
import git.artdeell.mojo.prefs.LauncherPreferences;

/**
 * ASTRA: the menu on the right side of the game, in one panel. Two tabs: Menu (actions) and Mouse (sliders and
 * switches). It replaces the plain list of the old drawer.
 */
public class AstraGamePanel extends LinearLayout {
    public interface Actions {
        void onForceClose();

        void onLogOutput();

        void onKeyboard();

        void onQuickSettings();

        void onCustomControls();

        void onMouseScaleChanged(float scale);
    }

    private static final int BG = 0xF216181C;
    private static final int STROKE = 0xFF34373F;
    private static final int ROW = 0xFF202328;
    private static final int ROW_PRESSED = 0xFF2B2E35;
    private static final int ACCENT = 0xFF1BD96A;
    private static final int ON_ACCENT = 0xFF0B0D10;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int DIM = 0xFF96A2B0;
    private static final int DANGER = 0xFFFF6B6B;

    private final Actions mActions;
    private final TextView[] mTabs = new TextView[2];
    private final View[] mPages = new View[2];

    public AstraGamePanel(Context context, Actions actions) {
        super(context);
        mActions = actions;
        setOrientation(VERTICAL);
        setPadding(dp(12), dp(12), dp(12), dp(12));

        GradientDrawable background = new GradientDrawable();
        background.setColor(BG);
        background.setCornerRadius(dp(18));
        background.setStroke(dp(1), STROKE);
        setBackground(background);
        // Touches on the panel must never reach the game below it
        setClickable(true);

        LinearLayout tabs = new LinearLayout(context);
        tabs.setOrientation(HORIZONTAL);
        mTabs[0] = tab("Menu", 0);
        mTabs[1] = tab("Mouse", 1);
        LayoutParams first = new LayoutParams(0, dp(40), 1f);
        LayoutParams second = new LayoutParams(0, dp(40), 1f);
        second.setMargins(dp(8), 0, 0, 0);
        tabs.addView(mTabs[0], first);
        tabs.addView(mTabs[1], second);
        addView(tabs, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout content = new FrameLayout(context);
        mPages[0] = scroll(buildMenuPage());
        mPages[1] = scroll(buildMousePage());
        content.addView(mPages[0]);
        content.addView(mPages[1]);
        LayoutParams contentParams = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        contentParams.setMargins(0, dp(12), 0, 0);
        addView(content, contentParams);

        selectTab(0);
    }

    /* Pages */

    private LinearLayout buildMenuPage() {
        LinearLayout page = column();
        page.addView(actionRow("Force close", TEXT, mActions::onForceClose));
        page.addView(actionRow("Log output", TEXT, mActions::onLogOutput));
        page.addView(actionRow("Keyboard (send keys)", TEXT, mActions::onKeyboard));
        page.addView(actionRow("Quick settings", TEXT, mActions::onQuickSettings));
        page.addView(actionRow("Custom controls", TEXT, mActions::onCustomControls));
        return page;
    }

    private LinearLayout buildMousePage() {
        LinearLayout page = column();
        Context context = getContext();

        page.addView(sliderRow("Mouse size",
                context.getResources().getInteger(R.integer.mouse_scale_seekbar_min),
                context.getResources().getInteger(R.integer.mouse_scale_seekbar_max),
                Math.round(LauncherPreferences.PREF_MOUSESCALE * 100f), v -> {
                    LauncherPreferences.PREF_MOUSESCALE = v / 100f;
                    LauncherPreferences.DEFAULT_PREF.edit().putInt("mousescale", v).apply();
                    mActions.onMouseScaleChanged(v / 100f);
                }));

        page.addView(sliderRow("Mouse speed",
                context.getResources().getInteger(R.integer.mouse_speed_seekbar_min),
                context.getResources().getInteger(R.integer.mouse_speed_seekbar_max),
                Math.round(LauncherPreferences.PREF_MOUSESPEED * 100f), v -> {
                    LauncherPreferences.PREF_MOUSESPEED = v / 100f;
                    LauncherPreferences.DEFAULT_PREF.edit().putInt("mousespeed", v).apply();
                }));

        page.addView(toggleRow("Gesture controls", !LauncherPreferences.PREF_DISABLE_GESTURES, on -> {
            LauncherPreferences.PREF_DISABLE_GESTURES = !on;
            LauncherPreferences.DEFAULT_PREF.edit().putBoolean("disableGestures", !on).apply();
        }));

        page.addView(toggleRow("Disable touch click", LauncherPreferences.PREF_NO_TOUCH_CLICK, on -> {
            LauncherPreferences.PREF_NO_TOUCH_CLICK = on;
            LauncherPreferences.DEFAULT_PREF.edit().putBoolean("disableTouchClick", on).apply();
        }));
        return page;
    }

    /* Tabs */

    private TextView tab(String label, int index) {
        TextView view = new TextView(getContext());
        view.setText(label);
        view.setGravity(Gravity.CENTER);
        view.setTextSize(13);
        view.setOnClickListener(v -> selectTab(index));
        return view;
    }

    private void selectTab(int index) {
        for (int i = 0; i < mTabs.length; i++) {
            boolean selected = i == index;
            GradientDrawable drawable = new GradientDrawable();
            drawable.setCornerRadius(dp(14));
            drawable.setColor(selected ? ACCENT : ROW);
            mTabs[i].setBackground(drawable);
            mTabs[i].setTextColor(selected ? ON_ACCENT : TEXT);
            mPages[i].setVisibility(selected ? View.VISIBLE : View.GONE);
        }
    }

    /* Row builders */

    private interface IntListener {
        void onValue(int value);
    }

    private interface BoolListener {
        void onValue(boolean value);
    }

    private View scroll(View content) {
        ScrollView scrollView = new ScrollView(getContext());
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scrollView;
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(VERTICAL);
        return column;
    }

    private LayoutParams rowParams() {
        LayoutParams params = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(8));
        return params;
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

    private View actionRow(String title, int color, Runnable action) {
        TextView row = new TextView(getContext());
        row.setText(title);
        row.setTextColor(color);
        row.setTextSize(15);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        row.setBackground(rowBackground());
        row.setLayoutParams(rowParams());
        row.setOnClickListener(v -> action.run());
        return row;
    }

    private View toggleRow(String title, boolean checked, BoolListener listener) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(10), dp(16), dp(10));
        row.setBackground(rowBackground());
        row.setLayoutParams(rowParams());

        TextView label = new TextView(getContext());
        label.setText(title);
        label.setTextColor(TEXT);
        label.setTextSize(15);
        row.addView(label, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        SwitchCompat toggle = new SwitchCompat(getContext());
        toggle.setChecked(checked);
        toggle.setOnCheckedChangeListener((button, isChecked) -> listener.onValue(isChecked));
        row.addView(toggle, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.setOnClickListener(v -> toggle.toggle());
        return row;
    }

    private View sliderRow(String title, int min, int max, int value, IntListener listener) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(VERTICAL);
        row.setPadding(dp(16), dp(12), dp(16), dp(10));
        row.setBackground(rowBackground());
        row.setLayoutParams(rowParams());

        LinearLayout top = new LinearLayout(getContext());
        top.setOrientation(HORIZONTAL);
        TextView label = new TextView(getContext());
        label.setText(title);
        label.setTextColor(TEXT);
        label.setTextSize(15);
        top.addView(label, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView valueView = new TextView(getContext());
        valueView.setTextColor(DIM);
        valueView.setTextSize(13);
        top.addView(valueView, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(top, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int clamped = Math.max(min, Math.min(max, value));
        valueView.setText(clamped + "%");

        SeekBar seekBar = new SeekBar(getContext());
        seekBar.setMax(max - min);
        seekBar.setProgress(clamped - min);
        seekBar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        seekBar.setThumbTintList(ColorStateList.valueOf(ACCENT));
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int actual = progress + min;
                valueView.setText(actual + "%");
                if (fromUser) listener.onValue(actual);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
        row.addView(seekBar, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
