package git.artdeell.mojo.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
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
    // ASTRA: colors for the built-in cursor styles
    private static final int ASTRA_BLUE = 0xFF2F5BFF;
    private static final int ASTRA_WHITE = 0xFFFFFFFF;

    private final Paint customCursorPaint = new Paint();
    private final Drawable cursorDrawable;
    private final Paint astraFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint astraStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path astraArrowPath = new Path();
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

        // ASTRA: arrow shape drawn in the same 36x54 box as the default pointer
        astraArrowPath.moveTo(3f, 3f);
        astraArrowPath.lineTo(3f, 39f);
        astraArrowPath.lineTo(12f, 30.8f);
        astraArrowPath.lineTo(18.8f, 46.5f);
        astraArrowPath.lineTo(24.8f, 43.8f);
        astraArrowPath.lineTo(18f, 28.5f);
        astraArrowPath.lineTo(30f, 28.5f);
        astraArrowPath.close();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (noDraw) return;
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
        String style = LauncherPreferences.PREF_CURSOR_STYLE;
        if (style == null) style = "default";

        switch (style) {
            case "astra":
                astraFillPaint.setStyle(Paint.Style.FILL);
                astraFillPaint.setColor(ASTRA_BLUE);
                astraStrokePaint.setStyle(Paint.Style.STROKE);
                astraStrokePaint.setColor(ASTRA_WHITE);
                astraStrokePaint.setStrokeWidth(2.5f);
                astraStrokePaint.setStrokeJoin(Paint.Join.ROUND);
                canvas.drawPath(astraArrowPath, astraFillPaint);
                canvas.drawPath(astraArrowPath, astraStrokePaint);
                break;

            case "dot":
                // Centered on the cursor position
                astraFillPaint.setStyle(Paint.Style.FILL);
                astraFillPaint.setColor(ASTRA_WHITE);
                astraStrokePaint.setStyle(Paint.Style.STROKE);
                astraStrokePaint.setColor(ASTRA_BLUE);
                astraStrokePaint.setStrokeWidth(3f);
                canvas.drawCircle(0f, 0f, 9f, astraFillPaint);
                canvas.drawCircle(0f, 0f, 9f, astraStrokePaint);
                break;

            case "cross":
                // Centered on the cursor position: blue outline first, white line on top
                astraStrokePaint.setStyle(Paint.Style.STROKE);
                astraStrokePaint.setStrokeCap(Paint.Cap.ROUND);
                astraStrokePaint.setColor(ASTRA_BLUE);
                astraStrokePaint.setStrokeWidth(6f);
                drawCross(canvas, astraStrokePaint);
                astraStrokePaint.setColor(ASTRA_WHITE);
                astraStrokePaint.setStrokeWidth(3f);
                drawCross(canvas, astraStrokePaint);
                astraStrokePaint.setStrokeCap(Paint.Cap.BUTT);
                break;

            default:
                cursorDrawable.draw(canvas);
                break;
        }
    }

    private void drawCross(Canvas canvas, Paint paint) {
        canvas.drawLine(-14f, 0f, -4f, 0f, paint);
        canvas.drawLine(4f, 0f, 14f, 0f, paint);
        canvas.drawLine(0f, -14f, 0f, -4f, paint);
        canvas.drawLine(0f, 4f, 0f, 14f, paint);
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
