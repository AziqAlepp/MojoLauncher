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
    private TextView mAccountName, mAccountType;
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

        // ASTRA: account card (the log page is a button on the rail now)
        mAccountHead = view.findViewById(R.id.astra_account_head);
        mAccountName = view.findViewById(R.id.astra_account_name);
        mAccountType = view.findViewById(R.id.astra_account_type);
        View accountSwitch = view.findViewById(R.id.astra_account_switch);
        if (accountSwitch != null) accountSwitch.setOnClickListener(v -> showAccountDialog());

        // ASTRA: three of the six hidden buttons, as chips under the account card
        View astraOpenDir = view.findViewById(R.id.astra_open_dir);
        if (astraOpenDir != null) astraOpenDir.setOnClickListener(v -> openGameDirectory(v.getContext()));
        View astraRunJar = view.findViewById(R.id.astra_run_jar);
        if (astraRunJar != null) astraRunJar.setOnClickListener(v -> runInstallerWithConfirmation());
        View astraWiki = view.findViewById(R.id.astra_wiki);
        if (astraWiki != null) astraWiki.setOnClickListener(v -> Tools.openURL(requireActivity(), Tools.URL_HOME));
        View astraDiscord = view.findViewById(R.id.astra_discord);
        if (astraDiscord != null) {
            astraDiscord.setOnClickListener(v -> Tools.openURL(requireActivity(), getString(R.string.social_media_invite)));
        }
        View astraControls = view.findViewById(R.id.astra_open_controls);
        if (astraControls != null) {
            astraControls.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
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
        // ASTRA: keep the account card in step with the account spinner
        mHandler.post(mAccountPoll);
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
