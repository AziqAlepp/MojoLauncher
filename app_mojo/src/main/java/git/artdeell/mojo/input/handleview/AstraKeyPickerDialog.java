package git.artdeell.mojo.input.handleview;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import git.artdeell.mojo.utils.KeycodeUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ASTRA: a key picker for the control map editor. The keys are grouped (Mouse, Letters, Numbers, Function,
 * Modifiers, Navigation, Numpad, Symbols, Launcher, Other) and can be searched, instead of one long dropdown.
 * The entries come from the same adapter as the old dropdown, so the key codes are the ones the editor already uses.
 */
public class AstraKeyPickerDialog extends Dialog {
    public interface Listener {
        void onKeyPicked(int keycode);
    }

    private static final int BG = 0xFF16181C;
    private static final int STROKE = 0xFF34373F;
    private static final int ROW = 0xFF202328;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int DIM = 0xFF96A2B0;
    private static final int ACCENT = 0xFF1BD96A;
    private static final int ON_ACCENT = 0xFF0B0D10;

    private static final String[] CATEGORIES = {
            "All", "Mouse", "Letters", "Numbers", "Function", "Modifiers",
            "Navigation", "Numpad", "Symbols", "Launcher", "Other"
    };
    private static final int ALL = 0, MOUSE = 1, LETTERS = 2, NUMBERS = 3, FUNCTION = 4, MODIFIERS = 5,
            NAVIGATION = 6, NUMPAD = 7, SYMBOLS = 8, LAUNCHER = 9, OTHER = 10;

    private static class Item {
        final int keycode;
        final String label;
        final String search;
        final int category;

        Item(int keycode, String label, String search, int category) {
            this.keycode = keycode;
            this.label = label;
            this.search = search;
            this.category = category;
        }
    }

    private final List<Item> mItems = new ArrayList<>();
    private final List<Item> mShown = new ArrayList<>();
    private final TextView[] mChips = new TextView[CATEGORIES.length];
    private final int mCurrent;
    private final Listener mListener;
    private EditText mSearch;
    private BaseAdapter mGridAdapter;
    private int mCategory = ALL;

    public AstraKeyPickerDialog(Context context, ArrayAdapter<String> adapter, int specialCount,
                                int currentKeycode, Listener listener) {
        super(context);
        mCurrent = currentKeycode;
        mListener = listener;

        for (int position = 0; position < adapter.getCount(); position++) {
            String name = adapter.getItem(position);
            if (name == null) continue;
            int keycode = position < specialCount ? position - specialCount
                    : KeycodeUtils.getValueByIndex(position - specialCount);
            // The empty key is the "None" button, not an entry of the lists
            if (keycode == 0) continue;
            mItems.add(new Item(keycode, labelFor(name, keycode), name.toLowerCase(Locale.ROOT), categoryOf(name, keycode)));
        }
    }

    /** A readable label: "SHIFT_LEFT" becomes "Shift Left" and the launcher buttons get plain names */
    public static String labelFor(String name, int keycode) {
        if (keycode < 0) {
            switch (keycode) {
                case -1: return "Show keyboard";
                case -2: return "Toggle controls";
                case -3: return "Left click";
                case -4: return "Right click";
                case -5: return "Virtual mouse";
                case -6: return "Middle click";
                case -7: return "Scroll up";
                case -8: return "Scroll down";
                case -9: return "Menu";
                case -10: return "Move keyboard";
                default: break;
            }
        }
        String clean = name.replace("KEYCODE_", "").replace("SPECIAL_", "");
        if (clean.equals("UNKNOWN")) return "None";

        // Symbol keys show the symbol itself next to the name, so they are easy to recognize
        switch (clean) {
            case "COMMA": return ", Comma";
            case "PERIOD": return ". Period";
            case "SLASH": return "/ Slash";
            case "BACKSLASH": return "\\ Backslash";
            case "MINUS": return "- Minus";
            case "EQUALS": return "= Equals";
            case "SEMICOLON": return "; Semicolon";
            case "APOSTROPHE": return "' Apostrophe";
            case "GRAVE": return "` Grave";
            case "LEFT_BRACKET": return "[ Left bracket";
            case "RIGHT_BRACKET": return "] Right bracket";
            case "AT": return "@ At";
            case "PLUS": return "+ Plus";
            case "POUND": return "# Pound";
            case "STAR": return "* Star";
            case "NUMPAD_DIVIDE": return "Num /";
            case "NUMPAD_MULTIPLY": return "Num *";
            case "NUMPAD_SUBTRACT": return "Num -";
            case "NUMPAD_ADD": return "Num +";
            case "NUMPAD_DOT": return "Num .";
            case "NUMPAD_COMMA": return "Num ,";
            case "NUMPAD_EQUALS": return "Num =";
            case "NUMPAD_ENTER": return "Num Enter";
            case "DPAD_UP": return "\u2191 Up";
            case "DPAD_DOWN": return "\u2193 Down";
            case "DPAD_LEFT": return "\u2190 Left";
            case "DPAD_RIGHT": return "\u2192 Right";
            case "DPAD_CENTER": return "Center";
            case "DEL": return "Backspace";
            case "FORWARD_DEL": return "Delete";
            case "MOVE_HOME": return "Home";
            case "MOVE_END": return "End";
            case "BACK": return "Escape (Back)";
            default: break;
        }
        if (clean.startsWith("NUMPAD_") && clean.length() == 8) return "Num " + clean.charAt(7);

        String label;
        if (clean.length() <= 3) {
            label = clean;
        } else {
            StringBuilder builder = new StringBuilder();
            for (String word : clean.split("_")) {
                if (word.isEmpty()) continue;
                if (builder.length() > 0) builder.append(' ');
                builder.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1).toLowerCase(Locale.ROOT));
            }
            label = builder.toString();
        }
        // A key must never show up without a label
        return label.trim().isEmpty() ? String.valueOf(keycode) : label;
    }

    private static int categoryOf(String name, int keycode) {
        if (keycode < 0) {
            return keycode == -3 || keycode == -4 || keycode == -6 || keycode == -7 || keycode == -8 ? MOUSE : LAUNCHER;
        }
        String n = name.replace("KEYCODE_", "").toUpperCase(Locale.ROOT);
        if (n.length() == 1 && n.charAt(0) >= 'A' && n.charAt(0) <= 'Z') return LETTERS;
        if (n.length() == 1 && n.charAt(0) >= '0' && n.charAt(0) <= '9') return NUMBERS;
        if (n.matches("F\\d{1,2}")) return FUNCTION;
        if (n.contains("SHIFT") || n.contains("CTRL") || n.contains("ALT_") || n.endsWith("_ALT") || n.startsWith("META")
                || n.equals("CAPS_LOCK") || n.equals("NUM_LOCK") || n.equals("SCROLL_LOCK")) return MODIFIERS;
        if (n.startsWith("NUMPAD")) return NUMPAD;
        if (n.startsWith("DPAD") || n.startsWith("PAGE_") || n.startsWith("MOVE_") || n.equals("INSERT") || n.equals("DEL")
                || n.equals("FORWARD_DEL") || n.equals("TAB") || n.equals("ENTER") || n.equals("SPACE")
                || n.equals("ESCAPE") || n.equals("BACK") || n.equals("BREAK")) return NAVIGATION;
        if (n.equals("COMMA") || n.equals("PERIOD") || n.equals("SLASH") || n.equals("BACKSLASH") || n.equals("MINUS")
                || n.equals("EQUALS") || n.equals("SEMICOLON") || n.equals("APOSTROPHE") || n.equals("GRAVE")
                || n.equals("LEFT_BRACKET") || n.equals("RIGHT_BRACKET") || n.equals("AT") || n.equals("PLUS")
                || n.equals("POUND") || n.equals("STAR")) return SYMBOLS;
        return OTHER;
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

        LinearLayout top = new LinearLayout(context);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(context);
        title.setText("Choose a key");
        title.setTextColor(TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView none = chip(context, "None");
        none.setOnClickListener(v -> pick(0));
        top.addView(none);
        root.addView(top);

        mSearch = new EditText(context);
        mSearch.setHint("Search a key");
        mSearch.setSingleLine(true);
        mSearch.setTextColor(TEXT);
        mSearch.setHintTextColor(DIM);
        mSearch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        mSearch.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable searchBackground = new GradientDrawable();
        searchBackground.setColor(ROW);
        searchBackground.setCornerRadius(dp(14));
        mSearch.setBackground(searchBackground);
        mSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                refresh();
            }
        });
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        searchParams.setMargins(0, dp(10), 0, 0);
        root.addView(mSearch, searchParams);

        HorizontalScrollView chipScroll = new HorizontalScrollView(context);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(context);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < CATEGORIES.length; i++) {
            final int category = i;
            mChips[i] = chip(context, CATEGORIES[i]);
            mChips[i].setOnClickListener(v -> {
                mCategory = category;
                refresh();
            });
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
            if (i > 0) chipParams.setMargins(dp(6), 0, 0, 0);
            chips.addView(mChips[i], chipParams);
        }
        chipScroll.addView(chips);
        LinearLayout.LayoutParams chipScrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipScrollParams.setMargins(0, dp(10), 0, dp(10));
        root.addView(chipScroll, chipScrollParams);

        GridView grid = new GridView(context);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(104));
        grid.setHorizontalSpacing(dp(6));
        grid.setVerticalSpacing(dp(6));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        mGridAdapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return mShown.size();
            }

            @Override
            public Item getItem(int position) {
                return mShown.get(position);
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView cell = convertView instanceof TextView ? (TextView) convertView : new TextView(parent.getContext());
                Item item = getItem(position);
                boolean current = item.keycode == mCurrent;
                cell.setText(item.label);
                cell.setGravity(Gravity.CENTER);
                cell.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                cell.setSingleLine(true);
                cell.setPadding(dp(6), 0, dp(6), 0);
                cell.setTextColor(current ? ON_ACCENT : TEXT);
                GradientDrawable shape = new GradientDrawable();
                shape.setColor(current ? ACCENT : ROW);
                shape.setCornerRadius(dp(12));
                cell.setBackground(shape);
                cell.setLayoutParams(new GridView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
                return cell;
            }
        };
        grid.setAdapter(mGridAdapter);
        grid.setOnItemClickListener((parent, view, position, id) -> pick(mShown.get(position).keycode));
        root.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView cancel = chip(context, "Cancel");
        cancel.setOnClickListener(v -> dismiss());
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        cancelParams.setMargins(0, dp(10), 0, 0);
        cancel.setGravity(Gravity.CENTER);
        root.addView(cancel, cancelParams);

        setContentView(root);
        Window window = getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            int width = (int) Math.min(context.getResources().getDisplayMetrics().widthPixels * 0.92f, dp(620));
            int height = (int) (context.getResources().getDisplayMetrics().heightPixels * 0.92f);
            window.setLayout(width, height);
        }
        refresh();
    }

    private void pick(int keycode) {
        if (mListener != null) mListener.onKeyPicked(keycode);
        dismiss();
    }

    /** Apply the search text and the selected group to the grid */
    private void refresh() {
        String query = mSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        mShown.clear();
        for (Item item : mItems) {
            if (!query.isEmpty()) {
                if (!item.search.contains(query) && !item.label.toLowerCase(Locale.ROOT).contains(query)) continue;
            } else if (mCategory != ALL && item.category != mCategory) {
                continue;
            }
            mShown.add(item);
        }
        mGridAdapter.notifyDataSetChanged();

        for (int i = 0; i < mChips.length; i++) {
            boolean selected = i == mCategory && query.isEmpty();
            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(dp(14));
            shape.setColor(selected ? ACCENT : ROW);
            mChips[i].setBackground(shape);
            mChips[i].setTextColor(selected ? ON_ACCENT : TEXT);
        }
    }

    private TextView chip(Context context, String text) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setGravity(Gravity.CENTER);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        view.setTextColor(TEXT);
        view.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(14));
        shape.setColor(ROW);
        view.setBackground(shape);
        view.setMinHeight(dp(36));
        return view;
    }

    private int dp(float value) {
        return (int) (value * getContext().getResources().getDisplayMetrics().density + 0.5f);
    }
}
