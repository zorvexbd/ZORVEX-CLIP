package com.zorvex.zorvexclip.data.model;

import java.io.Serializable;
import java.util.Locale;

/**
 * Represents an audio/music track playable in the built-in Media3 ExoPlayer.
 */
public class MusicModel implements Serializable {

    private String id;
    private String title;
    private String author;
    private String coverUrl;
    private String audioUrl;
    private String localUri;
    private int durationSeconds;
    private boolean isLocal;
    private long addedAt;

    public MusicModel() {
        this.addedAt = System.currentTimeMillis();
    }

    public MusicModel(String id, String title, String author, String coverUrl,
                      String audioUrl, String localUri, int durationSeconds, boolean isLocal) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.coverUrl = coverUrl;
        this.audioUrl = audioUrl;
        this.localUri = localUri;
        this.durationSeconds = durationSeconds;
        this.isLocal = isLocal;
        this.addedAt = System.currentTimeMillis();
    }

    public String getId() {
        return id != null ? id : String.valueOf(addedAt);
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return (title != null && !title.trim().isEmpty()) ? title.trim() : "Audio Track";
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getAuthor() {
        return (author != null && !author.trim().isEmpty()) ? author.trim() : "Unknown Artist";
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public void setCoverUrl(String coverUrl) {
        this.coverUrl = coverUrl;
    }

    public String getAudioUrl() {
        return audioUrl;
    }

    public void setAudioUrl(String audioUrl) {
        this.audioUrl = audioUrl;
    }

    public String getLocalUri() {
        return localUri;
    }

    public void setLocalUri(String localUri) {
        this.localUri = localUri;
    }

    public String getPlayableUri() {
        if (localUri != null && !localUri.isEmpty()) {
            return localUri;
        }
        return audioUrl;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(int durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public boolean isLocal() {
        return isLocal && localUri != null && !localUri.isEmpty();
    }

    public void setLocal(boolean local) {
        isLocal = local;
    }

    public long getAddedAt() {
        return addedAt;
    }

    public void setAddedAt(long addedAt) {
        this.addedAt = addedAt;
    }

    public String getFormattedDuration() {
        if (durationSeconds <= 0) {
            return "--:--";
        }
        int mins = durationSeconds / 60;
        int secs = durationSeconds % 60;
        return String.format(Locale.US, "%d:%02d", mins, secs);
    }
}
