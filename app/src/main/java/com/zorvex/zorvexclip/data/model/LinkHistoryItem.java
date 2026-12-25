package com.zorvex.zorvexclip.data.model;

import java.io.Serializable;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Persisted entry representing a previously fetched TikTok link in the user's link history.
 */
public class LinkHistoryItem implements Serializable {

    private String id;
    private String url;
    private String title;
    private String author;
    private String thumbnailUrl;
    private String videoUrl;
    private boolean isSlideshow;
    private long timestamp;

    public LinkHistoryItem() {
        this.timestamp = System.currentTimeMillis();
    }

    public LinkHistoryItem(String id, String url, String title, String author,
                           String thumbnailUrl, String videoUrl, boolean isSlideshow, long timestamp) {
        this.id = id;
        this.url = url;
        this.title = title;
        this.author = author;
        this.thumbnailUrl = thumbnailUrl;
        this.videoUrl = videoUrl;
        this.isSlideshow = isSlideshow;
        this.timestamp = timestamp;
    }

    public String getId() {
        return id != null ? id : String.valueOf(timestamp);
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUrl() {
        return url != null ? url : "";
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getTitle() {
        return (title != null && !title.trim().isEmpty()) ? title.trim() : getUrl();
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

    public String getThumbnailUrl() {
        return thumbnailUrl;
    }

    public void setThumbnailUrl(String thumbnailUrl) {
        this.thumbnailUrl = thumbnailUrl;
    }

    public String getVideoUrl() {
        return videoUrl;
    }

    public void setVideoUrl(String videoUrl) {
        this.videoUrl = videoUrl;
    }

    public boolean isSlideshow() {
        return isSlideshow;
    }

    public void setSlideshow(boolean slideshow) {
        isSlideshow = slideshow;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public String getFormattedTime() {
        long diffMs = System.currentTimeMillis() - timestamp;
        if (diffMs < 60_000L) {
            return "Just now";
        }
        long mins = diffMs / 60_000L;
        if (mins < 60L) {
            return mins + "m ago";
        }
        long hours = mins / 60L;
        if (hours < 24L) {
            return hours + "h ago";
        }
        SimpleDateFormat sdf = new SimpleDateFormat("MMM d", Locale.US);
        return sdf.format(new Date(timestamp));
    }
}
