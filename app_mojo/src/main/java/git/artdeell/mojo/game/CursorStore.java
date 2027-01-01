package git.artdeell.mojo.game;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * ASTRA: the cursors the user imported. A cursor is a PNG image kept in the "cursors" folder of the launcher,
 * the same way control maps are imported files that can be picked from a list. There are no built-in presets
 * besides the default arrow (the name "default") and the invisible cursor (the name "invisible").
 * The top left corner of the image is the point that clicks.
 */
public final class CursorStore {
    public static final String DEFAULT = "default";
    /** The cursor is not drawn at all, but everything else about it works as usual */
    public static final String INVISIBLE = "invisible";
    /** Imported images are shrunk to fit in this size, so a huge picture does not waste memory */
    private static final int MAX_IMPORT_SIZE = 256;

    private CursorStore() {
    }

    public static File dir(Context context) {
        File dir = new File(context.getFilesDir(), "cursors");
        if (!dir.isDirectory()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static File file(Context context, String name) {
        // The name comes from preferences, so never let it climb out of the folder
        return new File(dir(context), new File(name).getName());
    }

    /** File names of the imported cursors, sorted */
    public static List<String> list(Context context) {
        List<String> names = new ArrayList<>();
        File[] files = dir(context).listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && file.getName().toLowerCase(Locale.ROOT).endsWith(".png")) names.add(file.getName());
            }
        }
        String[] sorted = names.toArray(new String[0]);
        Arrays.sort(sorted, String.CASE_INSENSITIVE_ORDER);
        return new ArrayList<>(Arrays.asList(sorted));
    }

    /** Copy a picked image into the cursors folder as a PNG. Returns the new file name. */
    public static String importFrom(Context context, Uri uri) throws IOException {
        ContentResolver resolver = context.getContentResolver();

        String base = "cursor";
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                String display = cursor.getString(0);
                if (display != null && !display.isEmpty()) base = display;
            }
        }
        int dot = base.lastIndexOf('.');
        if (dot > 0) base = base.substring(0, dot);
        base = base.replaceAll("[^A-Za-z0-9._ -]", "_");
        if (base.isEmpty()) base = "cursor";

        // Find the size first, then decode a smaller version if the image is large
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot open the image");
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new IOException("This file is not an image");

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (bounds.outWidth / (options.inSampleSize * 2) >= MAX_IMPORT_SIZE * 2
                || bounds.outHeight / (options.inSampleSize * 2) >= MAX_IMPORT_SIZE * 2) {
            options.inSampleSize *= 2;
        }
        Bitmap bitmap;
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) throw new IOException("Cannot open the image");
            bitmap = BitmapFactory.decodeStream(in, null, options);
        }
        if (bitmap == null) throw new IOException("This file is not an image");

        int longest = Math.max(bitmap.getWidth(), bitmap.getHeight());
        if (longest > MAX_IMPORT_SIZE) {
            float factor = MAX_IMPORT_SIZE / (float) longest;
            Bitmap scaled = Bitmap.createScaledBitmap(bitmap,
                    Math.max(1, Math.round(bitmap.getWidth() * factor)),
                    Math.max(1, Math.round(bitmap.getHeight() * factor)), true);
            if (scaled != bitmap) bitmap.recycle();
            bitmap = scaled;
        }

        String name = base + ".png";
        File target = file(context, name);
        int counter = 2;
        while (target.exists()) {
            name = base + " (" + counter++ + ").png";
            target = file(context, name);
        }
        try (FileOutputStream out = new FileOutputStream(target)) {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException("Could not save the cursor");
        } finally {
            bitmap.recycle();
        }
        return name;
    }

    public static boolean delete(Context context, String name) {
        return file(context, name).delete();
    }

    /** Load a cursor image and scale it so it is about as tall as the default pointer (54 px) */
    public static Bitmap load(Context context, String name, int targetHeight) {
        File file = file(context, name);
        if (!file.isFile()) return null;
        Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath());
        if (bitmap == null) return null;
        float factor = targetHeight / (float) bitmap.getHeight();
        int width = Math.max(1, Math.round(bitmap.getWidth() * factor));
        Bitmap scaled = Bitmap.createScaledBitmap(bitmap, width, targetHeight, true);
        if (scaled != bitmap) bitmap.recycle();
        return scaled;
    }
}
