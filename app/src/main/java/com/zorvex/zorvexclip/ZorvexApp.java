package com.zorvex.zorvexclip;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Build;

import com.zorvex.zorvexclip.utils.LanguageManager;

/**
 * Custom Application class initializing saved theme, language locale, and notification channels.
 */
public class ZorvexApp extends Application {

    public static final String CHANNEL_PLAYBACK = "zorvex_playback_channel";
    public static final String CHANNEL_DOWNLOADS = "zorvex_downloads_channel";

    @Override
    public void onCreate() {
        super.onCreate();
        LanguageManager.applySavedTheme(this);
        LanguageManager.applySavedLanguage(this);
        createNotificationChannels();
    }

    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager == null) {
                return;
            }

            NotificationChannel playbackChannel = new NotificationChannel(
                    CHANNEL_PLAYBACK,
                    getString(R.string.notification_channel_playback),
                    NotificationManager.IMPORTANCE_LOW
            );
            playbackChannel.setDescription(getString(R.string.notification_channel_playback_desc));
            manager.createNotificationChannel(playbackChannel);

            NotificationChannel downloadsChannel = new NotificationChannel(
                    CHANNEL_DOWNLOADS,
                    getString(R.string.notification_channel_downloads),
                    NotificationManager.IMPORTANCE_LOW
            );
            downloadsChannel.setDescription(getString(R.string.notification_channel_downloads_desc));
            manager.createNotificationChannel(downloadsChannel);
        }
    }
}
