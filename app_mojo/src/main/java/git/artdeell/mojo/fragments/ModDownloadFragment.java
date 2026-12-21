package git.artdeell.mojo.fragments;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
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
 * ASTRA: search mods on Modrinth and install them straight into the mods folder of the selected instance.
 * Required dependencies (like Fabric API) are installed too. Every download is checked against the SHA-1
 * that Modrinth publishes for the file.
 */
public class ModDownloadFragment extends Fragment {
    public static final String TAG = "ModDownloadFragment";

    private static final String API = "https://api.modrinth.com/v2";
    private static final String USER_AGENT = "AziqAlepp/AstraLauncher/1.0 (Astra Launcher)";
    private static final String[] LOADERS = {"fabric", "quilt", "forge", "neoforge"};

    private static class Hit {
        String projectId = "";
        String title = "";
        String author = "";
        String description = "";
        long downloads;
        boolean installing;
    }

    private final List<Hit> mHits = new ArrayList<>();

    private HitAdapter mAdapter;
    private EditText mVersion, mSearch;
    private TextView mLoaderChip, mStatus, mSubtitle;
    private Context mAppContext;
    private int mLoaderIndex = 0;
    private boolean mPrefilled = false;

    public ModDownloadFragment() {
        super(R.layout.fragment_mod_download);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        mAppContext = requireContext().getApplicationContext();
        mVersion = view.findViewById(R.id.dl_version);
        mSearch = view.findViewById(R.id.dl_search);
        mLoaderChip = view.findViewById(R.id.dl_loader);
        mStatus = view.findViewById(R.id.dl_status);
        mSubtitle = view.findViewById(R.id.dl_subtitle);
        ListView list = view.findViewById(R.id.dl_list);
        View searchButton = view.findViewById(R.id.dl_search_button);
        View back = view.findViewById(R.id.dl_back);

        mAdapter = new HitAdapter(requireContext());
        list.setAdapter(mAdapter);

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
        String name = instance.name == null ? "" : instance.name;
        mSubtitle.setText("Installing into: " + name);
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
        setStatus("Searching...");

        MojoApplication.sExecutorService.submit(() -> {
            try {
                StringBuilder facets = new StringBuilder("[[\"project_type:mod\"]");
                if (!version.isEmpty()) facets.append(",[\"versions:").append(version).append("\"]");
                facets.append(",[\"categories:").append(loader).append("\"]]");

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
                        JsonElement downloads = object.get("downloads");
                        hit.downloads = (downloads == null || downloads.isJsonNull()) ? 0 : downloads.getAsLong();
                        found.add(hit);
                    }
                }

                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    mHits.clear();
                    mHits.addAll(found);
                    mAdapter.notifyDataSetChanged();
                    setStatus(found.isEmpty() ? "No mods found for " + loader + " " + version + "." : "");
                });
            } catch (Exception e) {
                Tools.runOnUiThread(() -> {
                    if (isAdded()) setStatus("Search failed: " + e.getMessage());
                });
            }
        });
    }

    /* INSTALL */

    private void install(Hit hit) {
        if (hit.installing) return;

        Instance instance = Instances.loadSelectedInstance();
        if (instance == null) {
            Toast.makeText(mAppContext, "No instance is selected.", Toast.LENGTH_LONG).show();
            return;
        }
        final File modsDir = new File(instance.getGameDirectory(), "mods");
        if (!FileUtils.ensureDirectorySilently(modsDir)) {
            Toast.makeText(mAppContext, "Could not open the mods folder.", Toast.LENGTH_LONG).show();
            return;
        }

        final String version = mVersion.getText().toString().trim();
        final String loader = LOADERS[mLoaderIndex];

        hit.installing = true;
        mAdapter.notifyDataSetChanged();

        MojoApplication.sExecutorService.submit(() -> {
            String message;
            try {
                List<String> installed = new ArrayList<>();
                installProject(hit.projectId, version, loader, modsDir, new HashSet<>(), 0, installed);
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

    /** Install the newest compatible build of a project and then its required dependencies */
    private void installProject(String projectId, String version, String loader, File modsDir,
                                Set<String> visited, int depth, List<String> installed) throws Exception {
        if (projectId == null || projectId.isEmpty() || depth > 3 || !visited.add(projectId)) return;

        String url = API + "/project/" + projectId + "/version?loaders=" + enc("[\"" + loader + "\"]");
        if (!version.isEmpty()) url += "&game_versions=" + enc("[\"" + version + "\"]");

        JsonArray versions = new JsonParser().parse(httpGet(url)).getAsJsonArray();
        if (versions.size() == 0) {
            throw new IOException("no " + loader + " build for " + (version.isEmpty() ? "any version" : version));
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

        if (!hasSimilar(modsDir, filename)) {
            String sha1 = null;
            JsonObject hashes = file.getAsJsonObject("hashes");
            if (hashes != null) sha1 = str(hashes, "sha1");
            download(str(file, "url"), new File(modsDir, filename), sha1);
            installed.add(filename);
        }

        JsonArray dependencies = chosen.getAsJsonArray("dependencies");
        if (dependencies != null) {
            for (JsonElement element : dependencies) {
                JsonObject dependency = element.getAsJsonObject();
                if ("required".equals(str(dependency, "dependency_type"))) {
                    installProject(str(dependency, "project_id"), version, loader, modsDir, visited, depth + 1, installed);
                }
            }
        }
    }

    /** True if a mod with the same base name (for example "fabric-api") is already in the folder, on or off */
    private static boolean hasSimilar(File modsDir, String filename) {
        String base = baseName(filename).toLowerCase(Locale.ROOT);
        File[] existing = modsDir.listFiles();
        if (existing == null) return false;
        for (File file : existing) {
            String name = file.getName().toLowerCase(Locale.ROOT);
            if (name.equals(filename.toLowerCase(Locale.ROOT)) || name.equals(filename.toLowerCase(Locale.ROOT) + ".disabled")) {
                return true;
            }
            if (base.length() >= 3 && name.startsWith(base) && (name.endsWith(".jar") || name.endsWith(".jar.disabled"))) {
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
            return row;
        }
    }
}
