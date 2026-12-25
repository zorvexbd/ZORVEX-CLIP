package com.zorvex.zorvexclip.downloader;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.zorvex.zorvexclip.data.api.ApiClient;
import com.zorvex.zorvexclip.utils.StorageUtils;

import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Downloads audio/MP3 tracks asynchronously into Music/ZorvexClip for offline playback.
 */
public class MusicDownloader {

    public interface Callback {
        void onProgress(int percent, long downloadedBytes, long totalBytes);
        void onSuccess(Uri savedUri, long totalBytes);
        void onError(String message);
    }

    private final Context appContext;
    private final ExecutorService executor;
    private final Handler mainHandler;
    private final OkHttpClient httpClient;

    public MusicDownloader(Context context) {
        this.appContext = context.getApplicationContext();
        this.executor = Executors.newFixedThreadPool(2);
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.httpClient = ApiClient.getOkHttpClient();
    }

    public void downloadMusic(String url, String title, Callback callback) {
        if (url == null || url.trim().isEmpty()) {
            mainHandler.post(() -> callback.onError("No audio URL available for this clip"));
            return;
        }

        executor.execute(() -> {
            String safeName = StorageUtils.sanitizeFilename(title, "zorvex_audio");
            String fileName = safeName + "_" + System.currentTimeMillis() + ".mp3";
            StorageUtils.MediaOutput output = null;

            Request request = new Request.Builder()
                    .url(url)
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    mainHandler.post(() -> callback.onError("Server returned HTTP " + response.code()));
                    return;
                }
                ResponseBody body = response.body();
                if (body == null) {
                    mainHandler.post(() -> callback.onError("Empty audio response body"));
                    return;
                }

                long contentLength = body.contentLength();
                output = StorageUtils.createMusicOutput(appContext, fileName, "audio/mpeg");

                long totalRead = 0L;
                int lastPercent = -1;
                byte[] buffer = new byte[16 * 1024];

                try (InputStream in = body.byteStream()) {
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        output.outputStream.write(buffer, 0, read);
                        totalRead += read;

                        if (contentLength > 0) {
                            int percent = (int) ((totalRead * 100L) / contentLength);
                            if (percent != lastPercent) {
                                lastPercent = percent;
                                final long fRead = totalRead;
                                mainHandler.post(() -> callback.onProgress(percent, fRead, contentLength));
                            }
                        }
                    }
                    output.outputStream.flush();
                } finally {
                    output.outputStream.close();
                }

                StorageUtils.finalizeMediaOutput(appContext, output);
                final Uri savedUri = output.uri;
                final long finalBytes = totalRead;
                mainHandler.post(() -> callback.onSuccess(savedUri, finalBytes));
            } catch (IOException e) {
                StorageUtils.cleanupFailedOutput(appContext, output);
                mainHandler.post(() -> callback.onError(e.getMessage() != null ? e.getMessage() : "Audio download failed"));
            } catch (Exception e) {
                StorageUtils.cleanupFailedOutput(appContext, output);
                mainHandler.post(() -> callback.onError("Unexpected audio download error"));
            }
        });
    }

    public void shutdown() {
        executor.shutdown();
    }
}
