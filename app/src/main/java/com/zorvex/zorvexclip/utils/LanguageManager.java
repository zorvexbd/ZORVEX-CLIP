package com.zorvex.zorvexclip.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

/**
 * Manages application language (English / Bengali) and theme/download preferences.
 */
public final class LanguageManager {

    public static final String LANG_ENGLISH = "en";
    public static final String LANG_BENGALI = "bn";

    public static final String THEME_DARK = "dark";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_SYSTEM = "system";

    private static final String PREFS_NAME = "zorvex_clip_prefs";
    private static final String KEY_LANGUAGE = "app_language";
    private static final String KEY_THEME_MODE = "app_theme_mode";
    private static final String KEY_PREFER_HD = "prefer_hd_video";

    private LanguageManager() {
    }

    private static SharedPreferences getPrefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static String getCurrentLanguage(Context context) {
        return getPrefs(context).getString(KEY_LANGUAGE, LANG_ENGLISH);
    }

    public static void setLanguage(Context context, String languageCode) {
        String safeCode = LANG_BENGALI.equals(languageCode) ? LANG_BENGALI : LANG_ENGLISH;
        getPrefs(context).edit().putString(KEY_LANGUAGE, safeCode).apply();
        LocaleListCompat locales = LocaleListCompat.forLanguageTags(safeCode);
        AppCompatDelegate.setApplicationLocales(locales);
    }

    public static void applySavedLanguage(Context context) {
        String code = getCurrentLanguage(context);
        LocaleListCompat current = AppCompatDelegate.getApplicationLocales();
        if (current.isEmpty() || !code.equals(current.toLanguageTags())) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code));
        }
    }

    public static String getThemeMode(Context context) {
        return getPrefs(context).getString(KEY_THEME_MODE, THEME_DARK);
    }

    public static void setThemeMode(Context context, String mode) {
        String safeMode = THEME_LIGHT.equals(mode) ? THEME_LIGHT
                : (THEME_SYSTEM.equals(mode) ? THEME_SYSTEM : THEME_DARK);
        getPrefs(context).edit().putString(KEY_THEME_MODE, safeMode).apply();
        applyThemeMode(safeMode);
    }

    public static void applySavedTheme(Context context) {
        applyThemeMode(getThemeMode(context));
    }

    private static void applyThemeMode(String mode) {
        switch (mode) {
            case THEME_LIGHT:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
            case THEME_SYSTEM:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                break;
            default:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
        }
    }

    public static boolean isPreferHd(Context context) {
        return getPrefs(context).getBoolean(KEY_PREFER_HD, true);
    }

    public static void setPreferHd(Context context, boolean preferHd) {
        getPrefs(context).edit().putBoolean(KEY_PREFER_HD, preferHd).apply();
    }
}
