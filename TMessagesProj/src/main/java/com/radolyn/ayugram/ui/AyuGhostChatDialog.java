package com.radolyn.ayugram.ui;

import com.radolyn.ayugram.AyuConfig;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;

/**
 * Opened from the ghost in a chat's header: says how ghost mode sends in this chat and lets
 * this one chat send at once, or turns ghost mode off.
 */
public final class AyuGhostChatDialog {

    private AyuGhostChatDialog() {
    }

    public static void show(BaseFragment fragment, long dialogId, Runnable changed) {
        if (fragment.getParentActivity() == null) {
            return;
        }
        final boolean instant = AyuConfig.isGhostInstant(dialogId);
        final String text = instant
                ? LocaleController.getString(R.string.NeiroGhostChatInstant)
                : LocaleController.formatString(R.string.NeiroGhostChatDelayed, AyuConfig.scheduleDelaySec);
        new AlertDialog.Builder(fragment.getParentActivity())
                .setTitle(LocaleController.getString(R.string.NeiroGhostChatTitle))
                .setMessage(text)
                .setPositiveButton(LocaleController.getString(instant ? R.string.NeiroGhostChatMakeDelayed : R.string.NeiroGhostChatMakeInstant), (d, w) -> {
                    AyuConfig.setGhostInstant(dialogId, !instant);
                    changed.run();
                })
                .setNeutralButton(LocaleController.getString(R.string.NeiroGhostChatOff), (d, w) -> {
                    AyuConfig.setGhostMode(false);
                    changed.run();
                })
                .setNegativeButton(LocaleController.getString(R.string.Close), null)
                .show();
    }
}
