package com.zorvex.zorvexclip.downloader;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.zorvex.zorvexclip.data.api.ApiClient;
import com.zorvex.zorvexclip.data.model.DownloadItem;
import com.zorvex.zorvexclip.utils.StorageUtils;

import java.io.IOException;
import java.io.InputStream;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Background Java WorkManager Worker for resilient media downloads.
 */
public class MediaDownloadWorker extends Worker {

    public static final String KEY_URL = "download_url";
    public static final String KEY_TITLE = "download_title";
    public static final String KEY_TYPE = "download_type";
    public static final String KEY_PROGRESS = "download_progress";
    public static final String KEY_OUTPUT_URI = "download_output_uri";
    public static final String KEY_OUTPUT_SIZE = "download_output_size";
    public static final String KEY_ERROR = "download_error";

    public MediaDownloadWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        String url = getInputData().getString(KEY_URL);
        String title = getInputData().getString(KEY_TITLE);
        String type = getInputData().getString(KEY_TYPE);

        if (url == null || url.trim().isEmpty()) {
            return Result.failure(new Data.Builder()
                    .putString(KEY_ERROR, "Missing download URL")
                    .build());
        }

        String mediaType = type != null ? type : DownloadItem.TYPE_VIDEO;
        String safeName = StorageUtils.sanitizeFilename(title, "zorvex_media");
        String ext;
        String mime;
        switch (mediaType) {
            case DownloadItem.TYPE_IMAGE:
                ext = ".jpg";
                mime = "image/jpeg";
                break;
            case DownloadItem.TYPE_MUSIC:
                ext = ".mp3";
                mime = "audio/mpeg";
                break;
            default:
                ext = ".mp4";
                mime = "video/mp4";
                break;
        }
        String fileName = safeName + "_" + System.currentTimeMillis() + ext;

        OkHttpClient client = ApiClient.getOkHttpClient();
        StorageUtils.MediaOutput output = null;

        try (Response response = client.newCall(new Request.Builder().url(url).build()).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                return Result.failure(new Data.Builder()
                        .putString(KEY_ERROR, "HTTP " + response.code())
                        .build());
            }

            ResponseBody body = response.body();
            long contentLength = body.contentLength();

            if (DownloadItem.TYPE_IMAGE.equals(mediaType)) {
                output = StorageUtils.createImageOutput(getApplicationContext(), fileName, mime);
            } else if (DownloadItem.TYPE_MUSIC.equals(mediaType)) {
                output = StorageUtils.createMusicOutput(getApplicationContext(), fileName, mime);
            } else {
                output = StorageUtils.createVideoOutput(getApplicationContext(), fileName, mime);
            }

            long totalRead = 0L;
            int lastPercent = -1;
            byte[] buffer = new byte[16 * 1024];

            try (InputStream in = body.byteStream()) {
                int read;
                while ((read = in.read(buffer)) != -1) {
                    if (isStopped()) {
                        StorageUtils.cleanupFailedOutput(getApplicationContext(), output);
                        return Result.failure();
                    }
                    output.outputStream.write(buffer, 0, read);
                    totalRead += read;
                    if (contentLength > 0) {
                        int percent = (int) ((totalRead * 100L) / contentLength);
                        if (percent != lastPercent && percent % 5 == 0) {
                            lastPercent = percent;
                            setProgressAsync(new Data.Builder()
                                    .putInt(KEY_PROGRESS, percent)
                                    .build());
                        }
                    }
                }
                output.outputStream.flush();
            } finally {
                output.outputStream.close();
            }

            StorageUtils.finalizeMediaOutput(getApplicationContext(), output);
            return Result.success(new Data.Builder()
                    .putString(KEY_OUTPUT_URI, output.uri.toString())
                    .putLong(KEY_OUTPUT_SIZE, totalRead)
                    .build());
        } catch (IOException e) {
            StorageUtils.cleanupFailedOutput(getApplicationContext(), output);
            return Result.failure(new Data.Builder()
                    .putString(KEY_ERROR, e.getMessage() != null ? e.getMessage() : "Download failed")
                    .build());
        }
    }
}
