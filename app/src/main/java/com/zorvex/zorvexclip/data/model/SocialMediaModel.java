package com.zorvex.zorvexclip.data.model;

import androidx.annotation.DrawableRes;

/**
 * Reusable model representing an official social media, website, or support link card.
 */
public class SocialMediaModel {

    public static final String PLATFORM_WEBSITE = "WEBSITE";
    public static final String PLATFORM_GITHUB = "GITHUB";
    public static final String PLATFORM_TELEGRAM = "TELEGRAM";
    public static final String PLATFORM_EMAIL = "EMAIL";

    private final String platformType;
    private final String name;
    private final String description;
    private final String targetValue;
    @DrawableRes
    private final int iconResId;
    private final boolean configured;

    public SocialMediaModel(String platformType, String name, String description,
                            String targetValue, @DrawableRes int iconResId, boolean configured) {
        this.platformType = platformType;
        this.name = name;
        this.description = description;
        this.targetValue = targetValue;
        this.iconResId = iconResId;
        this.configured = configured;
    }

    public String getPlatformType() {
        return platformType;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getTargetValue() {
        return targetValue;
    }

    @DrawableRes
    public int getIconResId() {
        return iconResId;
    }

    public boolean isConfigured() {
        return configured;
    }
}
