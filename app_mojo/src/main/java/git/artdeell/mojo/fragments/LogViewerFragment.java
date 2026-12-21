package git.artdeell.mojo.fragments;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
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

import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ASTRA: shows latestlog.txt of the last game run, with a level filter (all, warnings, errors) and a search box.
 * Warnings are yellow and errors are red. Stack trace lines are dimmed and follow the level of the line above.
 */
public class LogViewerFragment extends Fragment {
    public static final String TAG = "LogViewerFragment";

    /** Only the end of a very long log is shown, so the page stays fast */
    private static final int MAX_LINES = 6000;

    private static final int LEVEL_INFO = 0;
    private static final int LEVEL_WARN = 1;
    private static final int LEVEL_ERROR = 2;

    private static final int COLOR_INFO = 0xFFD7DCE3;
    private static final int COLOR_DIM = 0xFF8B95A3;
    private static final int COLOR_WARN = 0xFFF5C451;
    private static final int COLOR_ERROR = 0xFFFF6B6B;

    private static class Line {
        final String text;
        final int level;
        final boolean continuation;

        Line(String text, int level, boolean continuation) {
            this.text = text;
            this.level = level;
            this.continuation = continuation;
        }
    }

    private final List<Line> mAll = new ArrayList<>();
    private final List<Line> mShown = new ArrayList<>();

    private LineAdapter mAdapter;
    private ListView mList;
    private EditText mSearch;
    private TextView mStatus, mSubtitle;
    private TextView[] mTabs;
    private int mMinLevel = LEVEL_INFO;

    public LogViewerFragment() {
        super(R.layout.fragment_log_viewer);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        mList = view.findViewById(R.id.lg_list);
        mSearch = view.findViewById(R.id.lg_search);
        mStatus = view.findViewById(R.id.lg_status);
        mSubtitle = view.findViewById(R.id.lg_subtitle);
        mTabs = new TextView[]{
                view.findViewById(R.id.lg_tab_all),
                view.findViewById(R.id.lg_tab_warn),
                view.findViewById(R.id.lg_tab_error)
        };

        mAdapter = new LineAdapter(requireContext());
        mList.setAdapter(mAdapter);

        for (int i = 0; i < mTabs.length; i++) {
            final int level = i;
            mTabs[i].setOnClickListener(v -> {
                mMinLevel = level;
                updateTabs();
                applyFilter(false);
            });
        }
        updateTabs();

        mSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                applyFilter(false);
            }
        });
        mSearch.setOnEditorActionListener((v, actionId, event) -> actionId == EditorInfo.IME_ACTION_SEARCH);

        view.findViewById(R.id.lg_refresh).setOnClickListener(v -> load());
        view.findViewById(R.id.lg_back).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), MainMenuFragment.class, MainMenuFragment.TAG, null));
        view.findViewById(R.id.lg_copy).setOnClickListener(v -> copyShown());
        view.findViewById(R.id.lg_share).setOnClickListener(v -> Tools.shareLog(requireContext()));
    }

    @Override
    public void onResume() {
        super.onResume();
        load();
    }

    /** The selected tab uses the green button look, the others the dark chip look */
    private void updateTabs() {
        for (int i = 0; i < mTabs.length; i++) {
            boolean selected = i == mMinLevel;
            mTabs[i].setBackgroundResource(selected ? R.drawable.astra_button_bg : R.drawable.astra_chip_bg);
            mTabs[i].setTextColor(getResources().getColor(selected ? R.color.on_accent : R.color.primary_text));
        }
    }

    private void setStatus(String text) {
        mStatus.setText(text);
        mStatus.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void load() {
        setStatus("Reading the log...");
        MojoApplication.sExecutorService.execute(() -> {
            final File file = new File(Tools.DIR_GAME_HOME, "latestlog.txt");
            final List<Line> lines = new ArrayList<>();
            String error = null;
            if (!file.isFile()) {
                error = "There is no log yet. Launch the game once and it will show up here.";
            } else {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
                    ArrayDeque<String> tail = new ArrayDeque<>();
                    String text;
                    while ((text = reader.readLine()) != null) {
                        tail.addLast(text);
                        if (tail.size() > MAX_LINES) tail.removeFirst();
                    }
                    int previousLevel = LEVEL_INFO;
                    for (String raw : tail) {
                        String clean = raw.replace("\u0003", "");
                        boolean continuation = isContinuation(clean);
                        int level = continuation ? previousLevel : detectLevel(clean);
                        lines.add(new Line(clean, level, continuation));
                        previousLevel = level;
                    }
                } catch (Exception e) {
                    error = "Could not read the log: " + e.getMessage();
                }
            }
            final String finalError = error;
            final long size = file.length();
            Tools.runOnUiThread(() -> {
                if (!isAdded()) return;
                mAll.clear();
                mAll.addAll(lines);
                mSubtitle.setText(finalError != null ? "latestlog.txt" : "latestlog.txt  \u00B7  " + mAll.size()
                        + " lines  \u00B7  " + (size / 1024) + " KB");
                if (finalError != null) {
                    mShown.clear();
                    mAdapter.notifyDataSetChanged();
                    setStatus(finalError);
                } else {
                    applyFilter(true);
                }
            });
        });
    }

    private static boolean isContinuation(String line) {
        String trimmed = line.trim();
        return trimmed.startsWith("at ") || trimmed.startsWith("... ");
    }

    private static int detectLevel(String line) {
        String upper = line.toUpperCase(Locale.ROOT);
        if (upper.contains("/ERROR]") || upper.contains("/FATAL]") || upper.contains(" ERROR ")
                || upper.contains("GLFW ERROR") || line.contains("Exception") || line.startsWith("Caused by:")) {
            return LEVEL_ERROR;
        }
        if (upper.contains("/WARN]") || upper.contains(" WARN ")) return LEVEL_WARN;
        return LEVEL_INFO;
    }

    private void applyFilter(boolean scrollToEnd) {
        String query = mSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        mShown.clear();
        for (Line line : mAll) {
            if (line.level < mMinLevel) continue;
            if (!query.isEmpty() && !line.text.toLowerCase(Locale.ROOT).contains(query)) continue;
            mShown.add(line);
        }
        mAdapter.notifyDataSetChanged();
        if (mAll.isEmpty()) {
            setStatus("The log is empty.");
        } else if (mShown.isEmpty()) {
            setStatus("No lines match this filter.");
        } else {
            setStatus("");
        }
        if (scrollToEnd && !mShown.isEmpty()) {
            mList.post(() -> mList.setSelection(mShown.size() - 1));
        }
    }

    private void copyShown() {
        if (mShown.isEmpty()) {
            Toast.makeText(requireContext(), "Nothing to copy.", Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder builder = new StringBuilder();
        for (Line line : mShown) builder.append(line.text).append('\n');
        // Clipboard has a size limit, so keep the end of the text which holds the newest lines
        final int limit = 200_000;
        String text = builder.length() > limit ? builder.substring(builder.length() - limit) : builder.toString();
        ClipboardManager manager = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        manager.setPrimaryClip(ClipData.newPlainText("Astra log", text));
        Toast.makeText(requireContext(), "Copied " + mShown.size() + " lines.", Toast.LENGTH_SHORT).show();
    }

    private class LineAdapter extends BaseAdapter {
        private final LayoutInflater mInflater;

        LineAdapter(Context context) {
            mInflater = LayoutInflater.from(context);
        }

        @Override
        public int getCount() {
            return mShown.size();
        }

        @Override
        public Line getItem(int position) {
            return mShown.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            TextView view = (TextView) (convertView != null
                    ? convertView
                    : mInflater.inflate(R.layout.item_astra_log_line, parent, false));
            Line line = getItem(position);
            view.setText(line.text);
            int color;
            if (line.level == LEVEL_ERROR) color = COLOR_ERROR;
            else if (line.level == LEVEL_WARN) color = COLOR_WARN;
            else color = line.continuation ? COLOR_DIM : COLOR_INFO;
            view.setTextColor(color);
            return view;
        }
    }
}
