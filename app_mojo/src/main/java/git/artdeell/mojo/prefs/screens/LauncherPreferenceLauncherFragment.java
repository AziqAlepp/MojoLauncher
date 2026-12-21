package git.artdeell.mojo.prefs.screens;

import android.Manifest;
import android.app.Activity;
import android.os.Bundle;

import androidx.preference.Preference;

import git.artdeell.mojo.LauncherActivity;
import git.artdeell.mojo.R;

/**
 * ASTRA: the "Launcher" category of the settings page (language and notification permission).
 * These two used to sit on the root settings screen next to the category list.
 */
public class LauncherPreferenceLauncherFragment extends LauncherPreferenceFragment {

    @Override
    public void onCreatePreferences(Bundle b, String str) {
        mVisibilityUpdater = this::updateNotificationVisibility;
        addPreferencesFromResource(R.xml.pref_astra_launcher);

        Preference requestNotification = requirePreference("notification_permission_request");
        Activity activity = getActivity();
        if (activity instanceof LauncherActivity) {
            requestNotification.setOnPreferenceClickListener(preference -> {
                ((LauncherActivity) activity).askForPermission(33, Manifest.permission.POST_NOTIFICATIONS);
                return true;
            });
        } else {
            requestNotification.setVisible(false);
        }
        updateNotificationVisibility();
    }

    private void updateNotificationVisibility() {
        requirePreference("notification_permission_request")
                .setVisible(!getLauncherActivity().checkForPermission(33, Manifest.permission.POST_NOTIFICATIONS));
    }
}
