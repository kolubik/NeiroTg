package com.radolyn.ayugram.utils;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Small file chores for AyuGram's export and backup: where files go, zipping, sharing. */
public final class AyuFiles {

    private AyuFiles() {
    }

    /**
     * Where exports are written: the app's own external files folder, which Telegram's file
     * provider can hand to other apps and which needs no storage permission.
     */
    public static File exportDir(Context context) {
        File dir = context.getExternalFilesDir("AyuExport");
        if (dir == null) {
            dir = new File(context.getFilesDir(), "cache/ayu_export");
        }
        if (!dir.exists()) {
            dir.mkdirs();
        }
        // Earlier exports are only ever shared once: keep the folder from growing.
        final File[] old = dir.listFiles();
        if (old != null) {
            final long weekAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000;
            for (File file : old) {
                if (file.isFile() && file.lastModified() < weekAgo) {
                    file.delete();
                }
            }
        }
        return dir;
    }

    public static void addToZip(ZipOutputStream out, File file, String entryName) throws IOException {
        final ZipEntry entry = new ZipEntry(entryName);
        entry.setTime(file.lastModified());
        out.putNextEntry(entry);
        try (InputStream in = new BufferedInputStream(new FileInputStream(file))) {
            copy(in, out);
        }
        out.closeEntry();
    }

    /** Copies a file; true when it all arrived. */
    public static boolean copyFile(File source, File target) {
        try (InputStream in = new BufferedInputStream(new FileInputStream(source));
             OutputStream out = new java.io.BufferedOutputStream(new java.io.FileOutputStream(target))) {
            copy(in, out);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public static long copy(InputStream in, OutputStream out) throws IOException {
        final byte[] buffer = new byte[64 * 1024];
        long total = 0;
        int n;
        while ((n = in.read(buffer)) > 0) {
            out.write(buffer, 0, n);
            total += n;
        }
        return total;
    }

    /**
     * Sends a kept message on through the system share sheet: its text, its file, or both.
     * NeiroTg itself is in that sheet, so this is also how a kept message is forwarded to a chat.
     */
    public static void shareMessage(Activity activity, String text, File file, String mime, boolean photo) {
        try {
            final Intent send = new Intent(Intent.ACTION_SEND);
            if (file != null) {
                final Uri uri = FileProvider.getUriForFile(activity,
                        ApplicationLoader.getApplicationId() + ".provider", file);
                send.setType(mime != null && !mime.isEmpty() ? mime : photo ? "image/jpeg" : "application/octet-stream");
                send.putExtra(Intent.EXTRA_STREAM, uri);
                send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } else {
                send.setType("text/plain");
            }
            if (text != null && !text.isEmpty()) {
                send.putExtra(Intent.EXTRA_TEXT, text);
            }
            activity.startActivity(Intent.createChooser(send, null));
        } catch (Exception e) {
            FileLog.e("AyuGram: share message", e);
        }
    }

    /** Offers a file to other apps: messengers, mail, the file manager, the drive. */
    public static void share(Activity activity, File file, String mime, String title) {
        try {
            final Uri uri = FileProvider.getUriForFile(activity,
                    ApplicationLoader.getApplicationId() + ".provider", file);
            final Intent send = new Intent(Intent.ACTION_SEND);
            send.setType(mime);
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(Intent.createChooser(send, title));
        } catch (Exception e) {
            FileLog.e("AyuGram: share", e);
        }
    }
}
