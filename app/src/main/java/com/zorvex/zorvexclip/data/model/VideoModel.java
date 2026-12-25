package com.zorvex.zorvexclip.data.model;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.List;
import java.util.Locale;

/**
 * Represents a fetched TikTok video or photo slideshow item.
 */
public class VideoModel implements Serializable {

    @SerializedName("id")
    private String id;

    @SerializedName("region")
    private String region;

    @SerializedName("title")
    private String title;

    @SerializedName("cover")
    private String coverUrl;

    @SerializedName("origin_cover")
    private String originCoverUrl;

    @SerializedName("duration")
    private int durationSeconds;

    @SerializedName("play")
    private String playUrl;

    @SerializedName("hdplay")
    private String hdPlayUrl;

    @SerializedName("wmplay")
    private String watermarkPlayUrl;

    @SerializedName("size")
    private long sizeBytes;

    @SerializedName("hd_size")
    private long hdSizeBytes;

    @SerializedName("music")
    private String musicUrl;

    @SerializedName("music_info")
    private MusicInfo musicInfo;

    @SerializedName("play_count")
    private long playCount;

    @SerializedName("digg_count")
    private long likeCount;

    @SerializedName("comment_count")
    private long commentCount;

    @SerializedName("share_count")
    private long shareCount;

    @SerializedName("author")
    private Author author;

    @SerializedName("images")
    private List<String> images;

    private String sourceUrl;
    private long fetchedAt;

    public VideoModel() {
        this.fetchedAt = System.currentTimeMillis();
    }

    public String getId() {
        return id != null ? id : String.valueOf(fetchedAt);
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getTitle() {
        return (title != null && !title.trim().isEmpty()) ? title.trim() : "TikTok Clip";
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCoverUrl() {
        if (coverUrl != null && !coverUrl.isEmpty()) {
            return coverUrl;
        }
        return originCoverUrl;
    }

    public void setCoverUrl(String coverUrl) {
        this.coverUrl = coverUrl;
    }

    public String getOriginCoverUrl() {
        return originCoverUrl;
    }

    public void setOriginCoverUrl(String originCoverUrl) {
        this.originCoverUrl = originCoverUrl;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(int durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public String getPlayUrl() {
        return playUrl;
    }

    public void setPlayUrl(String playUrl) {
        this.playUrl = playUrl;
    }

    public String getHdPlayUrl() {
        return hdPlayUrl;
    }

    public void setHdPlayUrl(String hdPlayUrl) {
        this.hdPlayUrl = hdPlayUrl;
    }

    public String getWatermarkPlayUrl() {
        return watermarkPlayUrl;
    }

    public void setWatermarkPlayUrl(String watermarkPlayUrl) {
        this.watermarkPlayUrl = watermarkPlayUrl;
    }

    public String getBestVideoUrl(boolean preferHd) {
        if (preferHd && hdPlayUrl != null && !hdPlayUrl.isEmpty()) {
            return hdPlayUrl;
        }
        if (playUrl != null && !playUrl.isEmpty()) {
            return playUrl;
        }
        return watermarkPlayUrl;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public void setSizeBytes(long sizeBytes) {
        this.sizeBytes = sizeBytes;
    }

    public long getHdSizeBytes() {
        return hdSizeBytes;
    }

    public void setHdSizeBytes(long hdSizeBytes) {
        this.hdSizeBytes = hdSizeBytes;
    }

    public String getMusicUrl() {
        if (musicUrl != null && !musicUrl.isEmpty()) {
            return musicUrl;
        }
        if (musicInfo != null && musicInfo.play != null && !musicInfo.play.isEmpty()) {
            return musicInfo.play;
        }
        return null;
    }

    public void setMusicUrl(String musicUrl) {
        this.musicUrl = musicUrl;
    }

    public MusicInfo getMusicInfo() {
        return musicInfo;
    }

    public void setMusicInfo(MusicInfo musicInfo) {
        this.musicInfo = musicInfo;
    }

    public long getPlayCount() {
        return playCount;
    }

    public void setPlayCount(long playCount) {
        this.playCount = playCount;
    }

    public long getLikeCount() {
        return likeCount;
    }

    public void setLikeCount(long likeCount) {
        this.likeCount = likeCount;
    }

    public long getCommentCount() {
        return commentCount;
    }

    public void setCommentCount(long commentCount) {
        this.commentCount = commentCount;
    }

    public long getShareCount() {
        return shareCount;
    }

    public void setShareCount(long shareCount) {
        this.shareCount = shareCount;
    }

    public Author getAuthor() {
        return author;
    }

    public void setAuthor(Author author) {
        this.author = author;
    }

    public String getAuthorDisplayName() {
        if (author == null) {
            return "Creator";
        }
        if (author.nickname != null && !author.nickname.trim().isEmpty()) {
            return author.nickname.trim();
        }
        if (author.uniqueId != null && !author.uniqueId.trim().isEmpty()) {
            return "@" + author.uniqueId.trim();
        }
        return "Creator";
    }

    public String getAuthorHandle() {
        if (author != null && author.uniqueId != null && !author.uniqueId.trim().isEmpty()) {
            return "@" + author.uniqueId.trim();
        }
        return "@creator";
    }

    public String getAuthorAvatarUrl() {
        return author != null ? author.avatar : null;
    }

    public List<String> getImages() {
        return images;
    }

    public void setImages(List<String> images) {
        this.images = images;
    }

    public boolean isSlideshow() {
        return images != null && !images.isEmpty();
    }

    public boolean hasHdQuality() {
        return hdPlayUrl != null && !hdPlayUrl.isEmpty();
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public void setSourceUrl(String sourceUrl) {
        this.sourceUrl = sourceUrl;
    }

    public long getFetchedAt() {
        return fetchedAt;
    }

    public void setFetchedAt(long fetchedAt) {
        this.fetchedAt = fetchedAt;
    }

    public MusicModel toMusicModel() {
        String trackId = (musicInfo != null && musicInfo.id != null && !musicInfo.id.isEmpty())
                ? musicInfo.id : ("music_" + getId());
        String trackTitle = (musicInfo != null && musicInfo.title != null && !musicInfo.title.trim().isEmpty())
                ? musicInfo.title.trim() : getTitle();
        String trackAuthor = (musicInfo != null && musicInfo.author != null && !musicInfo.author.trim().isEmpty())
                ? musicInfo.author.trim() : getAuthorDisplayName();
        String trackCover = (musicInfo != null && musicInfo.cover != null && !musicInfo.cover.isEmpty())
                ? musicInfo.cover : getCoverUrl();
        int trackDuration = (musicInfo != null && musicInfo.duration > 0)
                ? musicInfo.duration : durationSeconds;

        MusicModel model = new MusicModel();
        model.setId(trackId);
        model.setTitle(trackTitle);
        model.setAuthor(trackAuthor);
        model.setCoverUrl(trackCover);
        model.setAudioUrl(getMusicUrl());
        model.setDurationSeconds(trackDuration);
        model.setLocal(false);
        model.setAddedAt(System.currentTimeMillis());
        return model;
    }

    public String getFormattedDuration() {
        int mins = durationSeconds / 60;
        int secs = durationSeconds % 60;
        return String.format(Locale.US, "%d:%02d", mins, secs);
    }

    public static String formatCompactCount(long value) {
        if (value >= 1_000_000L) {
            return String.format(Locale.US, "%.1fM", value / 1_000_000.0);
        }
        if (value >= 1_000L) {
            return String.format(Locale.US, "%.1fK", value / 1_000.0);
        }
        return String.valueOf(value);
    }

    public static class Author implements Serializable {
        @SerializedName("id")
        public String id;

        @SerializedName("unique_id")
        public String uniqueId;

        @SerializedName("nickname")
        public String nickname;

        @SerializedName("avatar")
        public String avatar;
    }

    public static class MusicInfo implements Serializable {
        @SerializedName("id")
        public String id;

        @SerializedName("title")
        public String title;

        @SerializedName("play")
        public String play;

        @SerializedName("cover")
        public String cover;

        @SerializedName("author")
        public String author;

        @SerializedName("duration")
        public int duration;
    }
}
