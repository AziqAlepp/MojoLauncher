package git.artdeell.mojo.fragments;

import static git.artdeell.mojo.Tools.openPath;
import static git.artdeell.mojo.Tools.shareLog;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;
import android.widget.TextView;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.ProgressLayout;
import com.kdt.mcgui.mcVersionSpinner;

import git.artdeell.mojo.CustomControlsActivity;
import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.authenticator.accounts.Account;
import git.artdeell.mojo.authenticator.accounts.Accounts;
import git.artdeell.mojo.utils.SteveHead;
import git.artdeell.mojo.R;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.contracts.OpenDocumentWithExtension;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.utils.FileUtils;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public class MainMenuFragment extends Fragment {
    public static final String TAG = "MainMenuFragment";

    private mcVersionSpinner mVersionSpinner;

    // ASTRA: account card and log preview (landscape layout only, so every use is null-checked)
    private ImageView mAccountHead;
    private TextView mAccountName, mAccountType, mLogsPreview;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private String mLastAccountKey;
    private final Runnable mAccountPoll = new Runnable() {
        @Override
        public void run() {
            refreshAccountCard();
            mHandler.postDelayed(this, 2500);
        }
    };

    private final ActivityResultLauncher<Object> mModInstallerLauncher =
            registerForActivityResult(new OpenDocumentWithExtension("jar"), (data)->{
                if(data != null) Tools.launchModInstaller(requireContext(), data);
            });

    public MainMenuFragment(){
        super(R.layout.fragment_launcher);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        // ASTRA: the sidebar items are plain views now (not buttons), so they are bound as View
        View mNewsButton = view.findViewById(R.id.news_button);
        View mDiscordButton = view.findViewById(R.id.social_media_button);
        View mCustomControlButton = view.findViewById(R.id.custom_control_button);
        View mInstallJarButton = view.findViewById(R.id.install_jar_button);
        View mShareLogsButton = view.findViewById(R.id.share_logs_button);
        View mOpenDirectoryButton = view.findViewById(R.id.open_files_button);

        ImageButton mEditProfileButton = view.findViewById(R.id.edit_profile_button);
        Button mPlayButton = view.findViewById(R.id.play_button);
        mVersionSpinner = view.findViewById(R.id.mc_version_spinner);

        mNewsButton.setOnClickListener(v -> Tools.openURL(requireActivity(), Tools.URL_HOME));
        mDiscordButton.setOnClickListener(v -> Tools.openURL(requireActivity(), getString(R.string.social_media_invite)));
        mCustomControlButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        mInstallJarButton.setOnClickListener(v -> runInstallerWithConfirmation());
        mEditProfileButton.setOnClickListener(v -> mVersionSpinner.openProfileEditor(requireActivity()));

        mPlayButton.setOnClickListener(v -> ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true));

        mShareLogsButton.setOnClickListener((v) -> shareLog(requireContext()));

        mOpenDirectoryButton.setOnClickListener((v)-> openGameDirectory(v.getContext()));


        mNewsButton.setOnLongClickListener((v)->{
            Tools.swapFragment(requireActivity(), GamepadMapperFragment.class, GamepadMapperFragment.TAG, null);
            return true;
        });

        // ASTRA: account card and logs card
        mAccountHead = view.findViewById(R.id.astra_account_head);
        mAccountName = view.findViewById(R.id.astra_account_name);
        mAccountType = view.findViewById(R.id.astra_account_type);
        mLogsPreview = view.findViewById(R.id.astra_logs_preview);
        View accountSwitch = view.findViewById(R.id.astra_account_switch);
        View logsOpen = view.findViewById(R.id.astra_logs_open);
        if (accountSwitch != null) accountSwitch.setOnClickListener(v -> showAccountDialog());
        if (logsOpen != null) {
            logsOpen.setOnClickListener(v ->
                    Tools.swapFragment(requireActivity(), LogViewerFragment.class, LogViewerFragment.TAG, null));
        }
    }

    /** Offline account, Microsoft account or Ely.by account */
    private static String accountTypeLabel(Account account) {
        switch (account.authType) {
            case MICROSOFT:
                return "Microsoft Account";
            case ELY_BY:
                return "Ely.by Account";
            default:
                return "Offline account";
        }
    }

    /** Show the selected account. An account without a skin face (always the case for offline accounts) gets Steve's head. */
    private void refreshAccountCard() {
        if (mAccountName == null) return;
        MojoApplication.sExecutorService.execute(() -> {
            Account account = null;
            try {
                Accounts accounts = Accounts.load();
                if (accounts.selectionIndex >= 0 && accounts.selectionIndex < accounts.accounts.size()) {
                    account = accounts.accounts.get(accounts.selectionIndex);
                }
            } catch (Exception ignored) {
            }
            Bitmap face = account != null ? account.getSkinFace() : null;
            final boolean steve = face == null;
            if (steve) face = SteveHead.get();
            final Account shown = account;
            final Bitmap finalFace = face;
            final String key = shown == null ? "none"
                    : shown.profileId + "|" + shown.username + "|" + shown.authType + "|" + steve;
            Tools.runOnUiThread(() -> {
                if (!isAdded() || mAccountName == null || key.equals(mLastAccountKey)) return;
                mLastAccountKey = key;
                mAccountName.setText(shown == null ? "No account" : shown.username);
                mAccountType.setText(shown == null ? "Tap Switch to add one" : accountTypeLabel(shown));
                BitmapDrawable drawable = new BitmapDrawable(getResources(), finalFace);
                drawable.setFilterBitmap(false); // keep the pixels sharp
                mAccountHead.setImageDrawable(drawable);
            });
        });
    }

    private void showAccountDialog() {
        MojoApplication.sExecutorService.execute(() -> {
            final Accounts accounts;
            try {
                accounts = Accounts.load();
            } catch (IOException e) {
                return;
            }
            Tools.runOnUiThread(() -> {
                if (!isAdded()) return;
                List<String> names = new ArrayList<>();
                for (Account account : accounts.accounts) {
                    names.add(account.username + "  \u00B7  " + accountTypeLabel(account));
                }
                names.add("+ " + getString(R.string.main_add_account));
                new AlertDialog.Builder(requireContext())
                        .setTitle("Switch account")
                        .setItems(names.toArray(new String[0]), (dialog, which) -> {
                            if (which >= accounts.accounts.size()) {
                                ExtraCore.setValue(ExtraConstants.SELECT_AUTH_METHOD, true);
                                return;
                            }
                            Accounts.setCurrent(accounts.accounts.get(which));
                            // The account spinner at the top right reloads from the same files
                            ExtraCore.setValue(ExtraConstants.REFRESH_ACCOUNT_SPINNER, true);
                            mLastAccountKey = null;
                            refreshAccountCard();
                        })
                        .show();
            });
        });
    }

    /** The last few lines of latestlog.txt, shown on the home page */
    private void refreshLogsPreview() {
        if (mLogsPreview == null) return;
        MojoApplication.sExecutorService.execute(() -> {
            String text;
            File file = new File(Tools.DIR_GAME_HOME, "latestlog.txt");
            if (!file.isFile()) {
                text = "No log yet. Launch the game first.";
            } else {
                ArrayDeque<String> tail = new ArrayDeque<>();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        line = line.replace("\u0003", "").trim();
                        if (line.isEmpty()) continue;
                        if (line.length() > 110) line = line.substring(0, 110);
                        tail.addLast(line);
                        if (tail.size() > 4) tail.removeFirst();
                    }
                } catch (IOException ignored) {
                }
                StringBuilder builder = new StringBuilder();
                for (String line : tail) {
                    if (builder.length() > 0) builder.append('\n');
                    builder.append(line);
                }
                text = builder.length() == 0 ? "The log is empty." : builder.toString();
            }
            final String finalText = text;
            Tools.runOnUiThread(() -> {
                if (isAdded() && mLogsPreview != null) mLogsPreview.setText(finalText);
            });
        });
    }

    private void openGameDirectory(Context context) {
        Instance instance = Instances.loadSelectedInstance();
        if(instance == null) {
            Toast.makeText(context, R.string.no_instance, Toast.LENGTH_LONG).show();
            return;
        }
        File gameDirectory = instance.getGameDirectory();
        if(FileUtils.ensureDirectorySilently(gameDirectory)) {
            openPath(context, gameDirectory, false);
        }else {
            Toast.makeText(context, R.string.gamedir_open_failed, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        ExtraCore.setValue(ExtraConstants.REFRESH_ACCOUNT_SPINNER, true);
        // ASTRA: keep the account card in step with the account spinner, and show the newest log lines
        mHandler.post(mAccountPoll);
        refreshLogsPreview();
    }

    @Override
    public void onPause() {
        super.onPause();
        mHandler.removeCallbacks(mAccountPoll);
    }

    private void runInstallerWithConfirmation() {
        if(!ProgressLayout.ensureNoOngoingTasks(requireContext())) return;
        mModInstallerLauncher.launch(null);
    }
}
