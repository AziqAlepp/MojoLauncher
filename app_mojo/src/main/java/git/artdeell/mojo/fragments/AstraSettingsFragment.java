package git.artdeell.mojo.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;

import git.artdeell.mojo.R;
import git.artdeell.mojo.prefs.BackButtonPreference;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceControlFragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceExperimentalFragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceJavaFragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceLauncherFragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceMiscellaneousFragment;
import git.artdeell.mojo.prefs.screens.LauncherPreferenceVideoFragment;

import java.util.ArrayList;
import java.util.List;

/**
 * ASTRA: settings page with the categories in a column on the left and the selected
 * settings screen on the right, instead of one long list that opens a new screen for each category.
 * The screens themselves are the existing preference fragments, hosted inside this page.
 */
public class AstraSettingsFragment extends Fragment {
    public static final String TAG = "AstraSettingsFragment";
    private static final String STATE_SELECTED = "astra_settings_selected";

    private static class Category {
        final String label;
        final int icon;
        final Class<? extends Fragment> screen;

        Category(String label, int icon, Class<? extends Fragment> screen) {
            this.label = label;
            this.icon = icon;
            this.screen = screen;
        }
    }

    private static final Category[] CATEGORIES = {
            new Category("Video", R.drawable.ic_px_image, LauncherPreferenceVideoFragment.class),
            new Category("Controls", R.drawable.ic_px_gamepad, LauncherPreferenceControlFragment.class),
            new Category("Java", R.drawable.ic_px_java, LauncherPreferenceJavaFragment.class),
            new Category("Misc", R.drawable.ic_px_alt_sliders, LauncherPreferenceMiscellaneousFragment.class),
            new Category("Experimental", R.drawable.ic_px_experiment, LauncherPreferenceExperimentalFragment.class),
            new Category("Launcher", R.drawable.ic_px_translate, LauncherPreferenceLauncherFragment.class),
    };

    private final List<View> mItems = new ArrayList<>();
    private int mSelected = 0;

    public AstraSettingsFragment() {
        super(R.layout.fragment_astra_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        LinearLayout categories = view.findViewById(R.id.settings_categories);
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        mItems.clear();
        for (int i = 0; i < CATEGORIES.length; i++) {
            final int index = i;
            View item = inflater.inflate(R.layout.item_astra_settings_category, categories, false);
            ((ImageView) item.findViewById(R.id.cat_icon)).setImageResource(CATEGORIES[i].icon);
            ((TextView) item.findViewById(R.id.cat_label)).setText(CATEGORIES[i].label);
            item.setOnClickListener(v -> select(index));
            categories.addView(item);
            mItems.add(item);
        }

        // The screens carry a "Back to the last screen" row of their own, the rail replaces it here
        getChildFragmentManager().registerFragmentLifecycleCallbacks(new FragmentManager.FragmentLifecycleCallbacks() {
            @Override
            public void onFragmentViewCreated(@NonNull FragmentManager fm, @NonNull Fragment f,
                                              @NonNull View v, @Nullable Bundle savedInstanceState) {
                if (f instanceof PreferenceFragmentCompat) hideBackRow((PreferenceFragmentCompat) f);
            }
        }, false);

        if (savedInstanceState == null) {
            select(0);
        } else {
            // The child fragment is restored by the system, only the highlight needs to come back
            mSelected = savedInstanceState.getInt(STATE_SELECTED, 0);
            highlight(mSelected);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SELECTED, mSelected);
    }

    private void highlight(int index) {
        for (int i = 0; i < mItems.size(); i++) {
            mItems.get(i).setSelected(i == index);
        }
    }

    private void select(int index) {
        FragmentManager manager = getChildFragmentManager();
        if (manager.isStateSaved()) return;

        mSelected = index;
        highlight(index);

        // Leave any screen opened from inside the previous category (for example the gamepad mapper)
        manager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);

        Fragment screen = manager.getFragmentFactory().instantiate(
                requireContext().getClassLoader(), CATEGORIES[index].screen.getName());
        manager.beginTransaction()
                .setReorderingAllowed(true)
                .replace(R.id.settings_content, screen, "astra_settings_" + index)
                .commit();
    }

    private void hideBackRow(PreferenceFragmentCompat fragment) {
        PreferenceScreen screen = fragment.getPreferenceScreen();
        if (screen == null) return;
        for (int i = 0; i < screen.getPreferenceCount(); i++) {
            Preference preference = screen.getPreference(i);
            if (preference instanceof BackButtonPreference) preference.setVisible(false);
        }
    }
}
