package git.artdeell.mojo.input.keyboard;

import static git.artdeell.mojo.game.platform.Platform.PLATFORM;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import git.artdeell.mojo.CallbackBridge;
import git.artdeell.mojo.LwjglGlfwKeycode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * ASTRA: on-screen keyboard that sends keys to the game.
 * Two pages (Keys / Navigation). There is no mode switch: a key is down while a finger is on it, so a quick
 * tap is a tap and a long press is a hold. Several fingers work at once, for example Shift with another key.
 * Keys are described with GLFW codes here and converted to the Android key codes that the game input path
 * (the same one the control buttons use) expects. Letters and symbols also send their character, so they type
 * into chat, signs and anvils. The window sits in the middle of the screen and its keys are 1.4x bigger.
 */
public class AstraKeyboardDialog extends Dialog {
    // Astra theme colors
    private static final int BG = 0xF216181C;
    private static final int BG_STROKE = 0xFF34373F;
    private static final int KEY_FILL = 0xFF1C1E22;
    private static final int SPECIAL_FILL = 0xFF2B2E35;
    private static final int KEY_STROKE = 0xFF34373F;
    private static final int ACTIVE_FILL = 0xFF1BD96A;
    private static final int ACTIVE_STROKE = 0xFF7CF0B0;
    private static final int TEXT = 0xFFE6EAF0;
    private static final int ON_ACCENT = 0xFF0B0D10;
    private static final int TEXT_DIM = 0xFF96A2B0;

    private static final int GAP = Integer.MIN_VALUE;
    // Everything is 1.4x bigger than the first version of this keyboard
    private static final float SCALE = 1.4f;
    private static final int KEY_HEIGHT_DP = 34;

    private static class Key {
        final String label;
        final int code;
        final float weight;
        final boolean special;

        Key(String label, int code, float weight, boolean special) {
            this.label = label;
            this.code = code;
            this.weight = weight;
            this.special = special;
        }
    }

    private static Key k(String label, int code) { return new Key(label, code, 1f, false); }
    private static Key k(String label, int code, float weight) { return new Key(label, code, weight, false); }
    private static Key sp(String label, int code, float weight) { return new Key(label, code, weight, true); }
    private static Key gap(float weight) { return new Key("", GAP, weight, false); }

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Set<Integer> mHeld = new HashSet<>();
    private final Map<Integer, Button> mButtons = new HashMap<>();
    private final Map<Integer, Key> mKeys = new HashMap<>();
    private int mKeyHeight;

    private TextView mSubtitle, mTabKeyboard, mTabNavigation;
    private View mKeyboardPage, mNavigationPage;

    public AstraKeyboardDialog(Context context) {
        super(context);
        setCanceledOnTouchOutside(false);
        // Never leave a key stuck down when the dialog closes
        setOnDismissListener(d -> releaseAll());
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        // 1.4x bigger keys, but never taller than the screen allows (six rows plus the header and padding)
        DisplayMetrics metrics = getContext().getResources().getDisplayMetrics();
        int wantedKeyHeight = dp(KEY_HEIGHT_DP * SCALE);
        int roomPerRow = (int) ((metrics.heightPixels * 0.92f - dp(84)) / 6f);
        mKeyHeight = Math.max(dp(26), Math.min(wantedKeyHeight, roomPerRow));

        LinearLayout root = new LinearLayout(getContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable rootBg = new GradientDrawable();
        rootBg.setColor(BG);
        rootBg.setCornerRadius(dp(14));
        rootBg.setStroke(dp(1), BG_STROKE);
        root.setBackground(rootBg);

        root.addView(buildHeader(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        mKeyboardPage = buildKeyboardPage();
        mNavigationPage = buildNavigationPage();
        root.addView(mKeyboardPage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(mNavigationPage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
        selectPage(true);

        Window window = getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            DisplayMetrics dm = getContext().getResources().getDisplayMetrics();
            int width = (int) Math.min(dm.widthPixels * 0.94f, dp(820 * SCALE));
            window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.CENTER);
            // Touches outside the keyboard go to the game, so a held key can be used while looking around
            window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
    }

    /* UI building */

    private View buildHeader() {
        LinearLayout header = new LinearLayout(getContext());
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleBlock = new LinearLayout(getContext());
        titleBlock.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(getContext());
        title.setText("SEND KEYS");
        title.setTextColor(TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13 * SCALE);
        title.setLetterSpacing(0.12f);
        titleBlock.addView(title);

        mSubtitle = new TextView(getContext());
        mSubtitle.setTextColor(TEXT_DIM);
        mSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11 * SCALE);
        mSubtitle.setText("Tap a key to press it, hold it to keep it down.");
        titleBlock.addView(mSubtitle);

        header.addView(titleBlock, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        mTabKeyboard = pill("Keys");
        mTabKeyboard.setOnClickListener(v -> selectPage(true));
        header.addView(mTabKeyboard, pillParams());

        mTabNavigation = pill("Navigation");
        mTabNavigation.setOnClickListener(v -> selectPage(false));
        header.addView(mTabNavigation, pillParams());

        TextView release = pill("Release");
        release.setOnClickListener(v -> releaseAll());
        header.addView(release, pillParams());

        TextView close = pill("X");
        close.setOnClickListener(v -> dismiss());
        header.addView(close, pillParams());

        return header;
    }

    private View buildKeyboardPage() {
        LinearLayout page = column();

        page.addView(row(
                sp("Esc", 256, 1.5f), gap(0.5f),
                k("F1", 290), k("F2", 291), k("F3", 292), k("F4", 293), gap(0.3f),
                k("F5", 294), k("F6", 295), k("F7", 296), k("F8", 297), gap(0.3f),
                k("F9", 298), k("F10", 299), k("F11", 300), k("F12", 301)));

        page.addView(row(
                k("`", '`'), k("1", '1'), k("2", '2'), k("3", '3'), k("4", '4'), k("5", '5'),
                k("6", '6'), k("7", '7'), k("8", '8'), k("9", '9'), k("0", '0'),
                k("-", '-'), k("=", '='), sp("Backspace", 259, 2f)));

        page.addView(row(
                sp("Tab", 258, 1.5f),
                k("Q", 'Q'), k("W", 'W'), k("E", 'E'), k("R", 'R'), k("T", 'T'),
                k("Y", 'Y'), k("U", 'U'), k("I", 'I'), k("O", 'O'), k("P", 'P'),
                k("[", '['), k("]", ']'), k("\\", '\\', 1.5f)));

        page.addView(row(
                sp("Caps", 280, 1.8f),
                k("A", 'A'), k("S", 'S'), k("D", 'D'), k("F", 'F'), k("G", 'G'),
                k("H", 'H'), k("J", 'J'), k("K", 'K'), k("L", 'L'),
                k(";", ';'), k("'", '\''), sp("Enter", 257, 2.2f)));

        page.addView(row(
                sp("Shift", 340, 2.3f),
                k("Z", 'Z'), k("X", 'X'), k("C", 'C'), k("V", 'V'), k("B", 'B'),
                k("N", 'N'), k("M", 'M'),
                k(",", ','), k(".", '.'), k("/", '/'), sp("Shift", 344, 2.7f)));

        page.addView(row(
                sp("Ctrl", 341, 1.5f), gap(1f), sp("Alt", 342, 1.3f),
                k("Space", ' ', 6f),
                sp("Alt", 346, 1.3f), gap(1f), sp("Ctrl", 345, 1.5f)));

        return page;
    }

    private View buildNavigationPage() {
        LinearLayout page = new LinearLayout(getContext());
        page.setOrientation(LinearLayout.HORIZONTAL);

        // Left side: editing cluster and arrows
        LinearLayout left = column();
        left.addView(row(k("PrtSc", 283), k("Scroll", 281), k("Pause", 284)));
        left.addView(row(k("Ins", 260), k("Home", 268), k("PgUp", 266)));
        left.addView(row(k("Del", 261), k("End", 269), k("PgDn", 267)));
        left.addView(row(gap(3f)));
        left.addView(row(gap(1f), k("\u2191", 265), gap(1f)));
        left.addView(row(k("\u2190", 263), k("\u2193", 264), k("\u2192", 262)));

        // Right side: numpad
        LinearLayout right = column();
        right.addView(row(k("NumLk", 282), k("/", 331), k("*", 332), k("-", 333)));
        right.addView(row(k("7", 327), k("8", 328), k("9", 329), k("+", 334)));
        right.addView(row(k("4", 324), k("5", 325), k("6", 326), gap(1f)));
        right.addView(row(k("1", 321), k("2", 322), k("3", 323), sp("Enter", 335, 1f)));
        right.addView(row(k("0", 320, 2f), k(".", 330), gap(1f)));

        page.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        page.addView(new View(getContext()), new LinearLayout.LayoutParams(dp(24), 1));
        page.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));

        return page;
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private LinearLayout row(Key... keys) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, mKeyHeight));
        for (Key key : keys) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, key.weight);
            if (key.code == GAP) {
                row.addView(new View(getContext()), lp);
            } else {
                lp.setMargins(dp(2), dp(2), dp(2), dp(2));
                row.addView(keyView(key), lp);
            }
        }
        return row;
    }

    private Button keyView(Key key) {
        Button button = new Button(getContext());
        button.setText(key.label);
        button.setAllCaps(false);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12 * SCALE);
        button.setTextColor(TEXT);
        button.setPadding(0, 0, 0, 0);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setStateListAnimator(null);
        styleKey(button, key, false);
        // A key is down while a finger is on it: a quick touch is a tap and a long touch is a hold
        button.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (!mHeld.contains(key.code)) pressKey(key.code);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (mHeld.contains(key.code)) releaseKey(key.code);
                    return true;
                default:
                    return true;
            }
        });
        mButtons.put(key.code, button);
        mKeys.put(key.code, key);
        return button;
    }

    private void styleKey(Button button, Key key, boolean active) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setCornerRadius(dp(7));
        drawable.setColor(active ? ACTIVE_FILL : (key.special ? SPECIAL_FILL : KEY_FILL));
        drawable.setStroke(dp(1), active ? ACTIVE_STROKE : KEY_STROKE);
        button.setBackground(drawable);
        button.setTextColor(active ? ON_ACCENT : TEXT);
    }

    private TextView pill(String text) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setGravity(Gravity.CENTER);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12 * SCALE);
        view.setPadding(dp(14), dp(7), dp(14), dp(7));
        stylePill(view, false);
        return view;
    }

    private LinearLayout.LayoutParams pillParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(4), 0, 0, 0);
        return lp;
    }

    private void stylePill(TextView view, boolean selected) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setCornerRadius(dp(16));
        drawable.setColor(selected ? ACTIVE_FILL : KEY_FILL);
        drawable.setStroke(dp(1), selected ? ACTIVE_STROKE : KEY_STROKE);
        view.setBackground(drawable);
        view.setTextColor(selected ? ON_ACCENT : TEXT);
    }

    private void selectPage(boolean keyboard) {
        mKeyboardPage.setVisibility(keyboard ? View.VISIBLE : View.GONE);
        mNavigationPage.setVisibility(keyboard ? View.GONE : View.VISIBLE);
        stylePill(mTabKeyboard, keyboard);
        stylePill(mTabNavigation, !keyboard);
    }

    /* Key handling */

    private void pressKey(int code) {
        sendKey(code, true);
        mHeld.add(code);
        Button button = mButtons.get(code);
        Key key = mKeys.get(code);
        if (button != null && key != null) styleKey(button, key, true);
    }

    private void releaseKey(int code) {
        sendKey(code, false);
        mHeld.remove(code);
        Button button = mButtons.get(code);
        Key key = mKeys.get(code);
        if (button != null && key != null) styleKey(button, key, false);
    }

    private void releaseAll() {
        List<Integer> held = new ArrayList<>(mHeld);
        for (int code : held) releaseKey(code);
    }

    /**
     * Same call pattern the control buttons use to send a key to the game. The code must be an Android
     * KeyEvent code, so the GLFW code of the key is converted first. A key that types a character sends it too.
     */
    private void sendKey(int glfwKey, boolean isDown) {
        int androidKey = AstraKeyCodes.toAndroid(glfwKey);
        if (androidKey == android.view.KeyEvent.KEYCODE_UNKNOWN) return;

        CallbackBridge.setModifiers(AstraKeyCodes.modifierKey(androidKey), isDown);
        int modifiers = CallbackBridge.getCurrentMods();

        char typed = 0;
        boolean noCharMods = (modifiers & (LwjglGlfwKeycode.GLFW_MOD_CONTROL | LwjglGlfwKeycode.GLFW_MOD_ALT)) != 0;
        if (isDown && !noCharMods) {
            typed = AstraKeyCodes.charFor(glfwKey,
                    (modifiers & LwjglGlfwKeycode.GLFW_MOD_SHIFT) != 0,
                    (modifiers & LwjglGlfwKeycode.GLFW_MOD_CAPS_LOCK) != 0);
        }
        PLATFORM.sendKeyEvent(androidKey, isDown ? 1 : 0, modifiers, typed);
    }

    private int dp(float value) {
        return (int) (value * getContext().getResources().getDisplayMetrics().density + 0.5f);
    }
}
