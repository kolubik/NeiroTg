package com.radolyn.ayugram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.radolyn.ayugram.database.AyuStore;
import com.radolyn.ayugram.utils.AyuPresenceLog;
import com.radolyn.ayugram.utils.AyuPresencePlan;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * "My online": when the account itself showed online, per the server and per this phone, with
 * ghost mode going on and off. Answers "was I seen since I turned ghost mode on?".
 */
public class AyuPresenceActivity extends BaseFragment {

    private static final int CHECK_ITEM = 1;
    private static final int CLEAR_ITEM = 2;
    private static final int EXPORT_ITEM = 3;
    private static final int LIMIT = 1000;

    private final List<Object> rows = new ArrayList<>();
    private AyuPresencePlan.Summary summary;
    private RecyclerListView listView;
    private Adapter adapter;
    private TextView emptyView;

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle(LocaleController.getString(R.string.AyuPresenceTitle));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                } else if (id == CHECK_ITEM) {
                    checkNow();
                } else if (id == CLEAR_ITEM) {
                    askToClear();
                } else if (id == EXPORT_ITEM) {
                    export();
                }
            }
        });
        final ActionBarMenu menu = actionBar.createMenu();
        menu.addItem(CHECK_ITEM, R.drawable.msg_retry);
        menu.addItem(EXPORT_ITEM, R.drawable.msg_share);
        menu.addItem(CLEAR_ITEM, R.drawable.msg_delete);

        final FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        emptyView = new TextView(context);
        emptyView.setText(LocaleController.getString(R.string.AyuPresenceEmpty));
        emptyView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        emptyView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setPadding(dp(32), dp(32), dp(32), dp(32));
        emptyView.setVisibility(View.GONE);
        root.addView(emptyView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        listView = new RecyclerListView(context);
        listView.setLayoutManager(new LinearLayoutManager(context));
        listView.setAdapter(adapter = new Adapter());
        listView.setPadding(0, 0, 0, dp(16));
        listView.setClipToPadding(false);
        root.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        fragmentView = root;
        load();
        return fragmentView;
    }

    private void load() {
        final long userId = UserConfig.getInstance(currentAccount).getClientUserId();
        Utilities.globalQueue.postRunnable(() -> {
            List<AyuPresencePlan.Entry> entries;
            try {
                entries = AyuStore.get().getPresence(userId, LIMIT);
            } catch (Exception e) {
                FileLog.e("AyuGram: reading presence", e);
                entries = new ArrayList<>();
            }
            final List<AyuPresencePlan.Entry> loaded = entries;
            final AyuPresencePlan.Summary loadedSummary = AyuPresencePlan.summary(loaded);
            AndroidUtilities.runOnUIThread(() -> {
                if (isFinishing()) {
                    return;
                }
                summary = loadedSummary;
                rows.clear();
                int lastDay = Integer.MIN_VALUE;
                final Calendar calendar = Calendar.getInstance();
                for (AyuPresencePlan.Entry entry : loaded) {
                    calendar.setTimeInMillis(entry.timeMs);
                    final int day = calendar.get(Calendar.YEAR) * 1000 + calendar.get(Calendar.DAY_OF_YEAR);
                    if (day != lastDay) {
                        rows.add(Long.valueOf(entry.timeMs));
                        lastDay = day;
                    }
                    rows.add(entry);
                }
                adapter.notifyDataSetChanged();
                emptyView.setVisibility(loaded.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    /** Asks the server how it shows the account right now, and notes the answer. */
    private void checkNow() {
        final TLRPC.TL_users_getUsers request = new TLRPC.TL_users_getUsers();
        request.id.add(new TLRPC.TL_inputUserSelf());
        getConnectionsManager().sendRequest(request, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (isFinishing()) {
                return;
            }
            TLRPC.User self = null;
            if (response instanceof org.telegram.tgnet.Vector) {
                final org.telegram.tgnet.Vector<?> vector = (org.telegram.tgnet.Vector<?>) response;
                if (!vector.objects.isEmpty() && vector.objects.get(0) instanceof TLRPC.User) {
                    self = (TLRPC.User) vector.objects.get(0);
                }
            }
            if (self == null || self.status == null) {
                BulletinFactory.of(this).createErrorBulletin(LocaleController.formatString(R.string.AyuPresenceCheckFailed,
                        error != null ? error.text : "—")).show();
                return;
            }
            AyuPresenceLog.onCheck(currentAccount, self.status);
            BulletinFactory.of(this).createSimpleBulletin(R.raw.info, describeStatus(self.status)).show();
            AndroidUtilities.runOnUIThread(this::load, 400);
        }));
    }

    /** The whole history as a plain text file, offered to other apps. */
    private void export() {
        if (getParentActivity() == null) {
            return;
        }
        final android.app.Activity activity = getParentActivity();
        final long userId = UserConfig.getInstance(currentAccount).getClientUserId();
        Utilities.globalQueue.postRunnable(() -> {
            try {
                final List<AyuPresencePlan.Entry> entries = AyuStore.get().getPresence(userId, 100_000);
                final java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US);
                final StringBuilder text = new StringBuilder();
                text.append(LocaleController.getString(R.string.AyuPresenceTitle)).append("\n\n");
                for (int i = entries.size() - 1; i >= 0; i--) {
                    final AyuPresencePlan.Entry entry = entries.get(i);
                    text.append(format.format(new java.util.Date(entry.timeMs))).append("  ").append(describe(entry)).append('\n');
                }
                final java.io.File file = new java.io.File(com.radolyn.ayugram.utils.AyuFiles.exportDir(activity),
                        "my-online-" + new java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.US).format(new java.util.Date()) + ".txt");
                try (java.io.Writer out = new java.io.OutputStreamWriter(new java.io.FileOutputStream(file), java.nio.charset.StandardCharsets.UTF_8)) {
                    out.write(text.toString());
                }
                AndroidUtilities.runOnUIThread(() -> com.radolyn.ayugram.utils.AyuFiles.share(activity, file, "text/plain",
                        LocaleController.getString(R.string.AyuPresenceTitle)));
            } catch (Exception e) {
                FileLog.e("AyuGram: presence export", e);
            }
        });
    }

    private void askToClear() {
        if (getParentActivity() == null) {
            return;
        }
        new AlertDialog.Builder(getParentActivity())
                .setMessage(LocaleController.getString(R.string.AyuPresenceClearInfo))
                .setPositiveButton(LocaleController.getString(R.string.Delete), (d, w) -> {
                    final long userId = UserConfig.getInstance(currentAccount).getClientUserId();
                    Utilities.globalQueue.postRunnable(() -> {
                        AyuStore.get().clearPresence(userId);
                        AndroidUtilities.runOnUIThread(this::load);
                    });
                })
                .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
                .show();
    }

    private static String time(long ms) {
        return LocaleController.getInstance().getFormatterDay().format(ms);
    }

    private static String describeStatus(TLRPC.UserStatus status) {
        if (status instanceof TLRPC.TL_userStatusOnline) {
            return LocaleController.getString(R.string.AyuPresenceNowOnline);
        }
        if (status instanceof TLRPC.TL_userStatusOffline) {
            return LocaleController.formatString(R.string.AyuPresenceNowOffline,
                    LocaleController.formatDateAudio(status.expires, true));
        }
        return LocaleController.getString(R.string.AyuPresenceHidden);
    }

    /** One entry as a line of text. */
    private static String describe(AyuPresencePlan.Entry entry) {
        switch (entry.kind) {
            case AyuPresencePlan.GHOST_ON: return LocaleController.getString(R.string.AyuPresenceGhostOn);
            case AyuPresencePlan.GHOST_OFF: return LocaleController.getString(R.string.AyuPresenceGhostOff);
            case AyuPresencePlan.SERVER_ONLINE: return LocaleController.getString(R.string.AyuPresenceServerOnline);
            case AyuPresencePlan.SERVER_OFFLINE: return entry.value > 0
                    ? LocaleController.formatString(R.string.AyuPresenceServerOffline, time(entry.value * 1000L))
                    : LocaleController.getString(R.string.AyuPresenceServerOfflinePlain);
            case AyuPresencePlan.SERVER_HIDDEN: return LocaleController.getString(R.string.AyuPresenceHidden);
            case AyuPresencePlan.SENT_ONLINE: return LocaleController.getString(R.string.AyuPresenceSentOnline);
            case AyuPresencePlan.SENT_OFFLINE: return LocaleController.getString(R.string.AyuPresenceSentOffline);
            case AyuPresencePlan.VISIBLE_SEND: return LocaleController.getString(R.string.AyuPresenceVisibleSend);
            case AyuPresencePlan.CHECK_ONLINE: return LocaleController.getString(R.string.AyuPresenceCheckOnline);
            case AyuPresencePlan.CHECK_OFFLINE: return entry.value > 0
                    ? LocaleController.formatString(R.string.AyuPresenceCheckOffline, time(entry.value * 1000L))
                    : LocaleController.getString(R.string.AyuPresenceCheckOfflinePlain);
            default: return "—";
        }
    }

    /** Green for seen online, grey for offline or hidden, violet for ghost mode, amber for a slip. */
    private static int dotColor(int kind) {
        switch (kind) {
            case AyuPresencePlan.SERVER_ONLINE:
            case AyuPresencePlan.CHECK_ONLINE:
            case AyuPresencePlan.SENT_ONLINE:
                return 0xff3fb950;
            case AyuPresencePlan.GHOST_ON:
            case AyuPresencePlan.GHOST_OFF:
                return 0xff8a3ffc;
            case AyuPresencePlan.VISIBLE_SEND:
                return 0xffe3a008;
            default:
                return 0xff8b949e;
        }
    }

    private String summaryText() {
        if (summary == null || !summary.ghostOn) {
            return LocaleController.getString(R.string.AyuPresenceSummaryOff);
        }
        final String since = LocaleController.formatDateAudio(summary.ghostSinceMs / 1000L, true);
        if (summary.seenOnline == 0 && summary.visibleSends == 0) {
            return LocaleController.formatString(R.string.AyuPresenceSummaryClean, since);
        }
        return LocaleController.formatString(R.string.AyuPresenceSummarySeen, since, summary.seenOnline,
                summary.visibleSends,
                summary.lastSeenOnlineMs > 0 ? LocaleController.formatDateAudio(summary.lastSeenOnlineMs / 1000L, true) : "—");
    }

    private class Adapter extends RecyclerListView.SelectionAdapter {

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return false;
        }

        @Override
        public int getItemCount() {
            return rows.isEmpty() ? 0 : rows.size() + 1;
        }

        @Override
        public int getItemViewType(int position) {
            if (position == 0) {
                return 0;
            }
            return rows.get(position - 1) instanceof Long ? 1 : 2;
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            final Context context = parent.getContext();
            final View view;
            if (viewType == 0) {
                final TextView card = new TextView(context);
                card.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
                card.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
                card.setPadding(dp(16), dp(14), dp(16), dp(14));
                card.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
                view = card;
            } else if (viewType == 1) {
                final TextView day = new TextView(context);
                day.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
                day.setTypeface(AndroidUtilities.bold());
                day.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader));
                day.setPadding(dp(16), dp(16), dp(16), dp(6));
                view = day;
            } else {
                view = new EntryCell(context);
            }
            view.setLayoutParams(new RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            if (position == 0) {
                ((TextView) holder.itemView).setText(summaryText());
                return;
            }
            final Object row = rows.get(position - 1);
            if (row instanceof Long) {
                ((TextView) holder.itemView).setText(LocaleController.formatDateChat((Long) row / 1000L));
            } else {
                ((EntryCell) holder.itemView).bind((AyuPresencePlan.Entry) row);
            }
        }
    }

    private static class EntryCell extends LinearLayout {

        private final View dot;
        private final GradientDrawable dotDrawable = new GradientDrawable();
        private final TextView time;
        private final TextView text;

        EntryCell(Context context) {
            super(context);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
            setPadding(dp(16), dp(10), dp(16), dp(10));
            dot = new View(context);
            dotDrawable.setShape(GradientDrawable.OVAL);
            dot.setBackground(dotDrawable);
            addView(dot, LayoutHelper.createLinear(10, 10, 0, 0, 12, 0));
            time = new TextView(context);
            time.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            time.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
            addView(time, LayoutHelper.createLinear(52, LayoutHelper.WRAP_CONTENT));
            text = new TextView(context);
            text.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            text.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            text.setEllipsize(TextUtils.TruncateAt.END);
            addView(text, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        }

        void bind(AyuPresencePlan.Entry entry) {
            dotDrawable.setColor(dotColor(entry.kind));
            time.setText(AyuPresenceActivity.time(entry.timeMs));
            text.setText(describe(entry));
        }
    }
}
