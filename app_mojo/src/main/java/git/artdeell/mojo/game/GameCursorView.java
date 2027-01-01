package git.artdeell.mojo.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import git.artdeell.mojo.game.platform.Platform;
import git.artdeell.mojo.game.platform.cursor.PlatformCursor;
import git.artdeell.mojo.game.platform.cursor.PlatformCursorImplementor;
import git.artdeell.mojo.prefs.LauncherPreferences;

import git.artdeell.mojo.R;

/**
 * A view that draws the platform cursor on the screen
 */
public class GameCursorView extends View implements PlatformCursorImplementor {
    private final Paint customCursorPaint = new Paint();
    private final Drawable cursorDrawable;
    // ASTRA: the cursor image the user imported (null means the default arrow)
    private Bitmap importedCursor;
    private String importedCursorName;
    private boolean noDraw = false;
    private float mouseScale = 1f;

    public GameCursorView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public GameCursorView(Context context) {
        this(context, null);
    }

    public GameCursorView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public GameCursorView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        cursorDrawable = ContextCompat.getDrawable(context, R.drawable.ic_mouse_pointer);
        assert cursorDrawable != null;
        cursorDrawable.setBounds(0, 0, 36, 54);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (noDraw) return;
        // ASTRA: the invisible cursor draws nothing. Moving, clicking and dragging work exactly as before.
        if (CursorStore.INVISIBLE.equals(LauncherPreferences.PREF_CURSOR_STYLE)) return;
        // Scale coordinates back to the full unresized screen size
        int dx = (int) (Platform.cursorX * ((GameView)getParent()).cursorRatioX);
        int dy = (int) (Platform.cursorY * ((GameView)getParent()).cursorRatioY);
        canvas.translate(dx, dy);
        PlatformCursor cursor = Platform.getCursor();
        canvas.scale(mouseScale, mouseScale);
        if (cursor == null) {
            drawStyledCursor(canvas);
        } else {
            canvas.drawBitmap(cursor.bitmap, -cursor.hotX, -cursor.hotY, customCursorPaint);
        }
    }

    /** ASTRA: draw the cursor chosen in Settings. The origin is the cursor position. */
    private void drawStyledCursor(Canvas canvas) {
        Bitmap imported = getImportedCursor();
        if (imported != null) {
            // The top left corner of the image is the click point
            canvas.drawBitmap(imported, 0f, 0f, customCursorPaint);
        } else {
            cursorDrawable.draw(canvas);
        }
    }

    /** Load the imported cursor once, then reuse it. Returns null for the default arrow. */
    private Bitmap getImportedCursor() {
        String name = LauncherPreferences.PREF_CURSOR_STYLE;
        if (name == null || name.isEmpty() || CursorStore.DEFAULT.equals(name)) {
            importedCursor = null;
            importedCursorName = null;
            return null;
        }
        if (!name.equals(importedCursorName)) {
            importedCursorName = name;
            // Old preset names ("astra", "dot", "cross") have no file, so they fall back to the default arrow
            importedCursor = CursorStore.load(getContext(), name, 54);
        }
        return importedCursor;
    }

    @Override
    public void onCursorPosition() {
        if (!noDraw) post(this::invalidate);
    }

    @Override
    public void onCursorChanged() {
        post(this::invalidate);
    }

    @Override
    public void onGrabState(boolean isGrabbing) {
        noDraw = isGrabbing;
        invalidate();
    }

    public void setCursorScale(float scale) {
        this.mouseScale = scale;
    }
}
