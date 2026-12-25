package com.zorvex.zorvexclip.data.repository;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.zorvex.zorvexclip.data.api.ApiClient;
import com.zorvex.zorvexclip.data.api.TikTokApi;
import com.zorvex.zorvexclip.data.api.TikTokApiResponse;
import com.zorvex.zorvexclip.data.model.DownloadItem;
import com.zorvex.zorvexclip.data.model.LinkHistoryItem;
import com.zorvex.zorvexclip.data.model.MusicModel;
import com.zorvex.zorvexclip.data.model.VideoModel;
import com.zorvex.zorvexclip.downloader.ImageDownloader;
import com.zorvex.zorvexclip.downloader.MediaDownloadWorker;
import com.zorvex.zorvexclip.downloader.MusicDownloader;
import com.zorvex.zorvexclip.downloader.VideoDownloader;
import com.zorvex.zorvexclip.utils.LanguageManager;
import com.zorvex.zorvexclip.utils.StorageUtils;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Central MVVM repository handling TikTok API fetching, download queue,
 * local persistence of downloads and music library, and WorkManager background tasks.
 */
public class TikTokRepository {

    public interface FetchCallback {
        void onSuccess(VideoModel video);
        void onError(String message);
    }

    private static final String PREFS_STORAGE = "zorvex_clip_storage";
    private static final String KEY_DOWNLOADS = "saved_downloads_json";
    private static final String KEY_MUSIC = "saved_music_json";
    private static final String KEY_HISTORY = "recent_videos_json";
    private static final String KEY_LINK_HISTORY = "saved_link_history_json";

    private static final Pattern URL_PATTERN = Pattern.compile("(https?://\\S+)");

    private static volatile TikTokRepository instance;

    private final Context appContext;
    private final TikTokApi api;
    private final Gson gson;
    private final SharedPreferences prefs;
    private final Handler mainHandler;

    private final VideoDownloader videoDownloader;
    private final ImageDownloader imageDownloader;
    private final MusicDownloader musicDownloader;

    private final MutableLiveData<List<DownloadItem>> downloadsLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<MusicModel>> musicLibraryLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<VideoModel>> recentVideosLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<LinkHistoryItem>> linkHistoryLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<DownloadItem> completedDownloadEventLiveData = new MutableLiveData<>(null);

    private final List<DownloadItem> downloadItems = new ArrayList<>();
    private final List<MusicModel> musicTracks = new ArrayList<>();
    private final List<VideoModel> recentVideos = new ArrayList<>();
    private final List<LinkHistoryItem> linkHistoryItems = new ArrayList<>();

    private TikTokRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.api = ApiClient.getTikTokApi();
        this.gson = ApiClient.getGson();
        this.prefs = appContext.getSharedPreferences(PREFS_STORAGE, Context.MODE_PRIVATE);
        this.mainHandler = new Handler(Looper.getMainLooper());

        this.videoDownloader = new VideoDownloader(appContext);
        this.imageDownloader = new ImageDownloader(appContext);
        this.musicDownloader = new MusicDownloader(appContext);

        loadPersistedData();
    }

    public static TikTokRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (TikTokRepository.class) {
                if (instance == null) {
                    instance = new TikTokRepository(context);
                }
            }
        }
        return instance;
    }

    public LiveData<List<DownloadItem>> getDownloads() {
        return downloadsLiveData;
    }

    public LiveData<DownloadItem> getCompletedDownloadEvent() {
        return completedDownloadEventLiveData;
    }

    public void clearCompletedDownloadEvent() {
        completedDownloadEventLiveData.setValue(null);
    }

    public LiveData<List<MusicModel>> getMusicLibrary() {
        return musicLibraryLiveData;
    }

    public LiveData<List<VideoModel>> getRecentVideos() {
        return recentVideosLiveData;
    }

    public LiveData<List<LinkHistoryItem>> getLinkHistory() {
        return linkHistoryLiveData;
    }

    public static String extractUrl(String rawInput) {
        if (rawInput == null) {
            return null;
        }
        Matcher matcher = URL_PATTERN.matcher(rawInput.trim());
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    public static boolean isValidTikTokUrl(String url) {
        if (url == null || url.isEmpty()) {
            return false;
        }
        String lower = url.toLowerCase();
        return (lower.startsWith("http://") || lower.startsWith("https://"))
                && (lower.contains("tiktok.com") || lower.contains("douyin.com"));
    }

    public void fetchVideo(String rawInput, FetchCallback callback) {
        String extracted = extractUrl(rawInput);
        if (extracted == null || !isValidTikTokUrl(extracted)) {
            mainHandler.post(() -> callback.onError("Please paste a valid TikTok link."));
            return;
        }

        int hdFlag = LanguageManager.isPreferHd(appContext) ? 1 : 0;
        api.fetchVideoInfo(extracted, hdFlag).enqueue(new Callback<TikTokApiResponse>() {
            @Override
            public void onResponse(@NonNull Call<TikTokApiResponse> call,
                                   @NonNull Response<TikTokApiResponse> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    callback.onError("Server error (" + response.code() + "). Try again.");
                    return;
                }
                TikTokApiResponse body = response.body();
                if (!body.isSuccess()) {
                    String msg = (body.getMessage() != null && !body.getMessage().isEmpty())
                            ? body.getMessage() : "Unable to fetch this TikTok link.";
                    callback.onError(msg);
                    return;
                }

                VideoModel video = body.getData();
                video.setSourceUrl(extracted);
                video.setFetchedAt(System.currentTimeMillis());

                addRecentVideo(video);
                addLinkHistory(video, extracted);
                addOrUpdateMusicTrack(video.toMusicModel());
                callback.onSuccess(video);
            }

            @Override
            public void onFailure(@NonNull Call<TikTokApiResponse> call, @NonNull Throwable t) {
                callback.onError("Network error: check your internet connection.");
            }
        });
    }

    public void downloadVideo(VideoModel video, boolean preferHd) {
        if (video == null) {
            return;
        }
        String url = video.getBestVideoUrl(preferHd);
        DownloadItem item = new DownloadItem();
        item.setId(UUID.randomUUID().toString());
        item.setTitle(video.getTitle());
        item.setAuthor(video.getAuthorDisplayName());
        item.setMediaType(DownloadItem.TYPE_VIDEO);
        item.setStatus(DownloadItem.STATUS_DOWNLOADING);
        item.setRemoteUrl(url);
        item.setThumbnailUrl(video.getCoverUrl());
        item.setMimeType("video/mp4");
        item.setProgress(0);

        addDownloadItem(item);

        videoDownloader.downloadVideo(url, video.getTitle(), new VideoDownloader.Callback() {
            @Override
            public void onProgress(int percent, long downloadedBytes, long totalBytes) {
                updateDownloadProgress(item.getId(), percent, downloadedBytes);
            }

            @Override
            public void onSuccess(Uri savedUri, long totalBytes) {
                completeDownload(item.getId(), savedUri.toString(), totalBytes);
            }

            @Override
            public void onError(String message) {
                failDownload(item.getId(), message);
            }
        });
    }

    public void downloadImages(VideoModel video) {
        if (video == null || !video.isSlideshow()) {
            return;
        }
        List<String> urls = video.getImages();
        DownloadItem item = new DownloadItem();
        item.setId(UUID.randomUUID().toString());
        item.setTitle(video.getTitle() + " (" + urls.size() + " photos)");
        item.setAuthor(video.getAuthorDisplayName());
        item.setMediaType(DownloadItem.TYPE_IMAGE);
        item.setStatus(DownloadItem.STATUS_DOWNLOADING);
        item.setRemoteUrl(urls.get(0));
        item.setThumbnailUrl(video.getCoverUrl() != null ? video.getCoverUrl() : urls.get(0));
        item.setMimeType("image/jpeg");
        item.setProgress(0);

        addDownloadItem(item);

        imageDownloader.downloadImages(urls, video.getTitle(), new ImageDownloader.Callback() {
            @Override
            public void onProgress(int percent, int completedCount, int totalCount) {
                updateDownloadProgress(item.getId(), percent, 0L);
            }

            @Override
            public void onSuccess(List<Uri> savedUris, long totalBytes) {
                completeDownload(item.getId(), savedUris.get(0).toString(), totalBytes);
            }

            @Override
            public void onError(String message) {
                failDownload(item.getId(), message);
            }
        });
    }

    public void downloadThumbnail(VideoModel video) {
        if (video == null) {
            return;
        }
        String thumbUrl = (video.getOriginCoverUrl() != null && !video.getOriginCoverUrl().isEmpty())
                ? video.getOriginCoverUrl()
                : video.getCoverUrl();
        downloadThumbnail(thumbUrl, video.getTitle(), video.getAuthorDisplayName());
    }

    public void downloadThumbnail(String thumbUrl, String title, String author) {
        if (thumbUrl == null || thumbUrl.trim().isEmpty()) {
            return;
        }
        String cleanTitle = (title != null && !title.trim().isEmpty()) ? title.trim() : "TikTok";
        DownloadItem item = new DownloadItem();
        item.setId(UUID.randomUUID().toString());
        item.setTitle(cleanTitle + " (Thumbnail)");
        item.setAuthor(author != null ? author : "");
        item.setMediaType(DownloadItem.TYPE_IMAGE);
        item.setStatus(DownloadItem.STATUS_DOWNLOADING);
        item.setRemoteUrl(thumbUrl.trim());
        item.setThumbnailUrl(thumbUrl.trim());
        item.setMimeType("image/jpeg");
        item.setProgress(0);

        addDownloadItem(item);

        imageDownloader.downloadImage(thumbUrl.trim(), cleanTitle + "_thumb", new ImageDownloader.Callback() {
            @Override
            public void onProgress(int percent, int completedCount, int totalCount) {
                updateDownloadProgress(item.getId(), percent, 0L);
            }

            @Override
            public void onSuccess(List<Uri> savedUris, long totalBytes) {
                completeDownload(item.getId(), savedUris.get(0).toString(), totalBytes);
            }

            @Override
            public void onError(String message) {
                failDownload(item.getId(), message);
            }
        });
    }

    public void downloadDirectVideo(String url, String title, String author, String thumbUrl) {
        if (url == null || url.trim().isEmpty()) {
            return;
        }
        DownloadItem item = new DownloadItem();
        item.setId(UUID.randomUUID().toString());
        item.setTitle(title != null && !title.trim().isEmpty() ? title.trim() : "ZORVEX Video");
        item.setAuthor(author != null ? author : "");
        item.setMediaType(DownloadItem.TYPE_VIDEO);
        item.setStatus(DownloadItem.STATUS_DOWNLOADING);
        item.setRemoteUrl(url.trim());
        item.setThumbnailUrl(thumbUrl);
        item.setMimeType("video/mp4");
        item.setProgress(0);

        addDownloadItem(item);

        videoDownloader.downloadVideo(url.trim(), item.getTitle(), new VideoDownloader.Callback() {
            @Override
            public void onProgress(int percent, long downloadedBytes, long totalBytes) {
                updateDownloadProgress(item.getId(), percent, downloadedBytes);
            }

            @Override
            public void onSuccess(Uri savedUri, long totalBytes) {
                completeDownload(item.getId(), savedUri.toString(), totalBytes);
            }

            @Override
            public void onError(String message) {
                failDownload(item.getId(), message);
            }
        });
    }

    public void downloadMusic(VideoModel video) {
        if (video == null) {
            return;
        }
        downloadMusic(video.toMusicModel());
    }

    public void downloadMusic(MusicModel track) {
        if (track == null || track.getAudioUrl() == null || track.getAudioUrl().isEmpty()) {
            return;
        }
        DownloadItem item = new DownloadItem();
        item.setId(UUID.randomUUID().toString());
        item.setTitle(track.getTitle());
        item.setAuthor(track.getAuthor());
        item.setMediaType(DownloadItem.TYPE_MUSIC);
        item.setStatus(DownloadItem.STATUS_DOWNLOADING);
        item.setRemoteUrl(track.getAudioUrl());
        item.setThumbnailUrl(track.getCoverUrl());
        item.setMimeType("audio/mpeg");
        item.setProgress(0);

        addDownloadItem(item);

        musicDownloader.downloadMusic(track.getAudioUrl(), track.getTitle(), new MusicDownloader.Callback() {
            @Override
            public void onProgress(int percent, long downloadedBytes, long totalBytes) {
                updateDownloadProgress(item.getId(), percent, downloadedBytes);
            }

            @Override
            public void onSuccess(Uri savedUri, long totalBytes) {
                completeDownload(item.getId(), savedUri.toString(), totalBytes);
                track.setLocalUri(savedUri.toString());
                track.setLocal(true);
                addOrUpdateMusicTrack(track);
            }

            @Override
            public void onError(String message) {
                failDownload(item.getId(), message);
            }
        });
    }

    public void enqueueBackgroundDownload(DownloadItem item) {
        if (item == null || item.getRemoteUrl() == null) {
            return;
        }
        Data input = new Data.Builder()
                .putString(MediaDownloadWorker.KEY_URL, item.getRemoteUrl())
                .putString(MediaDownloadWorker.KEY_TITLE, item.getTitle())
                .putString(MediaDownloadWorker.KEY_TYPE, item.getMediaType())
                .build();

        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        OneTimeWorkRequest workRequest = new OneTimeWorkRequest.Builder(MediaDownloadWorker.class)
                .setInputData(input)
                .setConstraints(constraints)
                .build();

        WorkManager.getInstance(appContext).enqueue(workRequest);
    }

    public void retryDownload(DownloadItem item) {
        if (item == null || item.getRemoteUrl() == null) {
            return;
        }
        updateDownloadStatus(item.getId(), DownloadItem.STATUS_DOWNLOADING, 0, null);
        if (DownloadItem.TYPE_MUSIC.equals(item.getMediaType())) {
            musicDownloader.downloadMusic(item.getRemoteUrl(), item.getTitle(), new MusicDownloader.Callback() {
                @Override
                public void onProgress(int percent, long downloadedBytes, long totalBytes) {
                    updateDownloadProgress(item.getId(), percent, downloadedBytes);
                }

                @Override
                public void onSuccess(Uri savedUri, long totalBytes) {
                    completeDownload(item.getId(), savedUri.toString(), totalBytes);
                }

                @Override
                public void onError(String message) {
                    failDownload(item.getId(), message);
                }
            });
        } else if (DownloadItem.TYPE_IMAGE.equals(item.getMediaType())) {
            imageDownloader.downloadImage(item.getRemoteUrl(), item.getTitle(), new ImageDownloader.Callback() {
                @Override
                public void onProgress(int percent, int completedCount, int totalCount) {
                    updateDownloadProgress(item.getId(), percent, 0L);
                }

                @Override
                public void onSuccess(List<Uri> savedUris, long totalBytes) {
                    completeDownload(item.getId(), savedUris.get(0).toString(), totalBytes);
                }

                @Override
                public void onError(String message) {
                    failDownload(item.getId(), message);
                }
            });
        } else {
            videoDownloader.downloadVideo(item.getRemoteUrl(), item.getTitle(), new VideoDownloader.Callback() {
                @Override
                public void onProgress(int percent, long downloadedBytes, long totalBytes) {
                    updateDownloadProgress(item.getId(), percent, downloadedBytes);
                }

                @Override
                public void onSuccess(Uri savedUri, long totalBytes) {
                    completeDownload(item.getId(), savedUri.toString(), totalBytes);
                }

                @Override
                public void onError(String message) {
                    failDownload(item.getId(), message);
                }
            });
        }
    }

    public void deleteDownload(DownloadItem item) {
        if (item == null) {
            return;
        }
        if (item.getLocalUri() != null && !item.getLocalUri().isEmpty()) {
            StorageUtils.deleteSavedMedia(appContext, item.getLocalUri());
        }
        synchronized (downloadItems) {
            for (int i = 0; i < downloadItems.size(); i++) {
                if (downloadItems.get(i).getId().equals(item.getId())) {
                    downloadItems.remove(i);
                    break;
                }
            }
            emitDownloads();
        }
        saveDownloads();
    }

    public void clearCompletedDownloads() {
        synchronized (downloadItems) {
            downloadItems.removeIf(d -> DownloadItem.STATUS_COMPLETED.equals(d.getStatus()));
            emitDownloads();
        }
        saveDownloads();
    }

    public void removeMusicTrack(MusicModel track) {
        if (track == null) {
            return;
        }
        synchronized (musicTracks) {
            musicTracks.removeIf(t -> t.getId().equals(track.getId()));
            emitMusic();
        }
        saveMusic();
    }

    public void removeRecentVideo(VideoModel video) {
        if (video == null) {
            return;
        }
        synchronized (recentVideos) {
            recentVideos.removeIf(v -> v.getId().equals(video.getId()));
            emitRecentVideos();
        }
        saveRecentVideos();
    }

    private void addRecentVideo(VideoModel video) {
        synchronized (recentVideos) {
            recentVideos.removeIf(v -> v.getId().equals(video.getId()));
            recentVideos.add(0, video);
            if (recentVideos.size() > 20) {
                recentVideos.subList(20, recentVideos.size()).clear();
            }
            emitRecentVideos();
        }
        saveRecentVideos();
    }

    private void addLinkHistory(VideoModel video, String url) {
        if (url == null || url.trim().isEmpty()) {
            return;
        }
        boolean preferHd = LanguageManager.isPreferHd(appContext);
        LinkHistoryItem entry = new LinkHistoryItem(
                UUID.randomUUID().toString(),
                url.trim(),
                video.getTitle(),
                video.getAuthorHandle(),
                video.getCoverUrl(),
                video.isSlideshow() ? null : video.getBestVideoUrl(preferHd),
                video.isSlideshow(),
                System.currentTimeMillis()
        );
        synchronized (linkHistoryItems) {
            linkHistoryItems.removeIf(item -> item.getUrl().equalsIgnoreCase(entry.getUrl()));
            linkHistoryItems.add(0, entry);
            if (linkHistoryItems.size() > 30) {
                linkHistoryItems.subList(30, linkHistoryItems.size()).clear();
            }
            emitLinkHistory();
        }
        saveLinkHistory();
    }

    public void removeLinkHistoryItem(LinkHistoryItem item) {
        if (item == null) {
            return;
        }
        synchronized (linkHistoryItems) {
            linkHistoryItems.removeIf(h -> h.getId().equals(item.getId()));
            emitLinkHistory();
        }
        saveLinkHistory();
    }

    public void clearLinkHistory() {
        synchronized (linkHistoryItems) {
            linkHistoryItems.clear();
            emitLinkHistory();
        }
        saveLinkHistory();
    }

    private void addOrUpdateMusicTrack(MusicModel track) {
        if (track == null || track.getPlayableUri() == null || track.getPlayableUri().isEmpty()) {
            return;
        }
        synchronized (musicTracks) {
            for (int i = 0; i < musicTracks.size(); i++) {
                if (musicTracks.get(i).getId().equals(track.getId())) {
                    MusicModel existing = musicTracks.get(i);
                    if (track.isLocal()) {
                        existing.setLocalUri(track.getLocalUri());
                        existing.setLocal(true);
                    }
                    if (track.getAudioUrl() != null && !track.getAudioUrl().isEmpty()) {
                        existing.setAudioUrl(track.getAudioUrl());
                    }
                    musicTracks.remove(i);
                    musicTracks.add(0, existing);
                    emitMusic();
                    saveMusic();
                    return;
                }
            }
            musicTracks.add(0, track);
            emitMusic();
        }
        saveMusic();
    }

    private void addDownloadItem(DownloadItem item) {
        synchronized (downloadItems) {
            downloadItems.add(0, item);
            emitDownloads();
        }
        saveDownloads();
    }

    private void updateDownloadProgress(String id, int progress, long bytes) {
        synchronized (downloadItems) {
            for (DownloadItem item : downloadItems) {
                if (item.getId().equals(id)) {
                    item.setStatus(DownloadItem.STATUS_DOWNLOADING);
                    if (progress >= 0) {
                        item.setProgress(progress);
                    }
                    if (bytes > 0) {
                        item.setFileSizeBytes(bytes);
                    }
                    emitDownloads();
                    break;
                }
            }
        }
    }

    private void updateDownloadStatus(String id, String status, int progress, String error) {
        synchronized (downloadItems) {
            for (DownloadItem item : downloadItems) {
                if (item.getId().equals(id)) {
                    item.setStatus(status);
                    item.setProgress(progress);
                    item.setErrorMessage(error);
                    emitDownloads();
                    break;
                }
            }
        }
        saveDownloads();
    }

    private void completeDownload(String id, String uriString, long totalBytes) {
        DownloadItem completedCopy = null;
        synchronized (downloadItems) {
            for (DownloadItem item : downloadItems) {
                if (item.getId().equals(id)) {
                    item.setStatus(DownloadItem.STATUS_COMPLETED);
                    item.setProgress(100);
                    item.setLocalUri(uriString);
                    if (totalBytes > 0) {
                        item.setFileSizeBytes(totalBytes);
                    }
                    item.setErrorMessage(null);
                    completedCopy = item.copy();
                    emitDownloads();
                    break;
                }
            }
        }
        saveDownloads();
        if (completedCopy != null) {
            completedDownloadEventLiveData.postValue(completedCopy);
        }
    }

    private void failDownload(String id, String error) {
        updateDownloadStatus(id, DownloadItem.STATUS_FAILED, 0, error);
    }

    private void emitDownloads() {
        List<DownloadItem> snapshot = new ArrayList<>();
        for (DownloadItem item : downloadItems) {
            snapshot.add(item.copy());
        }
        downloadsLiveData.postValue(snapshot);
    }

    private void emitMusic() {
        musicLibraryLiveData.postValue(new ArrayList<>(musicTracks));
    }

    private void emitRecentVideos() {
        recentVideosLiveData.postValue(new ArrayList<>(recentVideos));
    }

    private void emitLinkHistory() {
        linkHistoryLiveData.postValue(new ArrayList<>(linkHistoryItems));
    }

    private void loadPersistedData() {
        try {
            String downloadsJson = prefs.getString(KEY_DOWNLOADS, null);
            if (downloadsJson != null) {
                Type type = new TypeToken<List<DownloadItem>>() {}.getType();
                List<DownloadItem> list = gson.fromJson(downloadsJson, type);
                if (list != null) {
                    for (DownloadItem d : list) {
                        if (DownloadItem.STATUS_DOWNLOADING.equals(d.getStatus())) {
                            d.setStatus(DownloadItem.STATUS_FAILED);
                            d.setErrorMessage("Interrupted");
                        }
                        downloadItems.add(d);
                    }
                }
            }
        } catch (Exception ignored) {
        }

        try {
            String musicJson = prefs.getString(KEY_MUSIC, null);
            if (musicJson != null) {
                Type type = new TypeToken<List<MusicModel>>() {}.getType();
                List<MusicModel> list = gson.fromJson(musicJson, type);
                if (list != null) {
                    musicTracks.addAll(list);
                }
            }
        } catch (Exception ignored) {
        }

        try {
            String historyJson = prefs.getString(KEY_HISTORY, null);
            if (historyJson != null) {
                Type type = new TypeToken<List<VideoModel>>() {}.getType();
                List<VideoModel> list = gson.fromJson(historyJson, type);
                if (list != null) {
                    recentVideos.addAll(list);
                }
            }
        } catch (Exception ignored) {
        }

        try {
            String linkHistoryJson = prefs.getString(KEY_LINK_HISTORY, null);
            if (linkHistoryJson != null) {
                Type type = new TypeToken<List<LinkHistoryItem>>() {}.getType();
                List<LinkHistoryItem> list = gson.fromJson(linkHistoryJson, type);
                if (list != null) {
                    linkHistoryItems.addAll(list);
                }
            }
        } catch (Exception ignored) {
        }

        emitDownloads();
        emitMusic();
        emitRecentVideos();
        emitLinkHistory();
    }

    private void saveDownloads() {
        synchronized (downloadItems) {
            prefs.edit().putString(KEY_DOWNLOADS, gson.toJson(downloadItems)).apply();
        }
    }

    private void saveMusic() {
        synchronized (musicTracks) {
            prefs.edit().putString(KEY_MUSIC, gson.toJson(musicTracks)).apply();
        }
    }

    private void saveRecentVideos() {
        synchronized (recentVideos) {
            prefs.edit().putString(KEY_HISTORY, gson.toJson(recentVideos)).apply();
        }
    }

    private void saveLinkHistory() {
        synchronized (linkHistoryItems) {
            prefs.edit().putString(KEY_LINK_HISTORY, gson.toJson(linkHistoryItems)).apply();
        }
    }
}
