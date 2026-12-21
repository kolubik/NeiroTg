package com.radolyn.ayugram.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;

import com.radolyn.ayugram.database.AyuStore;
import com.radolyn.ayugram.database.DeletedMessage;
import com.radolyn.ayugram.database.DeletedMessageFull;
import com.radolyn.ayugram.messages.AyuMessagesController;
import com.radolyn.ayugram.utils.AyuBackup;
import com.radolyn.ayugram.utils.AyuPresencePlan;
import com.radolyn.ayugram.utils.NeiroApiKeys;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.telegram.messenger.ApplicationLoader;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.util.List;

/**
 * The archive, its backup and the API keys on a real Android stack (Robolectric): SQLite,
 * preferences and files behave as on a phone, without one.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = android.app.Application.class, manifest = Config.NONE)
public class AyuAndroidTest {

    private static final long USER = 42;
    private Context context;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        ApplicationLoader.applicationContext = context;
        resetStore();
    }

    @After
    public void tearDown() throws Exception {
        resetStore();
    }

    /** A fresh store per test: the singleton would keep the previous test's database open. */
    private static void resetStore() throws Exception {
        final Field field = AyuStore.class.getDeclaredField("instance");
        field.setAccessible(true);
        final AyuStore old = (AyuStore) field.get(null);
        if (old != null) {
            old.close();
        }
        field.set(null, null);
    }

    private static DeletedMessage deleted(long dialogId, int messageId, String text, int caughtAt) {
        final DeletedMessage m = new DeletedMessage();
        m.userId = USER;
        m.dialogId = dialogId;
        m.peerId = dialogId;
        m.fromId = dialogId;
        m.messageId = messageId;
        m.date = caughtAt - 60;
        m.entityCreateDate = caughtAt;
        m.text = text;
        return m;
    }

    @Test
    public void keptMessagesComeBackAndExpire() {
        final AyuStore store = AyuStore.get();
        store.insertDeleted(deleted(7, 1, "old", 1_000));
        store.insertDeleted(deleted(7, 2, "new", 2_000_000_000));

        final List<DeletedMessageFull> all = store.getSaved(USER, 7, null, 10, 0);
        assertEquals(2, all.size());
        assertEquals("new", all.get(0).message.text);
        assertEquals(1, store.getSaved(USER, 7, "ol", 10, 0).size());

        store.deleteOlderThan(1_000_000);
        assertEquals(1, store.getSaved(USER, 7, null, 10, 0).size());
    }

    @Test
    public void ownPresenceIsKeptPerAccountWithGhostEntriesShared() {
        final AyuStore store = AyuStore.get();
        store.insertPresence(0, 100, AyuPresencePlan.GHOST_ON, 0);
        store.insertPresence(USER, 200, AyuPresencePlan.SERVER_ONLINE, 0);
        store.insertPresence(USER + 1, 300, AyuPresencePlan.SERVER_ONLINE, 0);

        final List<AyuPresencePlan.Entry> mine = store.getPresence(USER, 10);
        assertEquals(2, mine.size());
        assertEquals(AyuPresencePlan.SERVER_ONLINE, mine.get(0).kind);
        assertTrue(AyuPresencePlan.summary(mine).ghostOn);

        store.clearPresence(USER);
        assertTrue(store.getPresence(USER, 10).isEmpty());
        assertEquals(1, store.getPresence(USER + 1, 10).size());
    }

    @Test
    public void aVersionOneStoreUpgradesWithoutLosingRows() throws Exception {
        final File file = context.getDatabasePath("ayu_messages.db");
        file.getParentFile().mkdirs();
        file.delete();
        final String base = "userId INTEGER, dialogId INTEGER, groupedId INTEGER, peerId INTEGER, fromId INTEGER, topicId INTEGER, "
                + "messageId INTEGER, date INTEGER, flags INTEGER, editDate INTEGER, views INTEGER, "
                + "fwdFlags INTEGER, fwdFromId INTEGER, fwdName TEXT, fwdDate INTEGER, fwdPostAuthor TEXT, "
                + "replyFlags INTEGER, replyMessageId INTEGER, replyPeerId INTEGER, replyTopId INTEGER, replyForumTopic INTEGER, "
                + "entityCreateDate INTEGER, text TEXT, textEntities BLOB, mediaPath TEXT, hqThumbPath TEXT, "
                + "documentType INTEGER, documentSerialized BLOB, thumbsSerialized BLOB, documentAttributesSerialized BLOB, mimeType TEXT";
        try (SQLiteDatabase v1 = SQLiteDatabase.openOrCreateDatabase(file, null)) {
            v1.execSQL("CREATE TABLE deleted_message (fakeId INTEGER PRIMARY KEY AUTOINCREMENT, " + base + ")");
            v1.execSQL("CREATE TABLE edited_message (fakeId INTEGER PRIMARY KEY AUTOINCREMENT, " + base + ")");
            v1.execSQL("CREATE TABLE deleted_reaction (fakeReactionId INTEGER PRIMARY KEY AUTOINCREMENT, deletedMessageId INTEGER, "
                    + "emoticon TEXT, documentId INTEGER, isCustom INTEGER, count INTEGER, selfSelected INTEGER)");
            v1.execSQL("INSERT INTO deleted_message (userId, dialogId, messageId, entityCreateDate, text) VALUES (42, 9, 5, 10, 'kept')");
            v1.setVersion(1);
        }

        final AyuStore store = AyuStore.get();
        final List<DeletedMessageFull> rows = store.getSaved(USER, 9, null, 10, 0);
        assertEquals(1, rows.size());
        assertEquals("kept", rows.get(0).message.text);
        store.insertPresence(USER, 1, AyuPresencePlan.GHOST_OFF, 0); // the v3 table exists
        final DeletedMessage signed = deleted(9, 6, "post", 20);
        signed.postAuthor = "Editor";
        store.insertDeleted(signed); // the v2 column exists
        assertEquals("Editor", store.getSaved(USER, 9, "post", 10, 0).get(0).message.postAuthor);
    }

    @Test
    public void statisticsCountOthersAndLeaveTheAccountOut() {
        final AyuStore store = AyuStore.get();
        store.insertDeleted(deleted(7, 1, "a", 1_000));
        store.insertDeleted(deleted(7, 2, "b", 1_100));
        store.insertDeleted(deleted(8, 3, "c", 1_200));
        final DeletedMessage mine = deleted(7, 4, "mine", 1_300);
        mine.fromId = USER;
        store.insertDeleted(mine);
        final DeletedMessage anonymous = deleted(-100, 5, "post", 1_400);
        anonymous.fromId = 0;
        store.insertDeleted(anonymous);

        final List<long[]> top = store.topDeletedAuthors(USER, 0, 5);
        assertEquals(3, top.size());
        assertEquals(7, top.get(0)[0]);
        assertEquals(2, top.get(0)[1]);
        for (long[] row : top) {
            assertTrue("the account itself is not counted", row[0] != USER);
        }
        assertEquals(1, store.topDeletedAuthors(USER, 8, 5).size());
        assertEquals(2, store.deletedTimes(USER, 0, 1_250).size());
        assertEquals(1, store.deletedTimes(USER, 7, 1_250).size());
        assertEquals(5, store.totals(USER, 0)[0]);
        assertEquals(3, store.totals(USER, 7)[0]);
    }

    @Test
    public void deletedStoriesAreKeptOnceAndForgotten() {
        final AyuStore store = AyuStore.get();
        final AyuStore.KeptStory s = new AyuStore.KeptStory();
        s.dialogId = 7;
        s.storyId = 3;
        s.date = 500;
        s.caption = "sunset";
        s.video = true;
        s.keptAt = 600;
        s.mediaPath = "/x/story_7_3.mp4";
        store.insertStory(USER, s);
        store.insertStory(USER, s); // the same deletion twice is one story
        final List<AyuStore.KeptStory> kept = store.getStories(USER, 10);
        assertEquals(1, kept.size());
        assertEquals("sunset", kept.get(0).caption);
        assertTrue(kept.get(0).video);
        assertEquals(1, store.totals(USER, 0)[2]);
        assertTrue(store.mediaPaths().contains("/x/story_7_3.mp4"));
        assertEquals("/x/story_7_3.mp4", store.deleteStory(kept.get(0).id));
        assertTrue(store.getStories(USER, 10).isEmpty());
    }

    @Test
    public void aBackupRestoresRowsAndFiles() throws Exception {
        final File folder = AyuMessagesController.attachmentsPath();
        final File photo = new File(folder, "9_5_photo.jpg");
        try (FileOutputStream out = new FileOutputStream(photo)) {
            out.write(new byte[]{1, 2, 3});
        }
        final DeletedMessage m = deleted(9, 5, "with photo", 10);
        m.mediaPath = photo.getAbsolutePath();
        AyuStore.get().insertDeleted(m);

        final File zip = new File(context.getCacheDir(), "backup.zip");
        assertEquals(1, AyuBackup.write(context, Uri.fromFile(zip)));
        assertTrue(zip.length() > 0);

        // Everything gone, then back from the file.
        AyuStore.get().deleteEverything();
        assertTrue(photo.delete());
        assertTrue(AyuStore.get().getSaved(USER, 9, null, 10, 0).isEmpty());

        final AyuBackup.Restored restored = AyuBackup.restore(context, Uri.fromFile(zip));
        assertEquals(1, restored.files);
        final List<DeletedMessageFull> rows = AyuStore.get().getSaved(USER, 9, null, 10, 0);
        assertEquals(1, rows.size());
        assertTrue(new File(rows.get(0).message.mediaPath).isFile());
    }

    @Test
    public void notABackupIsRefusedAndChangesNothing() throws Exception {
        AyuStore.get().insertDeleted(deleted(9, 1, "stays", 10));
        final File junk = new File(context.getCacheDir(), "junk.zip");
        try (FileOutputStream out = new FileOutputStream(junk)) {
            out.write("not a zip".getBytes());
        }
        boolean failed = false;
        try {
            AyuBackup.restore(context, Uri.fromFile(junk));
        } catch (java.io.IOException e) {
            failed = true;
        }
        assertTrue(failed);
        assertEquals(1, AyuStore.get().getSaved(USER, 9, null, 10, 0).size());
    }

    @Test
    public void ownApiKeysWinOverNoneAndCanBeForgotten() {
        assertFalse(NeiroApiKeys.hasOwn());
        assertEquals(0, NeiroApiKeys.appId(0));
        NeiroApiKeys.saveOwn(1234567, "0123456789abcdef0123456789abcdef");
        assertTrue(NeiroApiKeys.hasOwn());
        assertEquals(1234567, NeiroApiKeys.appId(0));
        assertNotNull(NeiroApiKeys.appHash(""));
        NeiroApiKeys.clearOwn();
        assertEquals(555, NeiroApiKeys.appId(555));
    }
}
