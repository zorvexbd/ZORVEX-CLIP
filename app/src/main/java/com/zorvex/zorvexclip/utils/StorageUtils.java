package com.zorvex.zorvexclip.utils;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Locale;

/**
 * Scoped-storage compliant media file helpers (zero broad storage permissions needed).
 */
public final class StorageUtils {

    public static final String APP_FOLDER = "ZorvexClip";

    private StorageUtils() {
    }

    public static String sanitizeFilename(String raw, String fallback) {
        String base = (raw == null || raw.trim().isEmpty()) ? fallback : raw.trim();
        String cleaned = base.replaceAll("[^a-zA-Z0-9._\\-\\s]", "")
                .replaceAll("\\s+", "_");
        if (cleaned.length() > 48) {
            cleaned = cleaned.substring(0, 48);
        }
        if (cleaned.isEmpty()) {
            cleaned = fallback;
        }
        return cleaned;
    }

    public static MediaOutput createVideoOutput(Context context, String fileName, String mimeType)
            throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Video.Media.DISPLAY_NAME, fileName);
            values.put(MediaStore.Video.Media.MIME_TYPE, mimeType);
            values.put(MediaStore.Video.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_MOVIES + "/" + APP_FOLDER);
            values.put(MediaStore.Video.Media.IS_PENDING, 1);

            ContentResolver resolver = context.getContentResolver();
            Uri uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                throw new IOException("Unable to create video entry in MediaStore");
            }
            OutputStream stream = resolver.openOutputStream(uri);
            if (stream == null) {
                resolver.delete(uri, null, null);
                throw new IOException("Unable to open video output stream");
            }
            return new MediaOutput(uri, stream, null);
        } else {
            return createLegacyAppFileOutput(context, Environment.DIRECTORY_MOVIES, fileName);
        }
    }

    public static MediaOutput createImageOutput(Context context, String fileName, String mimeType)
            throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
            values.put(MediaStore.Images.Media.MIME_TYPE, mimeType);
            values.put(MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES + "/" + APP_FOLDER);
            values.put(MediaStore.Images.Media.IS_PENDING, 1);

            ContentResolver resolver = context.getContentResolver();
            Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                throw new IOException("Unable to create image entry in MediaStore");
            }
            OutputStream stream = resolver.openOutputStream(uri);
            if (stream == null) {
                resolver.delete(uri, null, null);
                throw new IOException("Unable to open image output stream");
            }
            return new MediaOutput(uri, stream, null);
        } else {
            return createLegacyAppFileOutput(context, Environment.DIRECTORY_PICTURES, fileName);
        }
    }

    public static MediaOutput createMusicOutput(Context context, String fileName, String mimeType)
            throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Audio.Media.DISPLAY_NAME, fileName);
            values.put(MediaStore.Audio.Media.MIME_TYPE, mimeType);
            values.put(MediaStore.Audio.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_MUSIC + "/" + APP_FOLDER);
            values.put(MediaStore.Audio.Media.IS_MUSIC, 1);
            values.put(MediaStore.Audio.Media.IS_PENDING, 1);

            ContentResolver resolver = context.getContentResolver();
            Uri uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                throw new IOException("Unable to create audio entry in MediaStore");
            }
            OutputStream stream = resolver.openOutputStream(uri);
            if (stream == null) {
                resolver.delete(uri, null, null);
                throw new IOException("Unable to open audio output stream");
            }
            return new MediaOutput(uri, stream, null);
        } else {
            return createLegacyAppFileOutput(context, Environment.DIRECTORY_MUSIC, fileName);
        }
    }

    private static MediaOutput createLegacyAppFileOutput(Context context, String envDir, String fileName)
            throws IOException {
        File base = context.getExternalFilesDir(envDir);
        if (base == null) {
            base = new File(context.getFilesDir(), envDir);
        }
        File dir = new File(base, APP_FOLDER);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Unable to create directory: " + dir.getAbsolutePath());
        }
        File outFile = new File(dir, fileName);
        Uri uri = Uri.fromFile(outFile);
        return new MediaOutput(uri, new FileOutputStream(outFile), outFile);
    }

    public static void finalizeMediaOutput(Context context, MediaOutput output) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && output.uri != null
                && ContentResolver.SCHEME_CONTENT.equals(output.uri.getScheme())) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.IS_PENDING, 0);
            context.getContentResolver().update(output.uri, values, null, null);
        }
    }

    public static void cleanupFailedOutput(Context context, MediaOutput output) {
        if (output == null) {
            return;
        }
        try {
            if (output.file != null && output.file.exists()) {
                //noinspection ResultOfMethodCallIgnored
                output.file.delete();
            } else if (output.uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.getContentResolver().delete(output.uri, null, null);
            }
        } catch (Exception ignored) {
        }
    }

    public static boolean deleteSavedMedia(Context context, String uriString) {
        if (uriString == null || uriString.isEmpty()) {
            return false;
        }
        try {
            Uri uri = Uri.parse(uriString);
            if (ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) {
                return context.getContentResolver().delete(uri, null, null) > 0;
            } else if (ContentResolver.SCHEME_FILE.equals(uri.getScheme()) && uri.getPath() != null) {
                File f = new File(uri.getPath());
                return f.exists() && f.delete();
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    public static Uri resolveShareableUri(Context context, String uriString) {
        if (uriString == null || uriString.isEmpty()) {
            return null;
        }
        Uri parsed = Uri.parse(uriString);
        if (ContentResolver.SCHEME_CONTENT.equals(parsed.getScheme())) {
            return parsed;
        }
        if (ContentResolver.SCHEME_FILE.equals(parsed.getScheme()) && parsed.getPath() != null) {
            File file = new File(parsed.getPath());
            if (file.exists()) {
                return FileProvider.getUriForFile(
                        context,
                        context.getPackageName() + ".fileprovider",
                        file
                );
            }
        }
        return parsed;
    }

    public static Intent buildShareIntent(Context context, String uriString, String mimeType, String title) {
        Uri shareUri = resolveShareableUri(context, uriString);
        if (shareUri == null) {
            return null;
        }
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType(mimeType != null ? mimeType : "*/*");
        intent.putExtra(Intent.EXTRA_STREAM, shareUri);
        intent.putExtra(Intent.EXTRA_SUBJECT, title);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return Intent.createChooser(intent, title);
    }

    public static Intent buildOpenIntent(Context context, String uriString, String mimeType) {
        Uri openUri = resolveShareableUri(context, uriString);
        if (openUri == null) {
            return null;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(openUri, mimeType != null ? mimeType : "*/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return intent;
    }

    public static String formatFileSize(long bytes) {
        if (bytes <= 0) {
            return "0 KB";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024) {
            return String.format(Locale.US, "%.0f KB", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024) {
            return String.format(Locale.US, "%.1f MB", mb);
        }
        return String.format(Locale.US, "%.2f GB", mb / 1024.0);
    }

    public static String formatStorageMb(long bytes) {
        if (bytes <= 0) {
            return "0.0 MB";
        }
        double mb = bytes / (1024.0 * 1024.0);
        if (mb < 0.1) {
            return String.format(Locale.US, "%.2f MB", mb);
        }
        if (mb < 1024.0) {
            return String.format(Locale.US, "%.1f MB", mb);
        }
        return String.format(Locale.US, "%.2f GB", mb / 1024.0);
    }

    public static long resolveMediaSizeBytes(Context context, String uriString) {
        if (uriString == null || uriString.trim().isEmpty()) {
            return -1L;
        }
        try {
            Uri uri = Uri.parse(uriString.trim());
            if (ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) {
                ContentResolver resolver = context.getContentResolver();
                try (android.database.Cursor cursor = resolver.query(
                        uri,
                        new String[]{android.provider.OpenableColumns.SIZE},
                        null, null, null)) {
                    if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) {
                        long size = cursor.getLong(0);
                        if (size >= 0L) {
                            return size;
                        }
                    }
                }
                try (android.content.res.AssetFileDescriptor afd = resolver.openAssetFileDescriptor(uri, "r")) {
                    if (afd != null && afd.getLength() >= 0L) {
                        return afd.getLength();
                    }
                }
            } else if (ContentResolver.SCHEME_FILE.equals(uri.getScheme()) && uri.getPath() != null) {
                File f = new File(uri.getPath());
                if (f.exists()) {
                    return f.length();
                }
            }
        } catch (Exception ignored) {
        }
        return -1L;
    }

    public static StorageBreakdown calculateStorageUsage(
            Context context,
            java.util.List<com.zorvex.zorvexclip.data.model.DownloadItem> items) {
        long videoBytes = 0L;
        long audioBytes = 0L;
        long imageBytes = 0L;
        int videoCount = 0;
        int audioCount = 0;
        int imageCount = 0;

        if (items != null) {
            for (com.zorvex.zorvexclip.data.model.DownloadItem item : items) {
                if (item == null || !com.zorvex.zorvexclip.data.model.DownloadItem.STATUS_COMPLETED.equals(item.getStatus())) {
                    continue;
                }
                long size = resolveMediaSizeBytes(context, item.getLocalUri());
                if (size < 0L) {
                    size = Math.max(0L, item.getFileSizeBytes());
                }
                String type = item.getMediaType();
                if (com.zorvex.zorvexclip.data.model.DownloadItem.TYPE_IMAGE.equals(type)) {
                    imageBytes += size;
                    imageCount++;
                } else if (com.zorvex.zorvexclip.data.model.DownloadItem.TYPE_MUSIC.equals(type)) {
                    audioBytes += size;
                    audioCount++;
                } else {
                    videoBytes += size;
                    videoCount++;
                }
            }
        }

        long cacheBytes = getCacheSizeBytes(context);
        return new StorageBreakdown(
                videoBytes, audioBytes, imageBytes, cacheBytes,
                videoCount, audioCount, imageCount
        );
    }

    public static long getCacheSizeBytes(Context context) {
        long total = getDirSize(context.getCacheDir());
        File extCache = context.getExternalCacheDir();
        if (extCache != null) {
            total += getDirSize(extCache);
        }
        return total;
    }

    public static void clearAppCache(Context context) {
        deleteDirContents(context.getCacheDir());
        File extCache = context.getExternalCacheDir();
        if (extCache != null) {
            deleteDirContents(extCache);
        }
    }

    public static class StorageBreakdown {
        public final long videoBytes;
        public final long audioBytes;
        public final long imageBytes;
        public final long cacheBytes;
        public final int videoCount;
        public final int audioCount;
        public final int imageCount;

        public StorageBreakdown(long videoBytes, long audioBytes, long imageBytes, long cacheBytes,
                                int videoCount, int audioCount, int imageCount) {
            this.videoBytes = videoBytes;
            this.audioBytes = audioBytes;
            this.imageBytes = imageBytes;
            this.cacheBytes = cacheBytes;
            this.videoCount = videoCount;
            this.audioCount = audioCount;
            this.imageCount = imageCount;
        }

        public long getDownloadsBytes() {
            return videoBytes + audioBytes + imageBytes;
        }

        public long getTotalBytes() {
            return getDownloadsBytes() + cacheBytes;
        }

        public int getTotalFiles() {
            return videoCount + audioCount + imageCount;
        }
    }

    private static long getDirSize(File dir) {
        if (dir == null || !dir.exists()) {
            return 0L;
        }
        long size = 0L;
        File[] children = dir.listFiles();
        if (children != null) {
            for (File child : children) {
                size += child.isDirectory() ? getDirSize(child) : child.length();
            }
        }
        return size;
    }

    private static void deleteDirContents(File dir) {
        if (dir == null || !dir.exists()) {
            return;
        }
        File[] children = dir.listFiles();
        if (children != null) {
            for (File child : children) {
                if (child.isDirectory()) {
                    deleteDirContents(child);
                }
                //noinspection ResultOfMethodCallIgnored
                child.delete();
            }
        }
    }

    public static String getDownloadDisplayPath() {
        return "Movies / Pictures / Music / " + APP_FOLDER;
    }

    public static class MediaOutput {
        public final Uri uri;
        public final OutputStream outputStream;
        public final File file;

        public MediaOutput(Uri uri, OutputStream outputStream, File file) {
            this.uri = uri;
            this.outputStream = outputStream;
            this.file = file;
        }
    }
}
