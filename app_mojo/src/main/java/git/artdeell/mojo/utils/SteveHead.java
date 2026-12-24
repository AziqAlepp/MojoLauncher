package git.artdeell.mojo.utils;

import android.graphics.Bitmap;

/**
 * ASTRA: the head shown for offline (local) accounts. The 8x8 pixels are the face of Steve's skin texture,
 * blown up without smoothing so it stays sharp. The pixels live in code, so no image file is needed.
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
        final int[][] pixels = {
                {0xFF2F200D, 0xFF2B1E0D, 0xFF2F1F0F, 0xFF281C0B, 0xFF241808, 0xFF261A0A, 0xFF2B1E0D, 0xFF2A1D0D},
                {0xFF2B1E0D, 0xFF2B1E0D, 0xFF2B1E0D, 0xFF332411, 0xFF422A12, 0xFF3F2A15, 0xFF2C1E0E, 0xFF281C0B},
                {0xFF2B1E0D, 0xFFB6896C, 0xFFBD8E72, 0xFFC69680, 0xFFBD8B72, 0xFFBD8E74, 0xFFAC765A, 0xFF342512},
                {0xFFAA7D66, 0xFFB4846D, 0xFFAA7D66, 0xFFAD806D, 0xFF9C725C, 0xFFBB8972, 0xFF9C694C, 0xFF9C694C},
                {0xFFB4846D, 0xFFFFFFFF, 0xFF2521AB, 0xFFB57B67, 0xFFBB8972, 0xFF2521AB, 0xFFFFFFFF, 0xFFAA7D66},
                {0xFF9C6346, 0xFFB37B62, 0xFFB78272, 0xFF6A4030, 0xFF6A4030, 0xFFBE886C, 0xFFA26A47, 0xFF805334},
                {0xFF905E43, 0xFF965F40, 0xFF41210C, 0xFF8A4C3D, 0xFF8A4C3D, 0xFF45220E, 0xFF8F5E3E, 0xFF815339},
                {0xFF6F452C, 0xFF6D432A, 0xFF41210C, 0xFF421D0A, 0xFF45220E, 0xFF45220E, 0xFF83553B, 0xFF7A4E33},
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
