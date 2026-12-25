package com.zorvex.zorvexclip.utils;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.util.Patterns;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.config.AppConfig;

/**
 * Safely opens official websites, Telegram, GitHub, email support, and privacy policy links.
 * Handles placeholders, invalid URLs, and missing external applications gracefully.
 */
public final class ExternalLinkManager {

    private static final String CHROME_PACKAGE = "com.android.chrome";
    private static final String TELEGRAM_PACKAGE = "org.telegram.messenger";
    private static final String TELEGRAM_WEB_PACKAGE = "org.telegram.messenger.web";

    private ExternalLinkManager() {
    }

    public static boolean isConfiguredUrl(@Nullable String url) {
        if (AppConfig.isPlaceholder(url)) {
            return false;
        }
        String trimmed = url.trim();
        if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) {
            return false;
        }
        return Patterns.WEB_URL.matcher(trimmed).matches();
    }

    public static boolean isConfiguredEmail(@Nullable String email) {
        if (AppConfig.isPlaceholder(email)) {
            return false;
        }
        return Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches();
    }

    public static void openWebsite(@NonNull Context context, @Nullable String url) {
        if (!isConfiguredUrl(url)) {
            showToast(context, R.string.toast_link_not_configured);
            return;
        }
        Uri uri = Uri.parse(url.trim());
        // Prefer Chrome if installed, otherwise fall back to the device's default browser.
        if (isPackageInstalled(context, CHROME_PACKAGE)) {
            Intent chromeIntent = new Intent(Intent.ACTION_VIEW, uri);
            chromeIntent.setPackage(CHROME_PACKAGE);
            chromeIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (tryStartActivity(context, chromeIntent)) {
                return;
            }
        }
        Intent browserIntent = new Intent(Intent.ACTION_VIEW, uri);
        browserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (!tryStartActivity(context, browserIntent)) {
            showToast(context, R.string.toast_no_browser_app);
        }
    }

    public static void openTelegram(@NonNull Context context, @Nullable String url) {
        if (!isConfiguredUrl(url)) {
            showToast(context, R.string.toast_telegram_not_configured);
            return;
        }
        Uri uri = Uri.parse(url.trim());
        // Try Telegram native app first, then fall back to browser.
        String[] telegramPackages = new String[]{TELEGRAM_PACKAGE, TELEGRAM_WEB_PACKAGE};
        for (String pkg : telegramPackages) {
            if (isPackageInstalled(context, pkg)) {
                Intent tgIntent = new Intent(Intent.ACTION_VIEW, uri);
                tgIntent.setPackage(pkg);
                tgIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (tryStartActivity(context, tgIntent)) {
                    return;
                }
            }
        }
        Intent fallbackIntent = new Intent(Intent.ACTION_VIEW, uri);
        fallbackIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (!tryStartActivity(context, fallbackIntent)) {
            showToast(context, R.string.toast_no_browser_app);
        }
    }

    public static void openGitHub(@NonNull Context context, @Nullable String url) {
        if (!isConfiguredUrl(url)) {
            showToast(context, R.string.toast_link_not_configured);
            return;
        }
        Uri uri = Uri.parse(url.trim());
        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (!tryStartActivity(context, intent)) {
            showToast(context, R.string.toast_no_browser_app);
        }
    }

    public static void openEmail(@NonNull Context context, @Nullable String email, @Nullable String subject) {
        if (!isConfiguredEmail(email)) {
            showToast(context, R.string.toast_email_not_configured);
            return;
        }
        Uri mailUri = Uri.parse("mailto:" + email.trim());
        Intent emailIntent = new Intent(Intent.ACTION_SENDTO, mailUri);
        if (subject != null && !subject.trim().isEmpty()) {
            emailIntent.putExtra(Intent.EXTRA_SUBJECT, subject.trim());
        }
        emailIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (!tryStartActivity(context, emailIntent)) {
            showToast(context, R.string.toast_no_email_app);
        }
    }

    public static void openPrivacyPolicyUrl(@NonNull Context context) {
        if (!isConfiguredUrl(AppConfig.PRIVACY_POLICY_URL)) {
            showToast(context, R.string.toast_privacy_url_not_configured);
            return;
        }
        openWebsite(context, AppConfig.PRIVACY_POLICY_URL);
    }

    private static boolean isPackageInstalled(Context context, String packageName) {
        try {
            context.getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private static boolean tryStartActivity(Context context, Intent intent) {
        try {
            context.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    private static void showToast(Context context, int messageResId) {
        Toast.makeText(context, messageResId, Toast.LENGTH_SHORT).show();
    }
}
