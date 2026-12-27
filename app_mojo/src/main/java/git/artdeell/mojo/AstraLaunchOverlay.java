package git.artdeell.mojo;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.kdt.mcgui.ProgressLayout;

import git.artdeell.mojo.progresskeeper.ProgressKeeper;
import git.artdeell.mojo.progresskeeper.ProgressListener;

/**
 * ASTRA: a card over the launcher that appears the moment Play is pressed. It shows three steps (checking the
 * files, downloading them, starting the game) and the download message from the launcher, which includes the
 * size in MB. When the game window takes over, the launcher pauses and the card goes away.
 * "Hide" only hides the card: the launch itself has no cancel, so it keeps going with the bottom progress bar.
 */
public class AstraLaunchOverlay {
    private static final int PENDING = 0;
    private static final int ACTIVE = 1;
    private static final int DONE = 2;

    /** If nothing happens for this long the launch has most likely failed, so the card must not stay forever */
    private static final long IDLE_LIMIT_MS = 30_000;
    /** The game normally takes over within a few seconds after the downloads end */
    private static final long START_LIMIT_MS = 10_000;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final View mRoot;
    private final TextView mStatus;
    private final ProgressBar mBar;
    private final View[][] mIcons = new View[3][3];
    private final TextView[] mTexts = new TextView[3];
    private final TaskListener mRuntimeListener = new TaskListener(0);
    private final TaskListener mDownloadListener = new TaskListener(1);

    private boolean mShown = false;
    private long mLastActivity = 0;
    private long mStartingSince = 0;

    private final Runnable mWatchdog = new Runnable() {
        @Override
        public void run() {
            if (!mShown) return;
            long now = System.currentTimeMillis();
            boolean idle = now - mLastActivity > IDLE_LIMIT_MS;
            boolean startingTooLong = mStartingSince > 0 && now - mStartingSince > START_LIMIT_MS;
            if (idle || startingTooLong) {
                hide();
            } else {
                mHandler.postDelayed(this, 1000);
            }
        }
    };

    public AstraLaunchOverlay(Activity activity) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        mRoot = LayoutInflater.from(activity).inflate(R.layout.view_astra_launch_overlay, content, false);
        content.addView(mRoot);

        mStatus = mRoot.findViewById(R.id.astra_launch_status);
        mBar = mRoot.findViewById(R.id.astra_launch_progress);

        int[][] ids = {
                {R.id.astra_step1_wait, R.id.astra_step1_spin, R.id.astra_step1_done},
                {R.id.astra_step2_wait, R.id.astra_step2_spin, R.id.astra_step2_done},
                {R.id.astra_step3_wait, R.id.astra_step3_spin, R.id.astra_step3_done},
        };
        int[] textIds = {R.id.astra_step1_text, R.id.astra_step2_text, R.id.astra_step3_text};
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) mIcons[i][j] = mRoot.findViewById(ids[i][j]);
            mTexts[i] = mRoot.findViewById(textIds[i]);
        }

        mRoot.findViewById(R.id.astra_launch_hide).setOnClickListener(v -> hide());

        ProgressKeeper.addListener(ProgressLayout.UNPACK_RUNTIME, mRuntimeListener);
        ProgressKeeper.addListener(ProgressLayout.DOWNLOAD_GAME, mDownloadListener);
    }

    /** Call when the launch really starts, after Play was accepted */
    public void show() {
        mShown = true;
        mStartingSince = 0;
        mLastActivity = System.currentTimeMillis();
        mStatus.setText("");
        setStep(0, ACTIVE);
        setStep(1, PENDING);
        setStep(2, PENDING);
        mBar.setIndeterminate(true);
        mRoot.setVisibility(View.VISIBLE);
        mHandler.removeCallbacks(mWatchdog);
        mHandler.postDelayed(mWatchdog, 1000);
    }

    public void hide() {
        mShown = false;
        mStartingSince = 0;
        mHandler.removeCallbacks(mWatchdog);
        mRoot.setVisibility(View.GONE);
    }

    public void destroy() {
        hide();
        ProgressKeeper.removeListener(ProgressLayout.UNPACK_RUNTIME, mRuntimeListener);
        ProgressKeeper.removeListener(ProgressLayout.DOWNLOAD_GAME, mDownloadListener);
    }

    private void setStep(int index, int state) {
        mIcons[index][0].setVisibility(state == PENDING ? View.VISIBLE : View.GONE);
        mIcons[index][1].setVisibility(state == ACTIVE ? View.VISIBLE : View.GONE);
        mIcons[index][2].setVisibility(state == DONE ? View.VISIBLE : View.GONE);
        mTexts[index].setTextColor(getColor(state == PENDING ? R.color.secondary_text : R.color.primary_text));
    }

    private int getColor(int resource) {
        return mRoot.getResources().getColor(resource);
    }

    /** Follows one task of the launcher (unpacking the runtime or downloading the game) and moves the steps */
    private class TaskListener implements ProgressListener {
        private final int mStep;

        TaskListener(int step) {
            mStep = step;
        }

        @Override
        public void onProgressStarted() {
            mHandler.post(() -> {
                if (!mShown) return;
                for (int i = 0; i < mStep; i++) setStep(i, DONE);
                setStep(mStep, ACTIVE);
                mBar.setIndeterminate(true);
                mLastActivity = System.currentTimeMillis();
            });
        }

        @Override
        public void onProgressUpdated(int progress, int resid, Object... va) {
            mHandler.post(() -> {
                if (!mShown) return;
                String text = "";
                try {
                    if (resid != -1) text = mRoot.getContext().getString(resid, va);
                    else if (va != null && va.length > 0 && va[0] != null) text = String.valueOf(va[0]);
                } catch (Exception ignored) {
                    // A message with a wrong format must not break the card
                }
                mStatus.setText(text);
                if (progress >= 0) {
                    mBar.setIndeterminate(false);
                    mBar.setProgress(Math.min(100, progress));
                }
                mLastActivity = System.currentTimeMillis();
            });
        }

        @Override
        public void onProgressEnded() {
            mHandler.post(() -> {
                if (!mShown) return;
                setStep(mStep, DONE);
                if (mStep + 1 < 3) setStep(mStep + 1, ACTIVE);
                mBar.setIndeterminate(true);
                mStatus.setText("");
                mLastActivity = System.currentTimeMillis();
                // Once the downloads are done only the start of the game is left
                if (mStep == 1) {
                    setStep(2, ACTIVE);
                    mStartingSince = System.currentTimeMillis();
                }
            });
        }
    }
}
