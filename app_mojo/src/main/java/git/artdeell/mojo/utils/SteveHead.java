package git.artdeell.mojo.utils;

import android.graphics.Bitmap;

/**
 * ASTRA: the head shown for offline (local) accounts. It is an 8x8 pixel drawing of Steve's face, blown up
 * without smoothing so it stays sharp. It is drawn in code, so no image file is needed.
 */
public final class SteveHead {
    private static Bitmap sHead;

    private SteveHead() {
    }

    public static synchronized Bitmap get() {
        if (sHead == null) sHead = build();
        return sHead;
    }

    private static Bitmap build() {
        final int h = 0xFF4A3322; // hair
        final int s = 0xFFC69674; // skin
        final int d = 0xFFA8745A; // nose
        final int w = 0xFFFFFFFF; // eye white
        final int b = 0xFF4A3F9E; // eye color
        final int m = 0xFF5B3A29; // mouth

        final int[][] pixels = {
                {h, h, h, h, h, h, h, h},
                {h, h, h, h, h, h, h, h},
                {h, s, s, s, s, s, s, h},
                {s, s, s, s, s, s, s, s},
                {s, w, b, s, s, b, w, s},
                {s, s, s, d, d, s, s, s},
                {s, s, m, m, m, m, s, s},
                {s, s, s, s, s, s, s, s},
        };

        Bitmap small = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) small.setPixel(x, y, pixels[y][x]);
        }
        Bitmap big = Bitmap.createScaledBitmap(small, 96, 96, false);
        if (big != small) small.recycle();
        return big;
    }
}
