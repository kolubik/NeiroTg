package com.radolyn.ayugram.ui;

import com.radolyn.ayugram.AyuConfig;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;

/**
 * Switches ghost mode, from the settings or the chat list button. The first time it goes on,
 * it says what changes, the message delay above all, before anything changes.
 */
public final class AyuGhostToggle {

    private AyuGhostToggle() {
    }

    /** Flips ghost mode; {@code after} gets the new state once it is applied. */
    public static void toggle(BaseFragment fragment, org.telegram.messenger.Utilities.Callback<Boolean> after) {
        final boolean on = !AyuConfig.isGhostModeActive();
        if (!on || AyuConfig.noteShown("ghostDelay") || fragment.getParentActivity() == null) {
            apply(on, after);
            return;
        }
        new AlertDialog.Builder(fragment.getParentActivity())
                .setTitle(LocaleController.getString(R.string.AyuGhostMode))
                .setMessage(LocaleController.formatString(R.string.AyuGhostIntro, AyuConfig.scheduleDelaySec))
                .setPositiveButton(LocaleController.getString(R.string.AyuGhostIntroOn), (d, w) -> {
                    AyuConfig.markNoteShown("ghostDelay");
                    apply(true, after);
                })
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .show();
    }

    private static void apply(boolean on, org.telegram.messenger.Utilities.Callback<Boolean> after) {
        AyuConfig.setGhostMode(on);
        after.run(on);
    }
}
