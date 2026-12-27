package git.artdeell.mojo.input;

import android.util.ArrayMap;
import android.view.KeyEvent;

import androidx.annotation.Keep;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.input.buttons.ControlInterface;
import git.artdeell.mojo.prefs.LauncherPreferences;
import git.artdeell.mojo.utils.JSONUtils;
import net.objecthunter.exp4j.ExpressionBuilder;
import net.objecthunter.exp4j.function.Function;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Keep
public class ControlData {

    public static final int SPECIALBTN_KEYBOARD = -1;
    public static final int SPECIALBTN_TOGGLECTRL = -2;
    public static final int SPECIALBTN_MOUSEPRI = -3;
    public static final int SPECIALBTN_MOUSESEC = -4;
    public static final int SPECIALBTN_VIRTUALMOUSE = -5;
    public static final int SPECIALBTN_MOUSEMID = -6;
    public static final int SPECIALBTN_SCROLLUP = -7;
    public static final int SPECIALBTN_SCROLLDOWN = -8;
    public static final int SPECIALBTN_MENU = -9;
    public static final int SPECIALBTN_KEYBOARDPAN = -10;

    private static ControlData[] SPECIAL_BUTTONS;
    private static List<String> SPECIAL_BUTTON_NAME_ARRAY;
    private static WeakReference<ExpressionBuilder> builder = new WeakReference<>(null);
    private static WeakReference<ArrayMap<String, String>> conversionMap = new WeakReference<>(null);

    static {
        buildExpressionBuilder();
        buildConversionMap();
    }

    // Internal usage only
    public transient boolean isHideable;
    /**
     * Both fields below are dynamic position data, auto updates
     * X and Y position, unlike the original one which uses fixed
     * position, so it does not provide auto-location when a control
     * is made on a small device, then import the control to a
     * bigger device or vice versa.
     */
    public String dynamicX, dynamicY;
    public boolean isToggle, passThruEnabled;
    public String name;
    public int[] keycodes;      //Should store up to 4 keys
    public float opacity;       //Alpha value from 0 to 1;
    public int bgColor;
    public int strokeColor;
    public float strokeWidth;     // Dp instead of % now
    public float cornerRadius;  //0-100%
    public boolean isSwipeable;
    public boolean displayInGame;
    public boolean displayInMenu;
    public String bitmapTag;
    private float width;         //Dp instead of Px now
    private float height;        //Dp instead of Px now

    // ASTRA: multi-function button.
    // When useMenuKeycodes is on, menuKeycodes is sent instead of keycodes
    // while the menu cursor is active. Old control maps have these as false/null,
    // so they keep working exactly as before.
    public boolean useMenuKeycodes;
    public int[] menuKeycodes;  //Should store up to 4 keys

    // ASTRA: key sequence. A button can send up to 12 keys. The first 4 are keycodes[0..3] and the other 8 are
    // extraKeycodes[0..7]. For every key (0..11), keyDelays is the time in ms after the button is pressed
    // before that key goes down, and keyHolds is how long it stays down in ms (0 = until the button is released).
    // Old control maps have none of these (null), so they keep working exactly as before.
    public static final int MAX_KEYS = 12;
    public int[] extraKeycodes;
    public int[] keyDelays;
    public int[] keyHolds;

    public ControlData() {
        this("button");
    }

    public ControlData(String name) {
        this(name, new int[]{});
    }

    public ControlData(String name, int[] keycodes) {
        this(name, keycodes, 100, 100);
    }

    public ControlData(String name, int[] keycodes, float x, float y) {
        this(name, keycodes, x, y, 50, 50);
    }

    public ControlData(android.content.Context ctx, int resId, int[] keycodes, float x, float y, boolean isSquare) {
        this(ctx.getResources().getString(resId), keycodes, x, y, isSquare);
    }

    public ControlData(String name, int[] keycodes, float x, float y, boolean isSquare) {
        this(name, keycodes, x, y, isSquare ? 50 : 80, isSquare ? 50 : 30);
    }

    public ControlData(String name, int[] keycodes, float x, float y, float width, float height) {
        this(name, keycodes, Float.toString(x), Float.toString(y), width, height, false);
    }

    public ControlData(String name, int[] keycodes, String dynamicX, String dynamicY) {
        this(name, keycodes, dynamicX, dynamicY, 50, 50, false);
    }

    public ControlData(android.content.Context ctx, int resId, int[] keycodes, String dynamicX, String dynamicY, boolean isSquare) {
        this(ctx.getResources().getString(resId), keycodes, dynamicX, dynamicY, isSquare);
    }

    public ControlData(String name, int[] keycodes, String dynamicX, String dynamicY, boolean isSquare) {
        this(name, keycodes, dynamicX, dynamicY, isSquare ? 50 : 80, isSquare ? 50 : 30, false);
    }

    public ControlData(String name, int[] keycodes, String dynamicX, String dynamicY, float width, float height, boolean isToggle) {
        this(name, keycodes, dynamicX, dynamicY, width, height, isToggle, 1, 0x4D000000, 0xFFFFFFFF, 0, 0, true, true, false, false, null);
    }

    public ControlData(String name, int[] keycodes, String dynamicX, String dynamicY, float width, float height, boolean isToggle, float opacity, int bgColor, int strokeColor, float strokeWidth, float cornerRadius, boolean displayInGame, boolean displayInMenu, boolean isSwipable, boolean mousePassthrough, String bitmapTag) {
        this.name = name;
        this.keycodes = inflateKeycodeArray(keycodes);
        this.dynamicX = dynamicX;
        this.dynamicY = dynamicY;
        this.width = width;
        this.height = height;
        this.isToggle = isToggle;
        this.opacity = opacity;
        this.bgColor = bgColor;
        this.strokeColor = strokeColor;
        this.strokeWidth = strokeWidth;
        this.cornerRadius = cornerRadius;
        this.displayInGame = displayInGame;
        this.displayInMenu = displayInMenu;
        this.isSwipeable = isSwipable;
        this.passThruEnabled = mousePassthrough;
        this.bitmapTag = bitmapTag;
    }

    //Deep copy constructor
    public ControlData(ControlData controlData) {
        this(
                controlData.name,
                controlData.keycodes,
                controlData.dynamicX,
                controlData.dynamicY,
                controlData.width,
                controlData.height,
                controlData.isToggle,
                controlData.opacity,
                controlData.bgColor,
                controlData.strokeColor,
                controlData.strokeWidth,
                controlData.cornerRadius,
                controlData.displayInGame,
                controlData.displayInMenu,
                controlData.isSwipeable,
                controlData.passThruEnabled,
                controlData.bitmapTag
        );
        // ASTRA: copy the multi-function fields too
        this.useMenuKeycodes = controlData.useMenuKeycodes;
        this.menuKeycodes = controlData.menuKeycodes != null ? controlData.menuKeycodes.clone() : null;
        this.extraKeycodes = controlData.extraKeycodes != null ? controlData.extraKeycodes.clone() : null;
        this.keyDelays = controlData.keyDelays != null ? controlData.keyDelays.clone() : null;
        this.keyHolds = controlData.keyHolds != null ? controlData.keyHolds.clone() : null;
    }

    public static ControlData[] getSpecialButtons() {
        if (SPECIAL_BUTTONS == null) {
            SPECIAL_BUTTONS = new ControlData[]{
                    new ControlData("Keyboard", new int[]{SPECIALBTN_KEYBOARD}, "${margin} * 3 + ${width} * 2", "${margin}", false),
                    new ControlData("GUI", new int[]{SPECIALBTN_TOGGLECTRL}, "${margin}", "${bottom} - ${margin}"),
                    new ControlData("PRI", new int[]{SPECIALBTN_MOUSEPRI}, "${margin}", "${screen_height} - ${margin} * 3 - ${height} * 3"),
                    new ControlData("SEC", new int[]{SPECIALBTN_MOUSESEC}, "${margin} * 3 + ${width} * 2", "${screen_height} - ${margin} * 3 - ${height} * 3"),
                    new ControlData("Mouse", new int[]{SPECIALBTN_VIRTUALMOUSE}, "${right}", "${margin}", false),

                    new ControlData("MID", new int[]{SPECIALBTN_MOUSEMID}, "${margin}", "${margin}"),
                    new ControlData("SCROLLUP", new int[]{SPECIALBTN_SCROLLUP}, "${margin}", "${margin}"),
                    new ControlData("SCROLLDOWN", new int[]{SPECIALBTN_SCROLLDOWN}, "${margin}", "${margin}"),
                    new ControlData("MENU", new int[]{SPECIALBTN_MENU}, "${margin}", "${margin}"),
                    new ControlData("KeyboardPan", new int[]{SPECIALBTN_KEYBOARDPAN}, "${margin}", "${margin}")
            };
        }

        return SPECIAL_BUTTONS;
    }

    public static List<String> buildSpecialButtonArray() {
        if (SPECIAL_BUTTON_NAME_ARRAY == null) {
            List<String> nameList = new ArrayList<>();
            for (ControlData btn : getSpecialButtons()) {
                nameList.add("SPECIAL_" + btn.name);
            }
            SPECIAL_BUTTON_NAME_ARRAY = nameList;
            Collections.reverse(SPECIAL_BUTTON_NAME_ARRAY);
        }

        return SPECIAL_BUTTON_NAME_ARRAY;
    }

    private static float calculate(String math) {
        setExpression(math);
        return (float) builder.get().build().evaluate();
    }

    private static int[] inflateKeycodeArray(int[] keycodes) {
        int[] inflatedArray = new int[]{KeyEvent.KEYCODE_UNKNOWN, KeyEvent.KEYCODE_UNKNOWN, KeyEvent.KEYCODE_UNKNOWN, KeyEvent.KEYCODE_UNKNOWN};
        System.arraycopy(keycodes, 0, inflatedArray, 0, keycodes.length);
        return inflatedArray;
    }

    /**
     * Create a builder, keep a weak reference to it to use it with all views on first inflation
     */
    private static void buildExpressionBuilder() {
        ExpressionBuilder expressionBuilder = new ExpressionBuilder("1 + 1")
                .function(new Function("dp", 1) {
                    @Override
                    public double apply(double... args) {
                        return Tools.pxToDp((float) args[0]);
                    }
                })
                .function(new Function("px", 1) {
                    @Override
                    public double apply(double... args) {
                        return Tools.dpToPx((float) args[0]);
                    }
                });
        builder = new WeakReference<>(expressionBuilder);
    }

    /**
     * wrapper for the WeakReference to the expressionField.
     *
     * @param stringExpression the expression to set.
     */
    private static void setExpression(String stringExpression) {
        if (builder.get() == null) buildExpressionBuilder();
        builder.get().expression(stringExpression);
    }

    /**
     * Build a shared conversion map without the ControlData dependent values
     * You need to set the view dependent values before using it.
     */
    private static void buildConversionMap() {
        // Values in the map below may be always changed
        ArrayMap<String, String> keyValueMap = new ArrayMap<>(10);
        keyValueMap.put("top", "0");
        keyValueMap.put("left", "0");
        keyValueMap.put("right", "DUMMY_RIGHT");
        keyValueMap.put("bottom", "DUMMY_BOTTOM");
        keyValueMap.put("width", "DUMMY_WIDTH");
        keyValueMap.put("height", "DUMMY_HEIGHT");
        keyValueMap.put("screen_width", "DUMMY_DATA");
        keyValueMap.put("screen_height", "DUMMY_DATA");
        keyValueMap.put("margin", Integer.toString((int) ControlInterface.getMarginDistance()));
        keyValueMap.put("preferred_scale", "DUMMY_DATA");

        conversionMap = new WeakReference<>(keyValueMap);
    }

    public float insertDynamicPos(String dynamicPos, int w, int h) {
        // Insert value to ${variable}
        String insertedPos = JSONUtils.insertSingleJSONValue(dynamicPos, fillConversionMap(w, h));

        // Calculate, because the dynamic position contains some math equations
        return calculate(insertedPos);
    }

    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    public boolean containsKeycode(int keycodeToCheck) {
        for (int keycode : keycodes)
            if (keycodeToCheck == keycode)
                return true;

        return false;
    }

    /**
     * ASTRA: the keycodes this button should send right now.
     * @param menuCursorActive true while the menu cursor is shown (not grabbing the mouse)
     * @return menuKeycodes if the multi-function option is on, otherwise the normal keycodes
     */
    public int[] getActiveKeycodes(boolean menuCursorActive) {
        if (menuCursorActive && useMenuKeycodes && menuKeycodes != null) {
            return menuKeycodes;
        }
        return keycodes;
    }

    /** ASTRA: key number 0..11 of the sequence (KEYCODE_UNKNOWN when the slot is empty) */
    public int getKeycodeAt(int index) {
        if (index < 4) {
            return keycodes != null && index < keycodes.length ? keycodes[index] : KeyEvent.KEYCODE_UNKNOWN;
        }
        int extra = index - 4;
        return extraKeycodes != null && extra < extraKeycodes.length ? extraKeycodes[extra] : KeyEvent.KEYCODE_UNKNOWN;
    }

    public void setKeycodeAt(int index, int keycode) {
        if (index < 4) {
            if (keycodes != null && index < keycodes.length) keycodes[index] = keycode;
            return;
        }
        ensureSequenceArrays();
        extraKeycodes[index - 4] = keycode;
    }

    public int getDelayAt(int index) {
        return keyDelays != null && index < keyDelays.length ? keyDelays[index] : 0;
    }

    public int getHoldAt(int index) {
        return keyHolds != null && index < keyHolds.length ? keyHolds[index] : 0;
    }

    public void setDelayAt(int index, int milliseconds) {
        ensureSequenceArrays();
        keyDelays[index] = Math.max(0, milliseconds);
    }

    public void setHoldAt(int index, int milliseconds) {
        ensureSequenceArrays();
        keyHolds[index] = Math.max(0, milliseconds);
    }

    /** Make sure the sequence arrays exist with the full number of slots, so the editor can write into any slot */
    public void ensureSequenceArrays() {
        if (extraKeycodes == null || extraKeycodes.length != MAX_KEYS - 4) {
            int[] fresh = new int[MAX_KEYS - 4];
            if (extraKeycodes != null) System.arraycopy(extraKeycodes, 0, fresh, 0, Math.min(extraKeycodes.length, fresh.length));
            extraKeycodes = fresh;
        }
        if (keyDelays == null || keyDelays.length != MAX_KEYS) {
            int[] fresh = new int[MAX_KEYS];
            if (keyDelays != null) System.arraycopy(keyDelays, 0, fresh, 0, Math.min(keyDelays.length, fresh.length));
            keyDelays = fresh;
        }
        if (keyHolds == null || keyHolds.length != MAX_KEYS) {
            int[] fresh = new int[MAX_KEYS];
            if (keyHolds != null) System.arraycopy(keyHolds, 0, fresh, 0, Math.min(keyHolds.length, fresh.length));
            keyHolds = fresh;
        }
    }

    /**
     * ASTRA: true when this button needs the timed sender: it has keys beyond the first 4, or a key with a
     * delay or a hold time. Plain buttons (all old control maps) use the simple sender.
     */
    public boolean hasTiming() {
        if (extraKeycodes == null && keyDelays == null && keyHolds == null) return false;
        for (int i = 0; i < MAX_KEYS; i++) {
            if (getKeycodeAt(i) == KeyEvent.KEYCODE_UNKNOWN) continue;
            if (i >= 4 || getDelayAt(i) > 0 || getHoldAt(i) > 0) return true;
        }
        return false;
    }

    /**
     * ASTRA: make sure menuKeycodes exists and always holds 4 slots,
     * so the editor can read and write each slot safely.
     */
    public int[] getOrCreateMenuKeycodes() {
        if (menuKeycodes == null || menuKeycodes.length != 4) {
            menuKeycodes = inflateKeycodeArray(menuKeycodes == null ? new int[]{} : menuKeycodes);
        }
        return menuKeycodes;
    }

    //Getters || setters (with conversion for ease of use)
    public float getWidth() {
        return Tools.dpToPx(width);
    }

    public void setWidth(float widthInPx) {
        width = Tools.pxToDp(widthInPx);
    }

    public float getHeight() {
        return Tools.dpToPx(height);
    }

    public void setHeight(float heightInPx) {
        height = Tools.pxToDp(heightInPx);
    }

    /**
     * Fill the conversionMap with controlData dependent values.
     * The returned valueMap should NOT be kept in memory.
     *
     * @return the valueMap to use.
     */
    private Map<String, String> fillConversionMap(int w, int h) {
        ArrayMap<String, String> valueMap = conversionMap.get();
        if (valueMap == null) {
            buildConversionMap();
            valueMap = conversionMap.get();
        }

        valueMap.put("right", Float.toString(w - getWidth()));
        valueMap.put("bottom", Float.toString(h - getHeight()));
        valueMap.put("width", Float.toString(getWidth()));
        valueMap.put("height", Float.toString(getHeight()));
        valueMap.put("screen_width", Integer.toString(w));
        valueMap.put("screen_height", Integer.toString(h));
        valueMap.put("preferred_scale", Float.toString(LauncherPreferences.PREF_BUTTONSIZE));

        return valueMap;
    }

}
