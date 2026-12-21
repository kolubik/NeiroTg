package com.radolyn.ayugram.utils;

import com.radolyn.ayugram.AyuConfig;
import com.radolyn.ayugram.database.AyuStore;
import com.radolyn.ayugram.messages.AyuMessagesController;

import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_stories;

import java.io.File;

/**
 * Keeps a story its author deleted, as far as this phone already had it: the caption and,
 * when the photo or video was fully downloaded (it was watched), a copy of the file. A story
 * never opened here has no file to keep, so only its caption and date are kept.
 */
public final class AyuDeletedStories {

    private AyuDeletedStories() {
    }

    /** Called by StoriesController with the story as it was before the deletion arrived. */
    public static void onDeleted(int account, long dialogId, TL_stories.StoryItem story) {
        if (story == null || story instanceof TL_stories.TL_storyItemDeleted) {
            return;
        }
        AyuConfig.load();
        if (!AyuConfig.saveDeletedStories || AyuConfig.isExcluded(dialogId)
                || dialogId == UserConfig.getInstance(account).getClientUserId()) {
            return;
        }
        final long userId = UserConfig.getInstance(account).getClientUserId();
        final int keptAt = (int) (System.currentTimeMillis() / 1000L);
        Utilities.globalQueue.postRunnable(() -> {
            try {
                final AyuStore.KeptStory kept = new AyuStore.KeptStory();
                kept.dialogId = dialogId;
                kept.storyId = story.id;
                kept.date = story.date;
                kept.caption = story.caption;
                kept.keptAt = keptAt;
                kept.video = story.media != null && story.media.document != null;
                final File source = cachedFile(account, story);
                if (source != null && AyuConfig.saveMedia) {
                    // Flat, like every kept file, so the sweep, backup and "clear" see it.
                    final File target = new File(AyuMessagesController.attachmentsPath(),
                            "story_" + dialogId + "_" + story.id + "_" + source.getName());
                    if (AyuFiles.copyFile(source, target)) {
                        kept.mediaPath = target.getAbsolutePath();
                    }
                }
                AyuStore.get().insertStory(userId, kept);
            } catch (Throwable e) {
                FileLog.e(e);
            }
        });
    }

    private static File cachedFile(int account, TL_stories.StoryItem story) {
        if (story.attachPath != null && new File(story.attachPath).isFile()) {
            return new File(story.attachPath);
        }
        if (story.media == null) {
            return null;
        }
        final FileLoader loader = FileLoader.getInstance(account);
        final org.telegram.tgnet.TLObject attach;
        if (story.media.document != null) {
            attach = story.media.document;
        } else if (story.media.photo != null) {
            final TLRPC.PhotoSize size = FileLoader.getClosestPhotoSizeWithSize(story.media.photo.sizes, Integer.MAX_VALUE);
            attach = size;
        } else {
            return null;
        }
        if (attach == null) {
            return null;
        }
        for (boolean cache : new boolean[]{true, false}) {
            final File f = loader.getPathToAttach(attach, cache);
            if (f != null && f.isFile() && f.length() > 0) {
                return f;
            }
        }
        return null;
    }
}
