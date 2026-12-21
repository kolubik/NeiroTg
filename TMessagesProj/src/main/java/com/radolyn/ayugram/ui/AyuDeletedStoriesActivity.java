package com.radolyn.ayugram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.ThumbnailUtils;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.radolyn.ayugram.database.AyuStore;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Stories their authors deleted, kept as far as this phone had them, newest first. */
public class AyuDeletedStoriesActivity extends BaseFragment {

    private static final int LIMIT = 500;

    private final List<AyuStore.KeptStory> stories = new ArrayList<>();
    private Adapter adapter;
    private TextView emptyView;

    @Override
    public View createView(Context context) {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setTitle(LocaleController.getString(R.string.NeiroDeletedStories));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });
        final FrameLayout root = new FrameLayout(context);
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        emptyView = new TextView(context);
        emptyView.setText(LocaleController.getString(R.string.NeiroDeletedStoriesEmpty));
        emptyView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
        emptyView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setPadding(dp(32), dp(32), dp(32), dp(32));
        emptyView.setVisibility(View.GONE);
        root.addView(emptyView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        final RecyclerListView listView = new RecyclerListView(context);
        listView.setLayoutManager(new LinearLayoutManager(context));
        listView.setAdapter(adapter = new Adapter());
        listView.setOnItemClickListener((view, position) -> showActions(stories.get(position)));
        root.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        fragmentView = root;
        load();
        return fragmentView;
    }

    private void load() {
        final long userId = UserConfig.getInstance(currentAccount).getClientUserId();
        Utilities.globalQueue.postRunnable(() -> {
            List<AyuStore.KeptStory> loaded;
            try {
                loaded = AyuStore.get().getStories(userId, LIMIT);
            } catch (Exception e) {
                FileLog.e("NeiroTg: reading deleted stories", e);
                loaded = new ArrayList<>();
            }
            final List<AyuStore.KeptStory> result = loaded;
            AndroidUtilities.runOnUIThread(() -> {
                if (isFinishing()) {
                    return;
                }
                stories.clear();
                stories.addAll(result);
                adapter.notifyDataSetChanged();
                emptyView.setVisibility(stories.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    private void showActions(AyuStore.KeptStory s) {
        if (getParentActivity() == null) {
            return;
        }
        final File file = TextUtils.isEmpty(s.mediaPath) ? null : new File(s.mediaPath);
        final boolean hasFile = file != null && file.isFile();
        final String mime = s.video ? "video/mp4" : "image/jpeg";
        final List<CharSequence> labels = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();
        if (hasFile) {
            labels.add(LocaleController.getString(R.string.NeiroStoryOpen));
            actions.add(() -> AndroidUtilities.openForView(file, file.getName(), mime, getParentActivity(), null, false));
            labels.add(LocaleController.getString(R.string.AyuShareMessage));
            actions.add(() -> com.radolyn.ayugram.utils.AyuFiles.share(getParentActivity(), file, mime,
                    LocaleController.getString(R.string.NeiroDeletedStories)));
        }
        if (!TextUtils.isEmpty(s.caption)) {
            labels.add(LocaleController.getString(R.string.Copy));
            actions.add(() -> AndroidUtilities.addToClipboard(s.caption));
        }
        labels.add(LocaleController.getString(R.string.AyuForgetMessage));
        actions.add(() -> Utilities.globalQueue.postRunnable(() -> {
            final String path = AyuStore.get().deleteStory(s.id);
            if (!TextUtils.isEmpty(path)) {
                new File(path).delete();
            }
            AndroidUtilities.runOnUIThread(this::load);
        }));
        new AlertDialog.Builder(getParentActivity())
                .setTitle(author(s.dialogId))
                .setItems(labels.toArray(new CharSequence[0]), (d, which) -> actions.get(which).run())
                .show();
    }

    private String author(long id) {
        if (DialogObject.isUserDialog(id)) {
            final TLRPC.User user = MessagesController.getInstance(currentAccount).getUser(id);
            if (user != null) {
                return ContactsController.formatName(user.first_name, user.last_name);
            }
        } else {
            final TLRPC.Chat chat = MessagesController.getInstance(currentAccount).getChat(-id);
            if (chat != null) {
                return chat.title;
            }
        }
        return LocaleController.getString(R.string.NeiroStatsUnknown);
    }

    private class Adapter extends RecyclerListView.SelectionAdapter {

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return true;
        }

        @Override
        public int getItemCount() {
            return stories.size();
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            final StoryCell cell = new StoryCell(parent.getContext());
            cell.setLayoutParams(new RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT));
            return new RecyclerListView.Holder(cell);
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            ((StoryCell) holder.itemView).bind(stories.get(position));
        }
    }

    private class StoryCell extends LinearLayout {

        private final ImageView thumb;
        private final TextView title;
        private final TextView subtitle;
        private String boundPath;

        StoryCell(Context context) {
            super(context);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setBackground(Theme.getSelectorDrawable(true));
            setPadding(dp(16), dp(10), dp(16), dp(10));
            thumb = new ImageView(context);
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumb.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
            addView(thumb, LayoutHelper.createLinear(48, 64, 0, 0, 14, 0));
            final LinearLayout texts = new LinearLayout(context);
            texts.setOrientation(VERTICAL);
            title = new TextView(context);
            title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            title.setTypeface(AndroidUtilities.bold());
            title.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(title);
            subtitle = new TextView(context);
            subtitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            subtitle.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
            subtitle.setMaxLines(2);
            subtitle.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(subtitle);
            addView(texts, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
        }

        void bind(AyuStore.KeptStory s) {
            title.setText(author(s.dialogId));
            final StringBuilder b = new StringBuilder();
            b.append(LocaleController.formatDateAudio(s.date, true));
            final boolean hasFile = !TextUtils.isEmpty(s.mediaPath) && new File(s.mediaPath).isFile();
            b.append(" · ").append(LocaleController.getString(!hasFile ? R.string.NeiroStoryNoFile
                    : s.video ? R.string.NeiroStoryVideo : R.string.NeiroStoryPhoto));
            if (!TextUtils.isEmpty(s.caption)) {
                b.append('\n').append(s.caption);
            }
            subtitle.setText(b);
            thumb.setImageBitmap(null);
            boundPath = hasFile ? s.mediaPath : null;
            if (boundPath == null) {
                return;
            }
            final String path = boundPath;
            final boolean video = s.video;
            Utilities.globalQueue.postRunnable(() -> {
                Bitmap bitmap = null;
                try {
                    if (video) {
                        bitmap = ThumbnailUtils.createVideoThumbnail(path, MediaStore.Images.Thumbnails.MINI_KIND);
                    } else {
                        final BitmapFactory.Options o = new BitmapFactory.Options();
                        o.inSampleSize = 8;
                        bitmap = BitmapFactory.decodeFile(path, o);
                    }
                } catch (Throwable ignore) {
                    // No preview; the row still opens the file.
                }
                final Bitmap result = bitmap;
                AndroidUtilities.runOnUIThread(() -> {
                    if (path.equals(boundPath)) {
                        thumb.setImageBitmap(result);
                    }
                });
            });
        }
    }
}
