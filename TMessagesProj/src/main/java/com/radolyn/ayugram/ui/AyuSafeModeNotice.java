package com.radolyn.ayugram.ui;

import android.app.Activity;

import com.radolyn.ayugram.utils.AyuCrashLog;
import com.radolyn.ayugram.utils.AyuFiles;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;

import java.io.File;
import java.util.List;

/** Tells the user NeiroTg started in safe mode and offers the latest crash report. */
public final class AyuSafeModeNotice {

    private AyuSafeModeNotice() {
    }

    public static void show(Activity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        final List<File> reports = AyuCrashLog.reports(activity);
        final AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(LocaleController.getString(R.string.NeiroSafeModeTitle))
                .setMessage(LocaleController.getString(R.string.NeiroSafeModeText))
                .setPositiveButton(LocaleController.getString(R.string.OK), null);
        if (!reports.isEmpty()) {
            builder.setNeutralButton(LocaleController.getString(R.string.NeiroSafeModeShare), (d, w) ->
                    AyuFiles.shareMessage(activity, AyuCrashLog.read(reports.get(0)), null, null, false));
        }
        builder.show();
    }
}
