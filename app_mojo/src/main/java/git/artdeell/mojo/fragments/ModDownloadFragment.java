package git.artdeell.mojo.fragments;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.drawable.RoundedBitmapDrawable;
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory;
import androidx.fragment.app.Fragment;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kdt.mcgui.ProgressLayout;

import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.modding.modpacks.api.ModrinthApi;
import git.artdeell.mojo.modding.modpacks.imagecache.ImageReceiver;
import git.artdeell.mojo.modding.modpacks.imagecache.ModIconCache;
import git.artdeell.mojo.modding.modpacks.models.Constants;
import git.artdeell.mojo.modding.modpacks.models.ModDetail;
import git.artdeell.mojo.modding.modpacks.models.ModItem;
import git.artdeell.mojo.utils.FileUtils;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ASTRA: search Modrinth for mods, resource packs and modpacks.
 * Mods and resource packs go straight into the folder of the selected instance, a modpack becomes a new instance.
 * Required mod dependencies (like Fabric API) are installed too. Every download is checked against the SHA-1
 * that Modrinth publishes for the file.
 */
public class ModDownloadFragment extends Fragment {
    public static final String TAG = "ModDownloadFragment";

    private static final String API = "https://api.modrinth.com/v2";
    private static final String USER_AGENT = "AziqAlepp/AstraLauncher/1.0 (Astra Launcher)";
    private static final String[] LOADERS = {"fabric", "quilt", "forge", "neoforge"};

    private static final int TYPE_MOD = 0;
    private static final int TYPE_PACK = 1;
    private static final int TYPE_MODPACK = 2;
    private static final String[] PROJECT_TYPES = {"mod", "resourcepack", "modpack"};
    private static final String[] TITLES = {"Download mods", "Download resource packs", "Download modpacks"};
    private static final String[] NOUNS = {"mods", "resource packs", "modpacks"};

    private static class Hit {
        String projectId = "";
        String title = "";
        String author = "";
        String description = "";
        String iconUrl = "";
        long downloads;
        boolean installing;
    }

    private final List<Hit> mHits = new ArrayList<>();

    private HitAdapter mAdapter;
    private EditText mVersion, mSearch;
    private TextView mLoaderChip, mStatus, mSubtitle, mTitle;
    private TextView[] mTabs;
    private Context mAppContext;
    private ModIconCache mIconCache;
    private int mLoaderIndex = 0;
    private int mType = TYPE_MOD;
    private boolean mPrefilled = false;

    public ModDownloadFragment() {
        super(R.layout.fragment_mod_download);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        mAppContext = requireContext().getApplicationContext();
        try {
            mIconCache = new ModIconCache();
        } catch (RuntimeException e) {
            mIconCache = null;
        }
        mVersion = view.findViewById(R.id.dl_version);
        mSearch = view.findViewById(R.id.dl_search);
        mLoaderChip = view.findViewById(R.id.dl_loader);
        mStatus = view.findViewById(R.id.dl_status);
        mSubtitle = view.findViewById(R.id.dl_subtitle);
        mTitle = view.findViewById(R.id.dl_title);
        mTabs = new TextView[]{
                view.findViewById(R.id.dl_tab_mods),
                view.findViewById(R.id.dl_tab_packs),
                view.findViewById(R.id.dl_tab_modpacks)
        };
        ListView list = view.findViewById(R.id.dl_list);
        View searchButton = view.findViewById(R.id.dl_search_button);
        View back = view.findViewById(R.id.dl_back);

        mAdapter = new HitAdapter(requireContext());
        list.setAdapter(mAdapter);

        for (int i = 0; i < mTabs.length; i++) {
            final int type = i;
            mTabs[i].setOnClickListener(v -> selectType(type));
        }
        mLoaderChip.setOnClickListener(v -> {
            mLoaderIndex = (mLoaderIndex + 1) % LOADERS.length;
            updateLoaderChip();
        });
        searchButton.setOnClickListener(v -> search());
        mSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                search();
                return true;
            }
            return false;
        });
        back.setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), ModManagerFragment.class, ModManagerFragment.TAG, null));

        updateLoaderChip();
        updateTabs();
        setStatus("");
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!mPrefilled) {
            mPrefilled = true;
            prefillFromInstance();
            search();
        }
    }

    private void selectType(int type) {
        if (type == mType) return;
        mType = type;
        updateTabs();
        updateSubtitle();
        mHits.clear();
        mAdapter.notifyDataSetChanged();
        search();
    }

    /** The selected tab uses the green button look, the other two use the dark chip look */
    private void updateTabs() {
        for (int i = 0; i < mTabs.length; i++) {
            boolean selected = i == mType;
            mTabs[i].setBackgroundResource(selected ? R.drawable.astra_button_bg : R.drawable.astra_chip_bg);
            mTabs[i].setTextColor(getResources().getColor(selected ? R.color.on_accent : R.color.primary_text));
        }
        mTitle.setText(TITLES[mType]);
        mLoaderChip.setVisibility(mType == TYPE_PACK ? View.GONE : View.VISIBLE);
        mSearch.setHint("Search " + NOUNS[mType] + " on Modrinth");
    }

    private void updateSubtitle() {
        if (mType == TYPE_MODPACK) {
            mSubtitle.setText("A modpack is installed as a new instance.");
            return;
        }
        Instance instance = Instances.loadSelectedInstance();
        if (instance == null) {
            mSubtitle.setText("No instance is selected.");
            return;
        }
        String name = instance.name == null ? "" : instance.name;
        mSubtitle.setText("Installing into: " + name);
    }

    /** Guess the game version and the mod loader from the selected instance. The user can change both. */
    private void prefillFromInstance() {
        Instance instance = Instances.loadSelectedInstance();
        if (instance == null || instance.versionId == null) {
            mSubtitle.setText("No instance is selected.");
            return;
        }
        String id = instance.versionId;
        String lower = id.toLowerCase(Locale.ROOT);

        if (lower.contains("neoforge")) mLoaderIndex = 3;
        else if (lower.contains("quilt")) mLoaderIndex = 1;
        else if (lower.contains("forge")) mLoaderIndex = 2;
        else mLoaderIndex = 0;

        // The Minecraft version usually starts with "1.", loader versions usually do not
        Matcher matcher = Pattern.compile("\\d+\\.\\d+(?:\\.\\d+)?").matcher(id);
        String firstOne = null;
        String last = null;
        while (matcher.find()) {
            last = matcher.group();
            if (firstOne == null && last.startsWith("1.")) firstOne = last;
        }
        String version = firstOne != null ? firstOne : (last != null ? last : "");
        mVersion.setText(version);

        updateLoaderChip();
        updateSubtitle();
    }

    private void updateLoaderChip() {
        mLoaderChip.setText(LOADERS[mLoaderIndex]);
    }

    private void setStatus(String text) {
        mStatus.setText(text);
        mStatus.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /* SEARCH */

    private void search() {
        final String version = mVersion.getText().toString().trim();
        final String loader = LOADERS[mLoaderIndex];
        final String query = mSearch.getText().toString().trim();
        final int type = mType;
        setStatus("Searching...");

        MojoApplication.sExecutorService.submit(() -> {
            try {
                StringBuilder facets = new StringBuilder("[[\"project_type:").append(PROJECT_TYPES[type]).append("\"]");
                if (!version.isEmpty()) facets.append(",[\"versions:").append(version).append("\"]");
                // Resource packs have no mod loader
                if (type != TYPE_PACK) facets.append(",[\"categories:").append(loader).append("\"]");
                facets.append("]");

                String url = API + "/search?limit=30&index=" + (query.isEmpty() ? "downloads" : "relevance")
                        + "&query=" + enc(query)
                        + "&facets=" + enc(facets.toString());

                JsonObject root = new JsonParser().parse(httpGet(url)).getAsJsonObject();
                JsonArray hits = root.getAsJsonArray("hits");
                List<Hit> found = new ArrayList<>();
                if (hits != null) {
                    for (JsonElement element : hits) {
                        JsonObject object = element.getAsJsonObject();
                        Hit hit = new Hit();
                        hit.projectId = str(object, "project_id");
                        hit.title = str(object, "title");
                        hit.author = str(object, "author");
                        hit.description = str(object, "description");
                        hit.iconUrl = str(object, "icon_url");
                        JsonElement downloads = object.get("downloads");
                        hit.downloads = (downloads == null || downloads.isJsonNull()) ? 0 : downloads.getAsLong();
                        found.add(hit);
                    }
                }

                Tools.runOnUiThread(() -> {
                    // The user may have switched tab while this search was running
                    if (!isAdded() || type != mType) return;
                    mHits.clear();
                    mHits.addAll(found);
                    mAdapter.notifyDataSetChanged();
                    String where = type == TYPE_PACK ? version : loader + " " + version;
                    setStatus(found.isEmpty() ? "No " + NOUNS[type] + " found for " + where.trim() + "." : "");
                });
            } catch (Exception e) {
                Tools.runOnUiThread(() -> {
                    if (isAdded() && type == mType) setStatus("Search failed: " + e.getMessage());
                });
            }
        });
    }

    /* INSTALL */

    private void install(Hit hit) {
        if (hit.installing) return;

        final String version = mVersion.getText().toString().trim();
        if (mType == TYPE_MODPACK) {
            installModpack(hit, version);
            return;
        }

        Instance instance = Instances.loadSelectedInstance();
        if (instance == null) {
            Toast.makeText(mAppContext, "No instance is selected.", Toast.LENGTH_LONG).show();
            return;
        }
        final boolean isMod = mType == TYPE_MOD;
        final File targetDir = new File(instance.getGameDirectory(), isMod ? "mods" : "resourcepacks");
        if (!FileUtils.ensureDirectorySilently(targetDir)) {
            Toast.makeText(mAppContext, "Could not open the " + targetDir.getName() + " folder.", Toast.LENGTH_LONG).show();
            return;
        }

        final String loader = isMod ? LOADERS[mLoaderIndex] : null;

        hit.installing = true;
        mAdapter.notifyDataSetChanged();

        MojoApplication.sExecutorService.submit(() -> {
            String message;
            try {
                List<String> installed = new ArrayList<>();
                installProject(hit.projectId, version, loader, targetDir, new HashSet<>(), 0, installed, isMod);
                if (installed.isEmpty()) {
                    message = hit.title + " is already installed.";
                } else {
                    message = "Installed: " + join(installed);
                }
            } catch (Exception e) {
                message = "Install failed: " + e.getMessage();
            }
            final String finalMessage = message;
            Tools.runOnUiThread(() -> {
                hit.installing = false;
                if (isAdded()) mAdapter.notifyDataSetChanged();
                Toast.makeText(mAppContext, finalMessage, Toast.LENGTH_LONG).show();
            });
        });
    }

    /** Hand a Modrinth modpack to the launcher's own modpack installer, which creates a new instance */
    private void installModpack(Hit hit, String version) {
        if (!ProgressLayout.ensureNoOngoingTasks(requireContext())) return;

        hit.installing = true;
        mAdapter.notifyDataSetChanged();

        MojoApplication.sExecutorService.submit(() -> {
            String message;
            try {
                ModrinthApi api = new ModrinthApi();
                ModItem item = new ModItem(Constants.SOURCE_MODRINTH, true, hit.projectId, hit.title, hit.description, hit.iconUrl);
                ModDetail detail = api.getModDetails(item);
                if (detail == null || detail.versionNames.length == 0) throw new IOException("the modpack has no versions");
                int index = 0;
                if (!version.isEmpty()) {
                    for (int i = 0; i < detail.mcVersionNames.length; i++) {
                        if (version.equals(detail.mcVersionNames[i])) {
                            index = i;
                            break;
                        }
                    }
                }
                final ModDetail finalDetail = detail;
                final int finalIndex = index;
                Tools.runOnUiThread(() -> api.handleModpackInstallation(mAppContext, finalDetail, finalIndex));
                message = "Installing " + hit.title + ". Watch the progress bar.";
            } catch (Exception e) {
                message = "Install failed: " + e.getMessage();
            }
            final String finalMessage = message;
            Tools.runOnUiThread(() -> {
                hit.installing = false;
                if (isAdded()) mAdapter.notifyDataSetChanged();
                Toast.makeText(mAppContext, finalMessage, Toast.LENGTH_LONG).show();
            });
        });
    }

    /**
     * Install the newest compatible build of a project and, for mods, its required dependencies.
     * The loader is null for resource packs.
     */
    private void installProject(String projectId, String version, @Nullable String loader, File targetDir,
                                Set<String> visited, int depth, List<String> installed, boolean isMod) throws Exception {
        if (projectId == null || projectId.isEmpty() || depth > 3 || !visited.add(projectId)) return;

        String url = API + "/project/" + projectId + "/version";
        String separator = "?";
        if (loader != null) {
            url += separator + "loaders=" + enc("[\"" + loader + "\"]");
            separator = "&";
        }
        if (!version.isEmpty()) url += separator + "game_versions=" + enc("[\"" + version + "\"]");

        JsonArray versions = new JsonParser().parse(httpGet(url)).getAsJsonArray();
        if (versions.size() == 0) {
            String what = loader != null ? "no " + loader + " build for " : "no build for ";
            throw new IOException(what + (version.isEmpty() ? "any version" : version));
        }
        JsonObject chosen = versions.get(0).getAsJsonObject();

        JsonArray files = chosen.getAsJsonArray("files");
        if (files == null || files.size() == 0) throw new IOException("the build has no files");
        JsonObject file = files.get(0).getAsJsonObject();
        for (JsonElement element : files) {
            JsonObject candidate = element.getAsJsonObject();
            JsonElement primary = candidate.get("primary");
            if (primary != null && !primary.isJsonNull() && primary.getAsBoolean()) {
                file = candidate;
                break;
            }
        }

        // Never trust a file name from the network as a path
        String filename = new File(str(file, "filename")).getName();
        if (filename.isEmpty()) throw new IOException("the file has no name");

        if (!hasSimilar(targetDir, filename, isMod)) {
            String sha1 = null;
            JsonObject hashes = file.getAsJsonObject("hashes");
            if (hashes != null) sha1 = str(hashes, "sha1");
            download(str(file, "url"), new File(targetDir, filename), sha1);
            installed.add(filename);
        }

        if (!isMod) return;
        JsonArray dependencies = chosen.getAsJsonArray("dependencies");
        if (dependencies != null) {
            for (JsonElement element : dependencies) {
                JsonObject dependency = element.getAsJsonObject();
                if ("required".equals(str(dependency, "dependency_type"))) {
                    installProject(str(dependency, "project_id"), version, loader, targetDir, visited, depth + 1, installed, true);
                }
            }
        }
    }

    /**
     * True if the same file is already in the folder, on or off. For mods a file with the same base name
     * (for example "fabric-api") counts too. Resource packs are only compared by the exact file name.
     */
    private static boolean hasSimilar(File targetDir, String filename, boolean fuzzy) {
        String lowerName = filename.toLowerCase(Locale.ROOT);
        String base = baseName(filename).toLowerCase(Locale.ROOT);
        File[] existing = targetDir.listFiles();
        if (existing == null) return false;
        for (File file : existing) {
            String name = file.getName().toLowerCase(Locale.ROOT);
            if (name.equals(lowerName) || name.equals(lowerName + ".disabled")) {
                return true;
            }
            if (fuzzy && base.length() >= 3 && name.startsWith(base) && (name.endsWith(".jar") || name.endsWith(".jar.disabled"))) {
                return true;
            }
        }
        return false;
    }

    /** "fabric-api-0.119.2+1.21.4.jar" gives "fabric-api" */
    private static String baseName(String filename) {
        Matcher matcher = Pattern.compile("^(.*?)[-_+ ]v?\\d").matcher(filename);
        if (matcher.find()) return matcher.group(1);
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    private static void download(String url, File target, String sha1) throws Exception {
        if (url == null || url.isEmpty()) throw new IOException("the file has no download link");
        File part = new File(target.getParentFile(), target.getName() + ".part");
        HttpURLConnection connection = open(url);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            try (InputStream in = connection.getInputStream(); FileOutputStream out = new FileOutputStream(part)) {
                byte[] buffer = new byte[16384];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                    digest.update(buffer, 0, read);
                }
            }
            if (sha1 != null && !sha1.isEmpty()) {
                StringBuilder actual = new StringBuilder();
                for (byte b : digest.digest()) actual.append(String.format("%02x", b));
                if (!actual.toString().equalsIgnoreCase(sha1)) {
                    //noinspection ResultOfMethodCallIgnored
                    part.delete();
                    throw new IOException("the download is corrupted (checksum mismatch)");
                }
            }
            if (!part.renameTo(target)) throw new IOException("could not save " + target.getName());
        } finally {
            connection.disconnect();
            if (part.exists()) {
                //noinspection ResultOfMethodCallIgnored
                part.delete();
            }
        }
    }

    /* HTTP and JSON helpers */

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestProperty("User-Agent", USER_AGENT);
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        int code = connection.getResponseCode();
        if (code != HttpURLConnection.HTTP_OK) {
            connection.disconnect();
            throw new IOException("HTTP " + code);
        }
        return connection;
    }

    private static String httpGet(String url) throws IOException {
        HttpURLConnection connection = open(url);
        try (InputStream in = connection.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
            return out.toString("UTF-8");
        } finally {
            connection.disconnect();
        }
    }

    private static String enc(String value) throws IOException {
        return URLEncoder.encode(value, "UTF-8");
    }

    private static String str(JsonObject object, String key) {
        JsonElement element = object.get(key);
        return (element == null || element.isJsonNull()) ? "" : element.getAsString();
    }

    private static String join(List<String> items) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) builder.append(", ");
            builder.append(items.get(i));
        }
        return builder.toString();
    }

    private static String formatCount(long count) {
        if (count >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", count / 1_000_000f);
        if (count >= 1_000) return String.format(Locale.ROOT, "%.1fK", count / 1_000f);
        return String.valueOf(count);
    }

    private class HitAdapter extends BaseAdapter {
        private final LayoutInflater mInflater;

        HitAdapter(Context context) {
            mInflater = LayoutInflater.from(context);
        }

        @Override
        public int getCount() {
            return mHits.size();
        }

        @Override
        public Hit getItem(int position) {
            return mHits.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View row = convertView != null ? convertView : mInflater.inflate(R.layout.item_astra_mod_result, parent, false);
            Hit hit = getItem(position);

            ((TextView) row.findViewById(R.id.res_name)).setText(hit.title);
            ((TextView) row.findViewById(R.id.res_info)).setText("by " + hit.author + "  \u00B7  " + formatCount(hit.downloads) + " downloads");
            ((TextView) row.findViewById(R.id.res_desc)).setText(hit.description);

            TextView button = row.findViewById(R.id.res_install);
            button.setText(hit.installing ? "Installing..." : "Install");
            button.setEnabled(!hit.installing);
            button.setOnClickListener(v -> install(hit));

            bindIcon((ImageView) row.findViewById(R.id.res_icon), hit);
            return row;
        }

        /** Load the project icon through the launcher's icon cache. A recycled row drops its old request first. */
        private void bindIcon(ImageView icon, Hit hit) {
            Object previous = icon.getTag();
            if (previous instanceof ImageReceiver && mIconCache != null) {
                mIconCache.cancelImage((ImageReceiver) previous);
            }
            icon.setTag(null);
            icon.setImageResource(R.drawable.astra_icon_placeholder);
            if (mIconCache == null || hit.iconUrl.isEmpty()) return;

            final ImageReceiver[] holder = new ImageReceiver[1];
            holder[0] = bitmap -> {
                if (icon.getTag() != holder[0] || bitmap == null) return;
                RoundedBitmapDrawable drawable = RoundedBitmapDrawableFactory.create(icon.getResources(), bitmap);
                drawable.setCornerRadius(icon.getResources().getDisplayMetrics().density * 10f);
                icon.setImageDrawable(drawable);
            };
            icon.setTag(holder[0]);
            mIconCache.getImage(holder[0], Constants.SOURCE_MODRINTH + "_" + hit.projectId, hit.iconUrl);
        }
    }
}
