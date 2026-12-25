package com.zorvex.zorvexclip.data.model;

import java.io.Serializable;

/**
 * Tracks a video, image, or music download entry persisted locally.
 */
public class DownloadItem implements Serializable {

    public static final String TYPE_VIDEO = "VIDEO";
    public static final String TYPE_IMAGE = "IMAGE";
    public static final String TYPE_MUSIC = "MUSIC";

    public static final String STATUS_QUEUED = "QUEUED";
    public static final String STATUS_DOWNLOADING = "DOWNLOADING";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_FAILED = "FAILED";

    private String id;
    private String title;
    private String author;
    private String mediaType;
    private String status;
    private int progress;
    private String remoteUrl;
    private String localUri;
    private String thumbnailUrl;
    private String mimeType;
    private long fileSizeBytes;
    private long createdAt;
    private String errorMessage;

    public DownloadItem() {
        this.createdAt = System.currentTimeMillis();
        this.status = STATUS_QUEUED;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return (title != null && !title.trim().isEmpty()) ? title : "ZORVEX Media";
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getAuthor() {
        return author != null ? author : "";
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getMediaType() {
        return mediaType != null ? mediaType : TYPE_VIDEO;
    }

    public void setMediaType(String mediaType) {
        this.mediaType = mediaType;
    }

    public String getStatus() {
        return status != null ? status : STATUS_QUEUED;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getProgress() {
        return progress;
    }

    public void setProgress(int progress) {
        this.progress = Math.max(0, Math.min(100, progress));
    }

    public String getRemoteUrl() {
        return remoteUrl;
    }

    public void setRemoteUrl(String remoteUrl) {
        this.remoteUrl = remoteUrl;
    }

    public String getLocalUri() {
        return localUri;
    }

    public void setLocalUri(String localUri) {
        this.localUri = localUri;
    }

    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    public void setThumbnailUrl(String thumbnailUrl) {
        this.thumbnailUrl = thumbnailUrl;
    }

    public String getMimeType() {
        if (mimeType != null && !mimeType.isEmpty()) {
            return mimeType;
        }
        switch (getMediaType()) {
            case TYPE_IMAGE:
                return "image/jpeg";
            case TYPE_MUSIC:
                return "audio/mpeg";
            default:
                return "video/mp4";
        }
    }

    public void setMimeType(String mimeType) {
        this.mimeType = mimeType;
    }

    public long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public void setFileSizeBytes(long fileSizeBytes) {
        this.fileSizeBytes = fileSizeBytes;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public DownloadItem copy() {
        DownloadItem item = new DownloadItem();
        item.id = this.id;
        item.title = this.title;
        item.author = this.author;
        item.mediaType = this.mediaType;
        item.status = this.status;
        item.progress = this.progress;
        item.remoteUrl = this.remoteUrl;
        item.localUri = this.localUri;
        item.thumbnailUrl = this.thumbnailUrl;
        item.mimeType = this.mimeType;
        item.fileSizeBytes = this.fileSizeBytes;
        item.createdAt = this.createdAt;
        item.errorMessage = this.errorMessage;
        return item;
    }
}
