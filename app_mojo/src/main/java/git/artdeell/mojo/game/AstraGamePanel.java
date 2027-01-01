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
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.widget.SwitchCompat;

import git.artdeell.mojo.R;
import git.artdeell.mojo.prefs.LauncherPreferences;

/**
 * ASTRA: the menu on the right side of the game, in one panel with tabs: Menu (actions), Mouse, Gesture, Gyro and
 * Gamepad (sliders and switches). It replaces the plain list of the old drawer.
 */
public class AstraGamePanel extends LinearLayout {
    public interface Actions {
        void onForceClose();

        void onLogOutput();

        void onKeyboard();

        void onQuickSettings();

        void onCustomControls();

        void onMouseScaleChanged(float scale);

        void onMemoryDisplayChanged(boolean enabled);

        void onReloadControls();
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
    private static final String[] TAB_NAMES = {"Menu", "Mouse", "Controls", "Gesture", "Gyro", "Gamepad"};

    private final TextView[] mTabs = new TextView[TAB_NAMES.length];
    private final View[] mPages = new View[TAB_NAMES.length];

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

        // The tabs scroll sideways, because there are more of them than fit in the panel
        HorizontalScrollView tabScroll = new HorizontalScrollView(context);
        tabScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = new LinearLayout(context);
        tabs.setOrientation(HORIZONTAL);
        for (int i = 0; i < TAB_NAMES.length; i++) {
            mTabs[i] = tab(TAB_NAMES[i], i);
            mTabs[i].setPadding(dp(16), 0, dp(16), 0);
            LayoutParams tabParams = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
            if (i > 0) tabParams.setMargins(dp(8), 0, 0, 0);
            tabs.addView(mTabs[i], tabParams);
        }
        tabScroll.addView(tabs);
        addView(tabScroll, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout content = new FrameLayout(context);
        mPages[0] = scroll(buildMenuPage());
        mPages[1] = scroll(buildMousePage());
        mPages[2] = scroll(buildControlsPage());
        mPages[3] = scroll(buildGesturePage());
        mPages[4] = scroll(buildGyroPage());
        mPages[5] = scroll(buildGamepadPage());
        for (View page : mPages) content.addView(page);
        LayoutParams contentParams = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        contentParams.setMargins(0, dp(12), 0, 0);
        addView(content, contentParams);

        setAlpha(menuOpacity() / 100f);
        selectTab(0);
    }

    private static int menuOpacity() {
        int value = LauncherPreferences.DEFAULT_PREF.getInt("astraMenuOpacity", 100);
        return Math.max(30, Math.min(100, value));
    }

    /* Pages */

    private LinearLayout buildMenuPage() {
        LinearLayout page = column();
        page.addView(actionRow("Force close", TEXT, mActions::onForceClose));
        page.addView(actionRow("Log output", TEXT, mActions::onLogOutput));
        page.addView(actionRow("Send keys", TEXT, mActions::onKeyboard));
        page.addView(actionRow("Quick settings", TEXT, mActions::onQuickSettings));
        page.addView(actionRow("Custom controls", TEXT, mActions::onCustomControls));

        // A small readout of the memory the game uses, in the top right corner
        page.addView(toggleRow("Memory display", LauncherPreferences.DEFAULT_PREF.getBoolean("astraMemoryDisplay", false), on -> {
            LauncherPreferences.DEFAULT_PREF.edit().putBoolean("astraMemoryDisplay", on).apply();
            mActions.onMemoryDisplayChanged(on);
        }));

        // How see-through this menu is
        page.addView(sliderRow("Menu opacity", 30, 100, menuOpacity(), "%", v -> {
            LauncherPreferences.DEFAULT_PREF.edit().putInt("astraMenuOpacity", v).apply();
            setAlpha(v / 100f);
        }));
        return page;
    }

    private LinearLayout buildMousePage() {
        LinearLayout page = column();
        Context context = getContext();

        page.addView(sliderRow("Mouse size",
                context.getResources().getInteger(R.integer.mouse_scale_seekbar_min),
                context.getResources().getInteger(R.integer.mouse_scale_seekbar_max),
                Math.round(LauncherPreferences.PREF_MOUSESCALE * 100f), "%", v -> {
                    LauncherPreferences.PREF_MOUSESCALE = v / 100f;
                    LauncherPreferences.DEFAULT_PREF.edit().putInt("mousescale", v).apply();
                    mActions.onMouseScaleChanged(v / 100f);
                }));

        page.addView(sliderRow("Mouse speed",
                context.getResources().getInteger(R.integer.mouse_speed_seekbar_min),
                context.getResources().getInteger(R.integer.mouse_speed_seekbar_max),
                Math.round(LauncherPreferences.PREF_MOUSESPEED * 100f), "%", v -> {
                    LauncherPreferences.PREF_MOUSESPEED = v / 100f;
                    LauncherPreferences.DEFAULT_PREF.edit().putInt("mousespeed", v).apply();
                }));

        page.addView(toggleRow("Disable touch click", LauncherPreferences.PREF_NO_TOUCH_CLICK, on -> {
            LauncherPreferences.PREF_NO_TOUCH_CLICK = on;
            LauncherPreferences.DEFAULT_PREF.edit().putBoolean("disableTouchClick", on).apply();
        }));
        return page;
    }

    private LinearLayout buildControlsPage() {
        LinearLayout page = column();
        Context context = getContext();

        page.addView(sliderRow("Button size",
                context.getResources().getInteger(R.integer.button_scale_seekbar_min),
                context.getResources().getInteger(R.integer.button_scale_seekbar_max),
                Math.round(LauncherPreferences.PREF_BUTTONSIZE), "%", v -> {
                    LauncherPreferences.PREF_BUTTONSIZE = v;
                    LauncherPreferences.DEFAULT_PREF.edit().putInt("buttonscale", v).apply();
                }));

        page.addView(sliderRow("Button opacity", 0, 100, LauncherPreferences.PREF_BUTTON_TRANSPARENCY, "%", v -> {
            LauncherPreferences.PREF_BUTTON_TRANSPARENCY = (short) v;
            LauncherPreferences.DEFAULT_PREF.edit().putInt("buttonTransparency", v).apply();
        }));

        page.addView(actionRow("Apply to the screen now", ACCENT, mActions::onReloadControls));
        page.addView(note("Size and opacity change the buttons after this row is tapped, or at the next launch."));
        return page;
    }

    private LinearLayout buildGesturePage() {
        LinearLayout page = column();
        Context context = getContext();

        page.addView(toggleRow("Gesture controls", !LauncherPreferences.PREF_DISABLE_GESTURES, on -> {
            LauncherPreferences.PREF_DISABLE_GESTURES = !on;
            LauncherPreferences.DEFAULT_PREF.edit().putBoolean("disableGestures", !on).apply();
        }));

        page.addView(sliderRow("Long press delay",
                context.getResources().getInteger(R.integer.gesture_delay_seekbar_min),
                context.getResources().getInteger(R.integer.gesture_delay_seekbar_max),
                LauncherPreferences.PREF_LONGPRESS_TRIGGER, " ms", v -> {
                    LauncherPreferences.PREF_LONGPRESS_TRIGGER = v;
                    LauncherPreferences.DEFAULT_PREF.edit().putInt("timeLongPressTrigger", v).apply();
                }));
        return page;
    }

    private LinearLayout buildGyroPage() {
        LinearLayout page = column();
        Context context = getContext();

        page.addView(toggleRow("Gyroscope control", LauncherPreferences.PREF_ENABLE_GYRO, on -> {
            LauncherPreferences.PREF_ENABLE_GYRO = on;
            LauncherPreferences.DEFAULT_PREF.edit().putBoolean("enableGyro", on).apply();
        }));

        page.addView(sliderRow("Gyroscope sensitivity",
                context.getResources().getInteger(R.integer.gyro_speed_seekbar_min),
                context.getResources().getInteger(R.integer.gyro_speed_seekbar_max),
                Math.round(LauncherPreferences.PREF_GYRO_SENSITIVITY * 100f), "%", v -> {
                    LauncherPreferences.PREF_GYRO_SENSITIVITY = v / 100f;
                    LauncherPreferences.DEFAULT_PREF.edit().putInt("gyroSensitivity", v).apply();
                }));

        page.addView(sliderRow("Gyroscope sampling rate",
                context.getResources().getInteger(R.integer.gyro_rate_seekbar_min),
                context.getResources().getInteger(R.integer.gyro_rate_seekbar_max),
                LauncherPreferences.PREF_GYRO_SAMPLE_RATE, " ms", v -> {
                    LauncherPreferences.PREF_GYRO_SAMPLE_RATE = v;
                    LauncherPreferences.DEFAULT_PREF.edit().putInt("gyroSampleRate", v).apply();
                }));

        page.addView(toggleRow("Value smoothing", LauncherPreferences.PREF_GYRO_SMOOTHING, on -> {
            LauncherPreferences.PREF_GYRO_SMOOTHING = on;
            LauncherPreferences.DEFAULT_PREF.edit().putBoolean("gyroSmoothing", on).apply();
        }));

        page.addView(toggleRow("Invert X axis", LauncherPreferences.PREF_GYRO_INVERT_X, on -> {
            LauncherPreferences.PREF_GYRO_INVERT_X = on;
            LauncherPreferences.DEFAULT_PREF.edit().putBoolean("gyroInvertX", on).apply();
        }));

        page.addView(toggleRow("Invert Y axis", LauncherPreferences.PREF_GYRO_INVERT_Y, on -> {
            LauncherPreferences.PREF_GYRO_INVERT_Y = on;
            LauncherPreferences.DEFAULT_PREF.edit().putBoolean("gyroInvertY", on).apply();
        }));

        page.addView(note("Some gyroscope options fully apply after the game is restarted."));
        return page;
    }

    private LinearLayout buildGamepadPage() {
        LinearLayout page = column();
        Context context = getContext();

        page.addView(sliderRow("Gamepad deadzone",
                context.getResources().getInteger(R.integer.gamepad_deadzone_seekbar_min),
                context.getResources().getInteger(R.integer.gamepad_deadzone_seekbar_max),
                Math.round(LauncherPreferences.PREF_DEADZONE_SCALE * 100f), "%", v -> {
                    LauncherPreferences.PREF_DEADZONE_SCALE = v / 100f;
                    LauncherPreferences.DEFAULT_PREF.edit().putInt("gamepad_deadzone_scale", v).apply();
                }));
        page.addView(note("A connected gamepad uses this at once."));
        return page;
    }

    private TextView note(String text) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextColor(DIM);
        view.setTextSize(12);
        view.setPadding(dp(6), dp(4), dp(6), dp(4));
        return view;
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

    private View sliderRow(String title, int min, int max, int value, String suffix, IntListener listener) {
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
        valueView.setText(clamped + suffix);

        SeekBar seekBar = new SeekBar(getContext());
        seekBar.setMax(max - min);
        seekBar.setProgress(clamped - min);
        seekBar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        seekBar.setThumbTintList(ColorStateList.valueOf(ACCENT));
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int actual = progress + min;
                valueView.setText(actual + suffix);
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
