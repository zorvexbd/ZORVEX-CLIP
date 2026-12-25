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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Downloads videos asynchronously using Java ExecutorService, Handler, and HttpURLConnection.
 * Saves output via Android Scoped Storage (MediaStore on API 29+, app external Movies dir on API 24-28)
 * with progress callbacks, redirect handling, cancellation, and structured error handling.
 */
public class VideoDownloader {

    private static final int CONNECT_TIMEOUT_MS = 20_000;
    private static final int READ_TIMEOUT_MS = 45_000;
    private static final int MAX_REDIRECTS = 5;
    private static final int BUFFER_SIZE = 16 * 1024;
    private static final String USER_AGENT = "Mozilla/5.0 (Linux; Android 14) ZorvexClip/1.0";

    public interface Callback {
        void onProgress(int percent, long downloadedBytes, long totalBytes);
        void onSuccess(Uri savedUri, long totalBytes);
        void onError(String message);
    }

    /**
     * Handle returned for an active download task so callers can cancel it safely.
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

    public VideoDownloader(Context context) {
        this.appContext = context.getApplicationContext();
        this.executorService = Executors.newFixedThreadPool(2);
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    /**
     * Starts an asynchronous video download from the given URL and saves it to device storage.
     *
     * @param videoUrl Direct video stream URL (HTTP/HTTPS)
     * @param title    Friendly name used to build the output filename
     * @param callback Callback invoked on the main thread for progress, completion, or error
     * @return DownloadTask handle that can be used to cancel the download
     */
    public DownloadTask downloadVideo(String videoUrl, String title, Callback callback) {
        DownloadTask task = new DownloadTask();

        if (videoUrl == null || videoUrl.trim().isEmpty()) {
            postError(callback, "Missing video download URL.");
            return task;
        }

        String trimmedUrl = videoUrl.trim();
        if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
            postError(callback, "Invalid video URL scheme. Only HTTP/HTTPS links are supported.");
            return task;
        }

        Future<?> future = executorService.submit(() -> executeDownload(trimmedUrl, title, task, callback));
        task.attachFuture(future);
        return task;
    }

    private void executeDownload(String initialUrl, String title, DownloadTask task, Callback callback) {
        HttpURLConnection connection = null;
        InputStream inputStream = null;
        OutputStream outputStream = null;
        StorageUtils.MediaOutput mediaOutput = null;

        try {
            connection = openConnectionWithRedirects(initialUrl, task);
            if (task.isCancelled()) {
                postError(callback, "Download cancelled.");
                return;
            }

            int responseCode = connection.getResponseCode();
            if (responseCode < HttpURLConnection.HTTP_OK || responseCode >= HttpURLConnection.HTTP_MULT_CHOICE) {
                postError(callback, "Server returned HTTP " + responseCode + " (" + safeMessage(connection.getResponseMessage()) + ").");
                return;
            }

            long contentLength = getContentLength(connection);
            String contentType = connection.getContentType();
            String mimeType = (contentType != null && contentType.startsWith("video/"))
                    ? contentType.split(";")[0].trim()
                    : "video/mp4";

            String safeName = StorageUtils.sanitizeFilename(title, "zorvex_video");
            String fileName = safeName + "_" + System.currentTimeMillis() + ".mp4";

            mediaOutput = StorageUtils.createVideoOutput(appContext, fileName, mimeType);
            inputStream = new BufferedInputStream(connection.getInputStream(), BUFFER_SIZE);
            outputStream = new BufferedOutputStream(mediaOutput.outputStream, BUFFER_SIZE);

            byte[] buffer = new byte[BUFFER_SIZE];
            long totalBytesRead = 0L;
            int lastReportedPercent = -1;
            long lastUnknownReportBytes = 0L;
            int bytesRead;

            while ((bytesRead = inputStream.read(buffer)) != -1) {
                if (task.isCancelled()) {
                    closeQuietly(outputStream);
                    outputStream = null;
                    StorageUtils.cleanupFailedOutput(appContext, mediaOutput);
                    postError(callback, "Download cancelled.");
                    return;
                }

                outputStream.write(buffer, 0, bytesRead);
                totalBytesRead += bytesRead;

                if (contentLength > 0L) {
                    int percent = (int) Math.min(100L, (totalBytesRead * 100L) / contentLength);
                    if (percent != lastReportedPercent) {
                        lastReportedPercent = percent;
                        postProgress(callback, percent, totalBytesRead, contentLength);
                    }
                } else if (totalBytesRead - lastUnknownReportBytes >= 256 * 1024) {
                    lastUnknownReportBytes = totalBytesRead;
                    postProgress(callback, -1, totalBytesRead, -1L);
                }
            }

            outputStream.flush();
            closeQuietly(outputStream);
            outputStream = null;

            if (totalBytesRead == 0L) {
                StorageUtils.cleanupFailedOutput(appContext, mediaOutput);
                postError(callback, "Downloaded file was empty.");
                return;
            }

            StorageUtils.finalizeMediaOutput(appContext, mediaOutput);
            postProgress(callback, 100, totalBytesRead, contentLength > 0L ? contentLength : totalBytesRead);
            postSuccess(callback, mediaOutput.uri, totalBytesRead);

        } catch (MalformedURLException e) {
            cleanupOnFailure(mediaOutput, outputStream);
            postError(callback, "Malformed video URL.");
        } catch (UnknownHostException e) {
            cleanupOnFailure(mediaOutput, outputStream);
            postError(callback, "No internet connection or host could not be reached.");
        } catch (SocketTimeoutException e) {
            cleanupOnFailure(mediaOutput, outputStream);
            postError(callback, "Connection timed out while downloading video.");
        } catch (SecurityException e) {
            cleanupOnFailure(mediaOutput, outputStream);
            postError(callback, "Storage permission denied while saving video.");
        } catch (IOException e) {
            cleanupOnFailure(mediaOutput, outputStream);
            String msg = (e.getMessage() != null && !e.getMessage().isEmpty())
                    ? e.getMessage()
                    : "I/O error occurred while downloading video.";
            postError(callback, msg);
        } catch (Exception e) {
            cleanupOnFailure(mediaOutput, outputStream);
            postError(callback, "Unexpected error: " + safeMessage(e.getMessage()));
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
                throw new IOException("Download cancelled");
            }

            URL url = new URL(currentUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setInstanceFollowRedirects(false);
            conn.setDoInput(true);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setRequestProperty("Accept", "*/*");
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
            // Resolve relative redirects against the current URL
            URL resolved = new URL(url, location.trim());
            currentUrl = resolved.toString();
        }
        throw new IOException("Too many redirects while fetching video.");
    }

    private long getContentLength(HttpURLConnection connection) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
            long len = connection.getContentLengthLong();
            if (len > 0L) {
                return len;
            }
        }
        int legacyLen = connection.getContentLength();
        if (legacyLen > 0) {
            return legacyLen;
        }
        String header = connection.getHeaderField("Content-Length");
        if (header != null) {
            try {
                return Long.parseLong(header.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return -1L;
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

    private void postProgress(Callback callback, int percent, long downloadedBytes, long totalBytes) {
        if (callback == null) {
            return;
        }
        mainHandler.post(() -> callback.onProgress(percent, downloadedBytes, totalBytes));
    }

    private void postSuccess(Callback callback, Uri savedUri, long totalBytes) {
        if (callback == null) {
            return;
        }
        mainHandler.post(() -> callback.onSuccess(savedUri, totalBytes));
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
}
