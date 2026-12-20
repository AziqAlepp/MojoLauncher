package git.artdeell.mojo.fragments;

import static git.artdeell.mojo.Tools.openPath;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.utils.FileUtils;
import git.artdeell.mojo.utils.interfaces.SimpleTextWatcher;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * ASTRA: lists the mods of the selected instance and lets the user turn each one on or off.
 * A mod is turned off by renaming "name.jar" to "name.jar.disabled", which the game ignores.
 * Turning it back on renames the file back, so nothing is ever deleted.
 */
public class ModManagerFragment extends Fragment {
    public static final String TAG = "ModManagerFragment";

    private static final String JAR_SUFFIX = ".jar";
    private static final String DISABLED_SUFFIX = ".disabled";

    private static class ModEntry {
        File file;
        boolean disabled;

        ModEntry(File file, boolean disabled) {
            this.file = file;
            this.disabled = disabled;
        }

        String displayName() {
            String name = file.getName();
            if (name.endsWith(JAR_SUFFIX + DISABLED_SUFFIX)) {
                return name.substring(0, name.length() - (JAR_SUFFIX.length() + DISABLED_SUFFIX.length()));
            }
            if (name.endsWith(JAR_SUFFIX)) {
                return name.substring(0, name.length() - JAR_SUFFIX.length());
            }
            return name;
        }
    }

    private final List<ModEntry> mAllMods = new ArrayList<>();
    private final List<ModEntry> mShownMods = new ArrayList<>();

    private ModAdapter mAdapter;
    private ListView mList;
    private TextView mEmpty, mSummary;
    private EditText mSearch;
    private File mModsDir;
    private String mInstanceName = "";

    public ModManagerFragment() {
        super(R.layout.fragment_mod_manager);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        mList = view.findViewById(R.id.mod_list);
        mEmpty = view.findViewById(R.id.mod_empty);
        mSummary = view.findViewById(R.id.mod_summary);
        mSearch = view.findViewById(R.id.mod_search);
        View refresh = view.findViewById(R.id.mod_refresh);
        View openFolder = view.findViewById(R.id.mod_open_folder);
        View download = view.findViewById(R.id.mod_download);

        mAdapter = new ModAdapter(requireContext());
        mList.setAdapter(mAdapter);

        refresh.setOnClickListener(v -> reload());
        download.setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), ModDownloadFragment.class, ModDownloadFragment.TAG, null));
        openFolder.setOnClickListener(v -> openModsFolder(v.getContext()));
        mSearch.addTextChangedListener((SimpleTextWatcher) s -> applyFilter());
    }

    @Override
    public void onResume() {
        super.onResume();
        reload();
    }

    /** Read the mods folder of the selected instance again */
    private void reload() {
        mAllMods.clear();
        mModsDir = null;
        mInstanceName = "";

        Instance instance = Instances.loadSelectedInstance();
        if (instance != null) {
            mInstanceName = instance.name == null ? "" : instance.name;
            mModsDir = new File(instance.getGameDirectory(), "mods");
            File[] files = mModsDir.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (!file.isFile()) continue;
                    String name = file.getName();
                    boolean disabled = name.endsWith(JAR_SUFFIX + DISABLED_SUFFIX);
                    if (!disabled && !name.endsWith(JAR_SUFFIX)) continue;
                    mAllMods.add(new ModEntry(file, disabled));
                }
            }
        }

        Collections.sort(mAllMods, (a, b) ->
                a.displayName().toLowerCase(Locale.ROOT).compareTo(b.displayName().toLowerCase(Locale.ROOT)));
        applyFilter();
    }

    /** Fill the visible list from the full list and the search text */
    private void applyFilter() {
        String query = mSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        mShownMods.clear();
        for (ModEntry entry : mAllMods) {
            if (query.isEmpty() || entry.displayName().toLowerCase(Locale.ROOT).contains(query)) {
                mShownMods.add(entry);
            }
        }
        mAdapter.notifyDataSetChanged();
        updateTexts();
    }

    private void updateTexts() {
        int disabled = 0;
        for (ModEntry entry : mAllMods) if (entry.disabled) disabled++;
        int enabled = mAllMods.size() - disabled;

        if (mModsDir == null) {
            mSummary.setText("");
            mEmpty.setText("No instance is selected.");
        } else {
            String prefix = mInstanceName.isEmpty() ? "" : mInstanceName + "  \u00B7  ";
            mSummary.setText(prefix + enabled + " on, " + disabled + " off");
            mEmpty.setText(mAllMods.isEmpty()
                    ? "No mods found in this instance."
                    : "No mod matches your search.");
        }
        mEmpty.setVisibility(mShownMods.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void openModsFolder(Context context) {
        if (mModsDir == null) {
            Toast.makeText(context, "No instance is selected.", Toast.LENGTH_LONG).show();
            return;
        }
        if (FileUtils.ensureDirectorySilently(mModsDir)) {
            openPath(context, mModsDir, false);
        } else {
            Toast.makeText(context, R.string.gamedir_open_failed, Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Turn one mod on or off by renaming its file.
     * @return true if the file was renamed
     */
    private boolean setModEnabled(ModEntry entry, boolean enabled) {
        if (entry.disabled == !enabled) return true; // already in the wanted state

        String name = entry.file.getName();
        String newName = enabled
                ? name.substring(0, name.length() - DISABLED_SUFFIX.length())
                : name + DISABLED_SUFFIX;
        File target = new File(entry.file.getParentFile(), newName);

        if (target.exists()) {
            Toast.makeText(requireContext(), "A file named " + newName + " already exists.", Toast.LENGTH_LONG).show();
            return false;
        }
        if (!entry.file.renameTo(target)) {
            Toast.makeText(requireContext(), "Could not rename " + name, Toast.LENGTH_LONG).show();
            return false;
        }
        entry.file = target;
        entry.disabled = !enabled;
        return true;
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.ROOT, "%.1f KB", bytes / 1024f);
        return String.format(Locale.ROOT, "%.1f MB", bytes / (1024f * 1024f));
    }

    private class ModAdapter extends BaseAdapter {
        private final LayoutInflater mInflater;

        ModAdapter(Context context) {
            mInflater = LayoutInflater.from(context);
        }

        @Override
        public int getCount() {
            return mShownMods.size();
        }

        @Override
        public ModEntry getItem(int position) {
            return mShownMods.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View row = convertView != null ? convertView : mInflater.inflate(R.layout.item_astra_mod, parent, false);
            ModEntry entry = getItem(position);

            TextView name = row.findViewById(R.id.mod_name);
            TextView info = row.findViewById(R.id.mod_info);
            SwitchCompat toggle = row.findViewById(R.id.mod_switch);

            name.setText(entry.displayName());
            info.setText(formatSize(entry.file.length()) + "  \u00B7  " + (entry.disabled ? "Off" : "On"));

            // Detach the old listener before changing the state, rows are recycled
            toggle.setOnCheckedChangeListener(null);
            toggle.setChecked(!entry.disabled);
            toggle.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (setModEnabled(entry, isChecked)) {
                    info.setText(formatSize(entry.file.length()) + "  \u00B7  " + (entry.disabled ? "Off" : "On"));
                    updateTexts();
                } else {
                    // Renaming failed, put the switch back without firing the listener again
                    buttonView.setOnCheckedChangeListener(null);
                    buttonView.setChecked(!isChecked);
                }
            });

            row.setOnClickListener(v -> toggle.toggle());
            return row;
        }
    }
}
