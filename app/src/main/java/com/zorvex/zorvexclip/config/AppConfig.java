package com.zorvex.zorvexclip.config;

/**
 * Centralized configuration for all official external URLs, contact email,
 * and brand identity constants. Update placeholders with verified official links.
 */
public final class AppConfig {

    public static final String APP_NAME = "ZORVEX CLIP";
    public static final String DEVELOPER_NAME = "ZORVEX";
    public static final String COPYRIGHT_NOTICE = "© 2026 ZORVEX. All Rights Reserved.";
    public static final String PRIVACY_LAST_UPDATED = "December 25, 2026";
    public static final String THIRD_PARTY_API_NAME = "TikWM";
    public static final String THIRD_PARTY_API_URL = "https://www.tikwm.com/";

    // Official External Links (single source of truth)
    public static final String WEBSITE_URL = "https://zorvex.free.nf/";
    public static final String GITHUB_URL = "https://github.com/zorvexbd";

    // Placeholders — replace with verified official addresses before release
    public static final String TELEGRAM_URL = "[INSERT_OFFICIAL_TELEGRAM_URL]";
    public static final String SUPPORT_EMAIL = "[INSERT_OFFICIAL_SUPPORT_EMAIL]";
    public static final String PRIVACY_POLICY_URL = "[INSERT_OFFICIAL_PRIVACY_POLICY_URL]";

    private AppConfig() {
    }

    public static boolean isPlaceholder(String value) {
        if (value == null) {
            return true;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty()
                || (trimmed.startsWith("[") && trimmed.endsWith("]"))
                || trimmed.contains("INSERT_OFFICIAL_");
    }
}
