package git.artdeell.mojo.prefs.screens;

import android.app.AlertDialog;
import android.content.Context;
import android.net.Uri;
import android.content.SharedPreferences;
import android.os.Bundle;

import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.game.CursorStore;
import git.artdeell.mojo.prefs.CustomSeekBarPreference;
import git.artdeell.mojo.prefs.LauncherPreferences;

import java.util.ArrayList;
import java.util.List;

public class LauncherPreferenceControlFragment extends LauncherPreferenceFragment {
    private boolean mGyroAvailable = false;

    // ASTRA: pick an image from the phone and add it to the cursor list
    private final ActivityResultLauncher<String[]> mCursorPicker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::onCursorPicked);
    @Override
    public void onCreatePreferences(Bundle b, String str) {
        // Get values
        int longPressTrigger = LauncherPreferences.PREF_LONGPRESS_TRIGGER;
        int prefButtonSize = (int) LauncherPreferences.PREF_BUTTONSIZE;
        int mouseScale = (int) (LauncherPreferences.PREF_MOUSESCALE * 100);
        int gyroSampleRate = LauncherPreferences.PREF_GYRO_SAMPLE_RATE;
        float mouseSpeed = LauncherPreferences.PREF_MOUSESPEED;
        float gyroSpeed = LauncherPreferences.PREF_GYRO_SENSITIVITY;
        float joystickDeadzone = LauncherPreferences.PREF_DEADZONE_SCALE;


        //Triggers a write for some reason which resets the value
        addPreferencesFromResource(R.xml.pref_control);

        CustomSeekBarPreference seek2 = requirePreference("timeLongPressTrigger",
                CustomSeekBarPreference.class);
        seek2.setValue(longPressTrigger);
        seek2.setSuffix(" ms");

        CustomSeekBarPreference seek3 = requirePreference("buttonscale",
                CustomSeekBarPreference.class);
        seek3.setValue(prefButtonSize);
        seek3.setSuffix(" %");

        CustomSeekBarPreference seek4 = requirePreference("mousescale",
                CustomSeekBarPreference.class);
        seek4.setValue(mouseScale);
        seek4.setSuffix(" %");

        CustomSeekBarPreference seek6 = requirePreference("mousespeed",
                CustomSeekBarPreference.class);
        seek6.setValue((int)(mouseSpeed *100f));
        seek6.setSuffix(" %");

        CustomSeekBarPreference deadzoneSeek = requirePreference("gamepad_deadzone_scale",
                CustomSeekBarPreference.class);
        deadzoneSeek.setValue((int) (joystickDeadzone * 100f));
        deadzoneSeek.setSuffix(" %");

        CustomSeekBarPreference buttonTransparency = requirePreference("buttonTransparency",
                CustomSeekBarPreference.class);
        buttonTransparency.setValue(LauncherPreferences.PREF_BUTTON_TRANSPARENCY);
        buttonTransparency.setSuffix(" %");


        Context context = getContext();
        if(context != null) {
            mGyroAvailable = Tools.deviceSupportsGyro(context);
        }
        PreferenceCategory gyroCategory =  requirePreference("gyroCategory",
                PreferenceCategory.class);
        gyroCategory.setVisible(mGyroAvailable);

        CustomSeekBarPreference gyroSensitivitySeek = requirePreference("gyroSensitivity",
                CustomSeekBarPreference.class);
        gyroSensitivitySeek.setValue((int) (gyroSpeed*100f));
        gyroSensitivitySeek.setSuffix(" %");

        CustomSeekBarPreference gyroSampleRateSeek = requirePreference("gyroSampleRate",
                CustomSeekBarPreference.class);
        gyroSampleRateSeek.setValue(gyroSampleRate);
        gyroSampleRateSeek.setSuffix(" ms");

        Preference cursorPref = requirePreference("cursorImport");
        updateCursorSummary(cursorPref);
        cursorPref.setOnPreferenceClickListener(preference -> {
            showCursorDialog(preference);
            return true;
        });
        computeVisibility();
    }

    /* ASTRA: custom cursor. There are no presets, only the default arrow and the images the user imported. */

    private String currentCursor() {
        String name = LauncherPreferences.DEFAULT_PREF.getString("cursorStyle", CursorStore.DEFAULT);
        if (name == null || name.isEmpty()) return CursorStore.DEFAULT;
        // A name whose file is gone (or an old preset name) means the default arrow
        Context context = getContext();
        if (context != null && !CursorStore.DEFAULT.equals(name) && !CursorStore.INVISIBLE.equals(name)
                && !CursorStore.file(context, name).isFile()) {
            return CursorStore.DEFAULT;
        }
        return name;
    }

    private void updateCursorSummary(Preference preference) {
        String name = currentCursor();
        String summary = name;
        if (CursorStore.DEFAULT.equals(name)) summary = "Default arrow";
        else if (CursorStore.INVISIBLE.equals(name)) summary = "Invisible (works as usual)";
        preference.setSummary(summary);
    }

    private void selectCursor(String name) {
        LauncherPreferences.DEFAULT_PREF.edit().putString("cursorStyle", name).apply();
        LauncherPreferences.PREF_CURSOR_STYLE = name;
        Preference preference = findPreference("cursorImport");
        if (preference != null) updateCursorSummary(preference);
    }

    private void onCursorPicked(Uri uri) {
        Context context = getContext();
        if (uri == null || context == null) return;
        try {
            String name = CursorStore.importFrom(context, uri);
            selectCursor(name);
            Toast.makeText(context, "Cursor imported: " + name, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(context, "Could not import the cursor: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void showCursorDialog(Preference preference) {
        final Context context = getContext();
        if (context == null) return;

        final List<String> names = new ArrayList<>();
        names.add(CursorStore.DEFAULT);
        names.add(CursorStore.INVISIBLE);
        names.addAll(CursorStore.list(context));

        final String[] labels = new String[names.size()];
        int checked = 0;
        String current = currentCursor();
        for (int i = 0; i < names.size(); i++) {
            labels[i] = i == 0 ? "Default arrow" : (i == 1 ? "Invisible" : names.get(i));
            if (names.get(i).equals(current)) checked = i;
        }
        final int[] selected = {checked};

        new AlertDialog.Builder(context)
                .setTitle("Cursor")
                .setSingleChoiceItems(labels, checked, (dialog, which) -> selected[0] = which)
                .setPositiveButton("Use", (dialog, which) -> selectCursor(names.get(selected[0])))
                .setNeutralButton("Import image", (dialog, which) -> mCursorPicker.launch(new String[]{"image/*"}))
                .setNegativeButton("Delete", (dialog, which) -> {
                    int index = selected[0];
                    if (index <= 1) {
                        Toast.makeText(context, "The default arrow and the invisible cursor cannot be deleted.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String name = names.get(index);
                    CursorStore.delete(context, name);
                    if (name.equals(currentCursor()) || CursorStore.DEFAULT.equals(currentCursor())) {
                        selectCursor(CursorStore.DEFAULT);
                    } else {
                        updateCursorSummary(preference);
                    }
                })
                .show();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences p, String s) {
        super.onSharedPreferenceChanged(p, s);
        computeVisibility();
    }

    private void computeVisibility(){
        requirePreference("timeLongPressTrigger").setVisible(!LauncherPreferences.PREF_DISABLE_GESTURES);
        requirePreference("gyroSensitivity").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
        requirePreference("gyroSampleRate").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
        requirePreference("gyroInvertX").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
        requirePreference("gyroInvertY").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
        requirePreference("gyroSmoothing").setVisible(LauncherPreferences.PREF_ENABLE_GYRO);
    }

}
