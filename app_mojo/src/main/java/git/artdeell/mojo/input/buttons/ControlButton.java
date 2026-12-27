package git.artdeell.mojo.input.buttons;

import static git.artdeell.mojo.CallbackBridge.sendMouseButton;

import android.annotation.SuppressLint;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

import git.artdeell.mojo.game.GameActivity;

import git.artdeell.mojo.R;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.input.ControlData;
import git.artdeell.mojo.input.ControlLayout;
import git.artdeell.mojo.input.handleview.EditControlSideDialog;
import git.artdeell.mojo.prefs.LauncherPreferences;

import git.artdeell.mojo.CallbackBridge;

import static git.artdeell.mojo.input.buttons.BackgroundTint.DEFAULT_TINT_LIST;
import static git.artdeell.mojo.input.buttons.BackgroundTint.TOGGLE_TINT_LIST;
import static git.artdeell.mojo.game.platform.Platform.PLATFORM;
import java.util.ArrayList;

@SuppressLint({"ViewConstructor", "AppCompatCustomView"})
public class ControlButton extends TextView implements ControlInterface {
    private final Paint mRectPaint = new Paint();
    protected ControlData mProperties;
    private final ControlLayout mControlLayout;

    /* Cache value from the ControlData radius for drawing purposes */
    private float mComputedRadius;
    private boolean mHasBitmap;

    protected boolean mIsToggled = false;

    // ASTRA: multi-function button support.
    // true = the game has grabbed the mouse (in-game), false = the menu cursor is active.
    private boolean mIsGrabbing = true;
    // The keycodes that were sent on press, so the release sends the exact same ones
    // even if the grab state changes while the button is held.
    private int[] mPressedKeycodes = null;

    // ASTRA: timed key sequence (see ControlData.hasTiming). Every scheduled step is kept so it can be cancelled.
    private static final int MIN_PRESS_MS = 40;
    private final ArrayList<Runnable> mPendingSteps = new ArrayList<>();
    private final boolean[] mSequenceDown = new boolean[ControlData.MAX_KEYS];
    private boolean mButtonReleased = true;
    private long mSequenceId = 0;

    public ControlButton(ControlLayout layout, ControlData properties) {
        super(layout.getContext());
        mControlLayout = layout;
        setGravity(Gravity.CENTER);
        setAllCaps(LauncherPreferences.PREF_BUTTON_ALL_CAPS);
        setTextColor(Color.WHITE);
        setPadding(4, 4, 4, 4);
        setTextSize(14); // Nullify the default size setting
        setOutlineProvider(null); // Disable shadow casting, removing one drawing pass

        //setOnLongClickListener(this);

        //When a button is created, the width/height has yet to be processed to fit the scaling.
        setProperties(preProcessProperties(properties, layout));

        injectBehaviors();
    }

    @Override
    public View getControlView() {return this;}

    public ControlData getProperties() {
        return mProperties;
    }

    @Override
    public void onGrabState(boolean isGrabbing) {
        // ASTRA: remember whether we are in-game or in a menu, then keep the normal behavior
        mIsGrabbing = isGrabbing;
        ControlInterface.super.onGrabState(isGrabbing);
    }

    private void setupBitmapTint() {
        BackgroundTint.applyToggleTint(getContext());
        ColorStateList tintStateList = mProperties.isToggle ? TOGGLE_TINT_LIST : DEFAULT_TINT_LIST;
        setBackgroundTintList(tintStateList);
        setBackgroundTintMode(PorterDuff.Mode.SRC_ATOP);
    }

    private void setupNormalTint() {
        mComputedRadius = ControlInterface.super.computeCornerRadius(mProperties.cornerRadius);
        setBackgroundTintList(null);
        if (mProperties.isToggle) {
            //For the toggle layer
            final TypedValue value = new TypedValue();
            getContext().getTheme().resolveAttribute(R.attr.colorAccent, value, true);
            mRectPaint.setColor(value.data);
            mRectPaint.setAlpha(BackgroundTint.BACKGROUND_TOGGLE_TINT_ALPHA);
        } else {
            mRectPaint.setColor(Color.WHITE);
            mRectPaint.setAlpha(BackgroundTint.BACKGROUND_DEFAULT_TINT_ALPHA);
        }
    }

    public void setProperties(ControlData properties, boolean changePos) {
        mProperties = properties;
        ControlInterface.super.setProperties(properties, changePos);

        mHasBitmap = Tools.isValidString(mProperties.bitmapTag);

        if(mHasBitmap) setupBitmapTint();
        else setupNormalTint();

        setText(properties.name);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        // Bitmap uses a tint list, so don't do any custom rendering
        if(mHasBitmap || !isActivated()) return;
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), mComputedRadius, mComputedRadius, mRectPaint);
    }

    @Override
    public boolean isActivated() {
        // Any possible side effects?
        return super.isActivated() || (mProperties.isToggle && mIsToggled);
    }

    public void loadEditValues(EditControlSideDialog editControlPopup){
        editControlPopup.loadValues(getProperties());
    }

    /** Add another instance of the ControlButton to the parent layout */
    public void cloneButton(){
        ControlData cloneData = new ControlData(getProperties());
        cloneData.dynamicX = "0.5 * ${screen_width}";
        cloneData.dynamicY = "0.5 * ${screen_height}";
        ((ControlLayout) getParent()).addControlButton(cloneData);
    }

    /** Remove any trace of this button from the layout */
    public void removeButton() {
        ControlLayout parent = getControlLayoutParent();
        if(parent == null) return;
        parent.getLayout().mControlDataList.remove(getProperties());
        parent.removeView(this);
    }

    @Override
    public void handlePressed() {
        if(!getProperties().isToggle){
            sendKeyPresses(true);
        }
    }

    @Override
    public void handleReleased() {
        if(!triggerToggle()) {
            sendKeyPresses(false);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        ControlData properties = getProperties();
        int action = event.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_UP: // 1
            case MotionEvent.ACTION_CANCEL: // 3
            case MotionEvent.ACTION_POINTER_UP: // 6
                if(properties.passThruEnabled){
                    //Send the event to be taken as a mouse action
                    View gameSurface = getControlLayoutParent().getGameSurface();
                    if(gameSurface != null) gameSurface.dispatchTouchEvent(event);
                }
                break;
        }

        if(getProperties().isSwipeable) {
            getControlLayoutParent().onTouch(this, event);
            return true;
        }

        switch (action){
            case MotionEvent.ACTION_DOWN: // 0
            case MotionEvent.ACTION_POINTER_DOWN: // 5
                handlePressed();
                break;
            case MotionEvent.ACTION_UP: // 1
            case MotionEvent.ACTION_CANCEL: // 3
            case MotionEvent.ACTION_POINTER_UP: // 6
                handleReleased();
                break;
            default:
                return false;
        }

        return super.onTouchEvent(event);
    }



    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    public boolean triggerToggle(){
        //returns true a the toggle system is triggered
        if(mProperties.isToggle){
            mIsToggled = !mIsToggled;
            invalidate();
            sendKeyPresses(mIsToggled);
            return true;
        }
        return false;
    }

    public void sendKeyPresses(boolean isDown){
        setActivated(isDown);

        // ASTRA: a button with extra keys or timing uses the timed sender. While the menu cursor uses the second
        // mapping, the simple sender below is used, like before.
        boolean menuMapping = !mIsGrabbing && mProperties.useMenuKeycodes && mProperties.menuKeycodes != null;
        if(!menuMapping && mProperties.hasTiming()) {
            sendSequence(isDown);
            return;
        }

        // ASTRA: pick the keycodes for the current state (in-game or menu cursor).
        // On press we choose and remember them, on release we reuse the same set.
        int[] keycodes;
        if(isDown || mPressedKeycodes == null) {
            keycodes = mProperties.getActiveKeycodes(!mIsGrabbing);
            mPressedKeycodes = keycodes;
        } else {
            keycodes = mPressedKeycodes;
        }

        for(int keycode : keycodes){
            // An empty slot holds KEYCODE_UNKNOWN. Skipping it saves up to 3 useless calls per press and release.
            if(keycode == KeyEvent.KEYCODE_UNKNOWN) continue;
            sendOneKey(keycode, isDown);
        }

        if(!isDown) mPressedKeycodes = null;
    }

    private void sendOneKey(int keycode, boolean isDown){
        if(keycode >= KeyEvent.KEYCODE_UNKNOWN){
            CallbackBridge.setModifiers(keycode, isDown);
            int modifiers = CallbackBridge.getCurrentMods();
            PLATFORM.sendKeyEvent(keycode, isDown ? 1 : 0, modifiers);
        }else{
            sendSpecialKey(keycode, isDown);
        }
    }

    /* ASTRA: timed key sequence */

    private void sendSequence(boolean isDown){
        if(isDown) {
            // A new press starts clean: let go of anything still down from the last one
            releaseSequenceNow();
            mButtonReleased = false;
            final long id = ++mSequenceId;
            for(int i = 0; i < ControlData.MAX_KEYS; i++) {
                final int keycode = mProperties.getKeycodeAt(i);
                if(keycode == KeyEvent.KEYCODE_UNKNOWN) continue;
                final int index = i;
                final int hold = Math.max(0, mProperties.getHoldAt(i));
                final int delay = Math.max(0, mProperties.getDelayAt(i));
                if(delay == 0) pressStep(id, index, keycode, hold);
                else scheduleStep(delay, () -> pressStep(id, index, keycode, hold));
            }
        }else{
            mButtonReleased = true;
            // Keys without a hold time follow the finger. A key that has not gone down yet will be let go
            // right after it goes down, so a quick tap still plays the whole sequence.
            for(int i = 0; i < ControlData.MAX_KEYS; i++) {
                if(!mSequenceDown[i] || mProperties.getHoldAt(i) > 0) continue;
                sendOneKey(mProperties.getKeycodeAt(i), false);
                mSequenceDown[i] = false;
            }
        }
    }

    private void pressStep(long id, int index, int keycode, int hold){
        if(id != mSequenceId) return;
        sendOneKey(keycode, true);
        mSequenceDown[index] = true;
        if(hold > 0) {
            scheduleStep(hold, () -> releaseStep(id, index, keycode));
        }else if(mButtonReleased) {
            scheduleStep(MIN_PRESS_MS, () -> releaseStep(id, index, keycode));
        }
    }

    private void releaseStep(long id, int index, int keycode){
        if(id != mSequenceId || !mSequenceDown[index]) return;
        sendOneKey(keycode, false);
        mSequenceDown[index] = false;
    }

    private void scheduleStep(long delayMs, Runnable step){
        Runnable wrapper = new Runnable() {
            @Override
            public void run() {
                mPendingSteps.remove(this);
                step.run();
            }
        };
        mPendingSteps.add(wrapper);
        postDelayed(wrapper, delayMs);
    }

    /** Cancel everything that is waiting and let go of every key of the sequence that is still down */
    private void releaseSequenceNow(){
        for(Runnable pending : mPendingSteps) removeCallbacks(pending);
        mPendingSteps.clear();
        mSequenceId++;
        for(int i = 0; i < ControlData.MAX_KEYS; i++) {
            if(!mSequenceDown[i]) continue;
            sendOneKey(mProperties.getKeycodeAt(i), false);
            mSequenceDown[i] = false;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        // Never leave a key stuck down when the button goes away
        releaseSequenceNow();
        super.onDetachedFromWindow();
    }

    private void sendSpecialKey(int keycode, boolean isDown){
        switch (keycode) {
            case ControlData.SPECIALBTN_KEYBOARD:
                if(isDown) GameActivity.switchKeyboardState(false);
                break;

            case ControlData.SPECIALBTN_KEYBOARDPAN:
                if(isDown) GameActivity.switchKeyboardState(true);
                break;

            case ControlData.SPECIALBTN_TOGGLECTRL:
                if(isDown)getControlLayoutParent().toggleControlVisible();
                break;

            case ControlData.SPECIALBTN_VIRTUALMOUSE:
                if(isDown) GameActivity.toggleMouse(getContext());
                break;

            case ControlData.SPECIALBTN_MOUSEPRI:
                sendMouseButton(MotionEvent.BUTTON_PRIMARY, isDown);
                break;

            case ControlData.SPECIALBTN_MOUSEMID:
                sendMouseButton(MotionEvent.BUTTON_TERTIARY, isDown);
                break;

            case ControlData.SPECIALBTN_MOUSESEC:
                sendMouseButton(MotionEvent.BUTTON_SECONDARY, isDown);
                break;

            case ControlData.SPECIALBTN_SCROLLDOWN:
                if (!isDown) CallbackBridge.sendScroll(0, 1d);
                break;

            case ControlData.SPECIALBTN_SCROLLUP:
                if (!isDown) CallbackBridge.sendScroll(0, -1d);
                break;
            case ControlData.SPECIALBTN_MENU:
                mControlLayout.notifyAppMenu();
                break;
        }
    }

    @Override
    public boolean hasOverlappingRendering() {
        return false;
    }
}
