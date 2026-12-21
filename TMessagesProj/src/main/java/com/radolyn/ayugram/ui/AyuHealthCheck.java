package com.radolyn.ayugram.ui;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;

import com.radolyn.ayugram.AyuConfig;
import com.radolyn.ayugram.database.AyuStore;
import com.radolyn.ayugram.messages.AyuMessagesController;
import com.radolyn.ayugram.utils.AyuArchiveLock;
import com.radolyn.ayugram.utils.AyuCrashLog;
import com.radolyn.ayugram.utils.AyuGhostPlan;
import com.radolyn.ayugram.utils.AyuPeekOnline;
import com.radolyn.ayugram.utils.AyuUpdates;
import com.radolyn.ayugram.utils.NeiroApiKeys;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.utils.recorder.round.RoundVideoCameraProbe;
import org.telegram.utils.settings.SharedSettings;

import java.io.File;

/**
 * "Check everything": runs the checks that matter most and shows one list, ✓ for fine, ⚠ for
 * worth a look, ✗ for broken. Reads only; nothing is changed, "peek online" included.
 */
public final class AyuHealthCheck {

    private static final String OK = "✓ ";
    private static final String WARN = "⚠ ";
    private static final String BAD = "✗ ";

    private AyuHealthCheck() {
    }

    public static void run(BaseFragment fragment) {
        final Activity activity = fragment.getParentActivity();
        if (activity == null) {
            return;
        }
        final AlertDialog progress = new AlertDialog(activity, AlertDialog.ALERT_TYPE_SPINNER);
        progress.setCanCancel(true);
        progress.show();
        final int account = fragment.getCurrentAccount();
        Utilities.globalQueue.postRunnable(() -> {
            final StringBuilder report = new StringBuilder();
            local(activity, report);
            AyuPeekOnline.selfTest(account, (rules, everyone, unsupported, error) -> {
                if (error != null) {
                    line(report, WARN, LocaleController.formatString(R.string.AyuPeekTestError, error));
                } else if (unsupported != null) {
                    line(report, BAD, LocaleController.formatString(R.string.AyuPeekTestBad, unsupported));
                } else {
                    line(report, OK, everyone ? LocaleController.getString(R.string.AyuPeekTestEveryone)
                            : LocaleController.formatString(R.string.AyuPeekTestOk, rules));
                }
                AndroidUtilities.runOnUIThread(() -> {
                    try {
                        progress.dismiss();
                    } catch (Exception ignore) {
                    }
                    if (fragment.getParentActivity() == null) {
                        return;
                    }
                    final String text = report.toString().trim();
                    new AlertDialog.Builder(fragment.getParentActivity())
                            .setTitle(LocaleController.getString(R.string.NeiroHealthTitle))
                            .setMessage(text)
                            .setPositiveButton(LocaleController.getString(R.string.OK), null)
                            .setNeutralButton(LocaleController.getString(R.string.Copy), (d, w) ->
                                    AndroidUtilities.addToClipboard(text))
                            .show();
                });
            });
        });
    }

    /** Everything that does not need the network. */
    private static void local(Activity activity, StringBuilder report) {
        AyuConfig.load();

        line(report, NeiroApiKeys.ready() ? OK : BAD, LocaleController.getString(
                NeiroApiKeys.ready() ? R.string.NeiroHealthKeysOk : R.string.NeiroHealthKeysMissing));

        if (AyuConfig.isGhostModeActive()) {
            if (AyuGhostPlan.sendingShowsOnline(AyuConfig.sendOnlinePackets, AyuConfig.useScheduledMessages)) {
                line(report, WARN, LocaleController.getString(R.string.NeiroHealthGhostGap));
            } else {
                line(report, OK, LocaleController.formatString(R.string.NeiroHealthGhostOk, AyuConfig.scheduleDelaySec));
            }
        } else {
            line(report, OK, LocaleController.getString(R.string.NeiroHealthGhostOff));
        }

        try {
            line(report, OK, LocaleController.formatString(R.string.NeiroHealthArchive,
                    AyuStore.get().countDeleted(), AyuStore.get().countEdited()));
        } catch (Exception e) {
            line(report, BAD, LocaleController.formatString(R.string.NeiroHealthArchiveBad, String.valueOf(e.getMessage())));
        }

        final File folder = AyuMessagesController.attachmentsPath();
        line(report, folder.canWrite() ? OK : BAD, LocaleController.getString(
                folder.canWrite() ? R.string.NeiroHealthFolderOk : R.string.NeiroHealthFolderBad));

        final boolean notifications = Build.VERSION.SDK_INT < 33
                || activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        line(report, notifications ? OK : WARN, LocaleController.getString(
                notifications ? R.string.NeiroHealthNotifyOk : R.string.NeiroHealthNotifyOff));

        if (AyuConfig.lockArchive && !AyuArchiveLock.isAvailable(activity)) {
            line(report, WARN, LocaleController.getString(R.string.AyuLockUnavailable));
        }

        try {
            final RoundVideoCameraProbe.Report camera = RoundVideoCameraProbe.probe(activity,
                    SharedSettings.roundVideoOutputResolution.get(), SharedSettings.roundVideoFrameRate.get());
            line(report, camera.result >= camera.cap ? OK : WARN, LocaleController.formatString(
                    R.string.NeiroHealthCamera, camera.output.getSize() + "p", camera.result, camera.cap));
        } catch (Exception e) {
            line(report, WARN, LocaleController.formatString(R.string.RoundVideoCheckFailed, String.valueOf(e.getMessage())));
        }

        final int crashes = AyuCrashLog.reports(activity).size();
        line(report, crashes == 0 ? OK : WARN, LocaleController.formatString(R.string.NeiroHealthCrashes, crashes));

        line(report, OK, LocaleController.getString(AyuUpdates.available()
                ? R.string.NeiroHealthUpdatesOn : R.string.NeiroHealthUpdatesLocal));
    }

    private static synchronized void line(StringBuilder report, String mark, String text) {
        report.append(mark).append(text).append("\n\n");
    }
}
