package com.zorvex.zorvexclip.downloader;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.zorvex.zorvexclip.utils.StorageUtils;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Downloads single images or TikTok photo slideshows asynchronously using
 * Java ExecutorService, Handler, and HttpURLConnection.
 * Saves output via Android Scoped Storage (MediaStore on API 29+, app external Pictures dir on API 24-28)
 * with redirect handling, cancellation, progress callbacks, and structured error handling.
 */
public class ImageDownloader {

    private static final int CONNECT_TIMEOUT_MS = 20_000;
    private static final int READ_TIMEOUT_MS = 35_000;
    private static final int MAX_REDIRECTS = 5;
    private static final int BUFFER_SIZE = 16 * 1024;
    private static final String USER_AGENT = "Mozilla/5.0 (Linux; Android 14) ZorvexClip/1.0";

    public interface Callback {
        void onProgress(int percent, int completedCount, int totalCount);
        void onSuccess(List<Uri> savedUris, long totalBytes);
        void onError(String message);
    }

    /**
     * Handle returned for an active slideshow download task so callers can cancel it safely.
     */
    public static class DownloadTask {
        private final AtomicBoolean cancelled = new AtomicBoolean(false);
        private volatile Future<?> future;

        void attachFuture(Future<?> future) {
            this.future = future;
            if (cancelled.get() && future != null) {
                future.cancel(true);
            }
        }

        public void cancel() {
            cancelled.set(true);
            Future<?> f = future;
            if (f != null) {
                f.cancel(true);
            }
        }

        public boolean isCancelled() {
            return cancelled.get() || Thread.currentThread().isInterrupted();
        }
    }

    private final Context appContext;
    private final ExecutorService executorService;
    private final Handler mainHandler;

    public ImageDownloader(Context context) {
        this.appContext = context.getApplicationContext();
        this.executorService = Executors.newFixedThreadPool(2);
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    /**
     * Downloads a single image URL and saves it to Pictures/ZorvexClip.
     */
    public DownloadTask downloadImage(String imageUrl, String title, Callback callback) {
        List<String> single = new ArrayList<>();
        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            single.add(imageUrl.trim());
        }
        return downloadImages(single, title, callback);
    }

    /**
     * Downloads a batch of TikTok slideshow image URLs asynchronously and saves them to device storage.
     *
     * @param imageUrls Ordered list of HTTP/HTTPS image URLs
     * @param title     Friendly base name used to generate output filenames
     * @param callback  Callback invoked on the main thread for progress, completion, or error
     * @return DownloadTask handle that can be used to cancel the batch download
     */
    public DownloadTask downloadImages(List<String> imageUrls, String title, Callback callback) {
        DownloadTask task = new DownloadTask();

        List<String> validUrls = new ArrayList<>();
        if (imageUrls != null) {
            for (String raw : imageUrls) {
                if (raw == null) {
                    continue;
                }
                String trimmed = raw.trim();
                if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                    validUrls.add(trimmed);
                }
            }
        }

        if (validUrls.isEmpty()) {
            postError(callback, "No valid HTTP/HTTPS image URLs available.");
            return task;
        }

        Future<?> future = executorService.submit(() -> executeBatchDownload(validUrls, title, task, callback));
        task.attachFuture(future);
        return task;
    }

    private void executeBatchDownload(List<String> urls, String title, DownloadTask task, Callback callback) {
        String safeBase = StorageUtils.sanitizeFilename(title, "zorvex_photo");
        List<Uri> savedUris = new ArrayList<>();
        long totalBytes = 0L;
        int totalCount = urls.size();
        int processedCount = 0;
        String lastError = null;

        for (int i = 0; i < totalCount; i++) {
            if (task.isCancelled()) {
                postError(callback, "Image download cancelled.");
                return;
            }

            String imageUrl = urls.get(i);
            DownloadResult result = downloadSingleImage(imageUrl, safeBase, i + 1, task);

            processedCount++;
            int percent = (int) Math.min(100L, (processedCount * 100L) / totalCount);

            if (result.success) {
                savedUris.add(result.savedUri);
                totalBytes += result.bytesWritten;
                postProgress(callback, percent, savedUris.size(), totalCount);
            } else {
                lastError = result.errorMessage;
                postProgress(callback, percent, savedUris.size(), totalCount);
            }
        }

        if (task.isCancelled()) {
            postError(callback, "Image download cancelled.");
            return;
        }

        if (savedUris.isEmpty()) {
            String message = (lastError != null && !lastError.isEmpty())
                    ? lastError
                    : "Could not download slideshow images.";
            postError(callback, message);
        } else {
            postProgress(callback, 100, savedUris.size(), totalCount);
            postSuccess(callback, savedUris, totalBytes);
        }
    }

    private DownloadResult downloadSingleImage(String initialUrl, String safeBase, int index, DownloadTask task) {
        HttpURLConnection connection = null;
        InputStream inputStream = null;
        OutputStream outputStream = null;
        StorageUtils.MediaOutput mediaOutput = null;

        try {
            connection = openConnectionWithRedirects(initialUrl, task);
            if (task.isCancelled()) {
                return DownloadResult.failure("Image download cancelled.");
            }

            int responseCode = connection.getResponseCode();
            if (responseCode < HttpURLConnection.HTTP_OK || responseCode >= HttpURLConnection.HTTP_MULT_CHOICE) {
                return DownloadResult.failure(
                        "Server returned HTTP " + responseCode + " (" + safeMessage(connection.getResponseMessage()) + ")."
                );
            }

            String mimeType = resolveImageMimeType(connection.getContentType(), initialUrl);
            String extension = extensionForMimeType(mimeType);
            String fileName = safeBase + "_" + index + "_" + System.currentTimeMillis() + extension;

            mediaOutput = StorageUtils.createImageOutput(appContext, fileName, mimeType);
            inputStream = new BufferedInputStream(connection.getInputStream(), BUFFER_SIZE);
            outputStream = new BufferedOutputStream(mediaOutput.outputStream, BUFFER_SIZE);

            byte[] buffer = new byte[BUFFER_SIZE];
            long bytesWritten = 0L;
            int bytesRead;

            while ((bytesRead = inputStream.read(buffer)) != -1) {
                if (task.isCancelled()) {
                    closeQuietly(outputStream);
                    outputStream = null;
                    StorageUtils.cleanupFailedOutput(appContext, mediaOutput);
                    return DownloadResult.failure("Image download cancelled.");
                }
                outputStream.write(buffer, 0, bytesRead);
                bytesWritten += bytesRead;
            }

            outputStream.flush();
            closeQuietly(outputStream);
            outputStream = null;

            if (bytesWritten == 0L) {
                StorageUtils.cleanupFailedOutput(appContext, mediaOutput);
                return DownloadResult.failure("Downloaded image file was empty.");
            }

            StorageUtils.finalizeMediaOutput(appContext, mediaOutput);
            return DownloadResult.success(mediaOutput.uri, bytesWritten);

        } catch (MalformedURLException e) {
            cleanupOnFailure(mediaOutput, outputStream);
            return DownloadResult.failure("Malformed image URL.");
        } catch (UnknownHostException e) {
            cleanupOnFailure(mediaOutput, outputStream);
            return DownloadResult.failure("No internet connection or host could not be reached.");
        } catch (SocketTimeoutException e) {
            cleanupOnFailure(mediaOutput, outputStream);
            return DownloadResult.failure("Connection timed out while downloading image.");
        } catch (SecurityException e) {
            cleanupOnFailure(mediaOutput, outputStream);
            return DownloadResult.failure("Storage permission denied while saving image.");
        } catch (IOException e) {
            cleanupOnFailure(mediaOutput, outputStream);
            String msg = (e.getMessage() != null && !e.getMessage().isEmpty())
                    ? e.getMessage()
                    : "I/O error occurred while downloading image.";
            return DownloadResult.failure(msg);
        } catch (Exception e) {
            cleanupOnFailure(mediaOutput, outputStream);
            return DownloadResult.failure("Unexpected error: " + safeMessage(e.getMessage()));
        } finally {
            closeQuietly(inputStream);
            closeQuietly(outputStream);
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private HttpURLConnection openConnectionWithRedirects(String targetUrl, DownloadTask task)
            throws IOException {
        String currentUrl = targetUrl;
        for (int attempt = 0; attempt <= MAX_REDIRECTS; attempt++) {
            if (task.isCancelled()) {
                throw new IOException("Image download cancelled");
            }

            URL url = new URL(currentUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setInstanceFollowRedirects(false);
            conn.setDoInput(true);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setRequestProperty("Accept", "image/*,*/*");
            conn.setRequestProperty("Connection", "close");
            conn.connect();

            int code = conn.getResponseCode();
            boolean isRedirect = code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307
                    || code == 308;

            if (!isRedirect) {
                return conn;
            }

            String location = conn.getHeaderField("Location");
            conn.disconnect();
            if (location == null || location.trim().isEmpty()) {
                throw new IOException("Redirect response missing Location header.");
            }
            currentUrl = new URL(url, location.trim()).toString();
        }
        throw new IOException("Too many redirects while fetching image.");
    }

    private String resolveImageMimeType(String contentTypeHeader, String url) {
        if (contentTypeHeader != null && !contentTypeHeader.trim().isEmpty()) {
            String baseType = contentTypeHeader.split(";")[0].trim().toLowerCase(Locale.US);
            if (baseType.startsWith("image/")) {
                return baseType;
            }
        }
        String lowerUrl = url.toLowerCase(Locale.US);
        if (lowerUrl.contains(".png")) {
            return "image/png";
        }
        if (lowerUrl.contains(".webp")) {
            return "image/webp";
        }
        return "image/jpeg";
    }

    private String extensionForMimeType(String mimeType) {
        if ("image/png".equals(mimeType)) {
            return ".png";
        }
        if ("image/webp".equals(mimeType)) {
            return ".webp";
        }
        return ".jpg";
    }

    private void cleanupOnFailure(StorageUtils.MediaOutput mediaOutput, OutputStream outputStream) {
        closeQuietly(outputStream);
        StorageUtils.cleanupFailedOutput(appContext, mediaOutput);
    }

    private void closeQuietly(InputStream stream) {
        if (stream != null) {
            try {
                stream.close();
            } catch (IOException ignored) {
            }
        }
    }

    private void closeQuietly(OutputStream stream) {
        if (stream != null) {
            try {
                stream.close();
            } catch (IOException ignored) {
            }
        }
    }

    private String safeMessage(String message) {
        return (message != null && !message.trim().isEmpty()) ? message.trim() : "Unknown error";
    }

    private void postProgress(Callback callback, int percent, int completedCount, int totalCount) {
        if (callback == null) {
            return;
        }
        mainHandler.post(() -> callback.onProgress(percent, completedCount, totalCount));
    }

    private void postSuccess(Callback callback, List<Uri> savedUris, long totalBytes) {
        if (callback == null) {
            return;
        }
        mainHandler.post(() -> callback.onSuccess(savedUris, totalBytes));
    }

    private void postError(Callback callback, String message) {
        if (callback == null) {
            return;
        }
        mainHandler.post(() -> callback.onError(message));
    }

    /**
     * Releases executor resources when the owning component is permanently torn down.
     */
    public void shutdown() {
        executorService.shutdownNow();
    }

    private static final class DownloadResult {
        final boolean success;
        final Uri savedUri;
        final long bytesWritten;
        final String errorMessage;

        private DownloadResult(boolean success, Uri savedUri, long bytesWritten, String errorMessage) {
            this.success = success;
            this.savedUri = savedUri;
            this.bytesWritten = bytesWritten;
            this.errorMessage = errorMessage;
        }

        static DownloadResult success(Uri uri, long bytesWritten) {
            return new DownloadResult(true, uri, bytesWritten, null);
        }

        static DownloadResult failure(String errorMessage) {
            return new DownloadResult(false, null, 0L, errorMessage);
        }
    }
}
