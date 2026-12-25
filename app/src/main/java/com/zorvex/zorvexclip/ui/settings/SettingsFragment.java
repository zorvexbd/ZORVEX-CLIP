package com.zorvex.zorvexclip.ui.settings;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.zorvex.zorvexclip.BuildConfig;
import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.config.AppConfig;
import com.zorvex.zorvexclip.data.model.DownloadItem;
import com.zorvex.zorvexclip.data.repository.TikTokRepository;
import com.zorvex.zorvexclip.databinding.FragmentSettingsBinding;
import com.zorvex.zorvexclip.ui.about.AboutActivity;
import com.zorvex.zorvexclip.ui.about.PrivacyPolicyActivity;
import com.zorvex.zorvexclip.utils.ExternalLinkManager;
import com.zorvex.zorvexclip.utils.LanguageManager;
import com.zorvex.zorvexclip.utils.StorageUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Settings screen managing English/Bengali language toggle, theme appearance,
 * default HD preference, live storage usage breakdown, one-tap cache cleanup, and version info.
 */
public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;
    private TikTokRepository repository;
    private ExecutorService ioExecutor;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private List<DownloadItem> latestDownloads = new ArrayList<>();
    private boolean bindingInitialized = false;
    private long lastCacheBytes = 0L;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        repository = TikTokRepository.getInstance(requireContext());
        ioExecutor = Executors.newSingleThreadExecutor();

        populateCurrentValues();
        setupListeners();
        observeDownloads();
        bindingInitialized = true;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null && ioExecutor != null) {
            refreshStorageBreakdown();
        }
    }

    private void populateCurrentValues() {
        String lang = LanguageManager.getCurrentLanguage(requireContext());
        if (LanguageManager.LANG_BENGALI.equals(lang)) {
            binding.toggleLanguage.check(R.id.btn_lang_bn);
        } else {
            binding.toggleLanguage.check(R.id.btn_lang_en);
        }

        String theme = LanguageManager.getThemeMode(requireContext());
        if (LanguageManager.THEME_LIGHT.equals(theme)) {
            binding.toggleTheme.check(R.id.btn_theme_light);
        } else if (LanguageManager.THEME_SYSTEM.equals(theme)) {
            binding.toggleTheme.check(R.id.btn_theme_system);
        } else {
            binding.toggleTheme.check(R.id.btn_theme_dark);
        }

        binding.switchPreferHd.setChecked(LanguageManager.isPreferHd(requireContext()));
        binding.tvDownloadPath.setText(StorageUtils.getDownloadDisplayPath());
        binding.tvAppVersion.setText(getString(R.string.settings_version_desc, BuildConfig.VERSION_NAME));

        binding.tvConnectWebsiteSub.setText(AppConfig.WEBSITE_URL);
        binding.tvConnectGithubSub.setText(AppConfig.GITHUB_URL);
        binding.tvConnectTelegramSub.setText(
                ExternalLinkManager.isConfiguredUrl(AppConfig.TELEGRAM_URL)
                        ? AppConfig.TELEGRAM_URL
                        : getString(R.string.social_coming_soon));
        binding.tvConnectEmailSub.setText(
                ExternalLinkManager.isConfiguredEmail(AppConfig.SUPPORT_EMAIL)
                        ? AppConfig.SUPPORT_EMAIL
                        : getString(R.string.social_coming_soon));

        binding.tvStorageTotal.setText(StorageUtils.formatStorageMb(0L));
        binding.tvStorageVideoSize.setText(StorageUtils.formatStorageMb(0L));
        binding.tvStorageAudioSize.setText(StorageUtils.formatStorageMb(0L));
        binding.tvStorageImageSize.setText(StorageUtils.formatStorageMb(0L));
        binding.tvCacheSize.setText(StorageUtils.formatStorageMb(0L));
    }

    private void observeDownloads() {
        repository.getDownloads().observe(getViewLifecycleOwner(), items -> {
            latestDownloads = items != null ? new ArrayList<>(items) : new ArrayList<>();
            refreshStorageBreakdown();
        });
    }

    private void setupListeners() {
        binding.toggleLanguage.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!bindingInitialized || !isChecked) {
                return;
            }
            String desired = (checkedId == R.id.btn_lang_bn)
                    ? LanguageManager.LANG_BENGALI
                    : LanguageManager.LANG_ENGLISH;
            if (!desired.equals(LanguageManager.getCurrentLanguage(requireContext()))) {
                LanguageManager.setLanguage(requireContext(), desired);
            }
        });

        binding.toggleTheme.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!bindingInitialized || !isChecked) {
                return;
            }
            String desired;
            if (checkedId == R.id.btn_theme_light) {
                desired = LanguageManager.THEME_LIGHT;
            } else if (checkedId == R.id.btn_theme_system) {
                desired = LanguageManager.THEME_SYSTEM;
            } else {
                desired = LanguageManager.THEME_DARK;
            }
            if (!desired.equals(LanguageManager.getThemeMode(requireContext()))) {
                LanguageManager.setThemeMode(requireContext(), desired);
            }
        });

        binding.switchPreferHd.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (bindingInitialized) {
                LanguageManager.setPreferHd(requireContext(), isChecked);
            }
        });

        binding.btnClearCache.setOnClickListener(v -> clearCacheAsync());

        // About & Connect items
        binding.rowConnectPrivacy.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), PrivacyPolicyActivity.class)));
        binding.rowConnectWebsite.setOnClickListener(v ->
                ExternalLinkManager.openWebsite(requireContext(), AppConfig.WEBSITE_URL));
        binding.rowConnectTelegram.setOnClickListener(v ->
                ExternalLinkManager.openTelegram(requireContext(), AppConfig.TELEGRAM_URL));
        binding.rowConnectEmail.setOnClickListener(v ->
                ExternalLinkManager.openEmail(
                        requireContext(),
                        AppConfig.SUPPORT_EMAIL,
                        getString(R.string.email_support_subject)));
        binding.rowConnectGithub.setOnClickListener(v ->
                ExternalLinkManager.openGitHub(requireContext(), AppConfig.GITHUB_URL));
        binding.rowConnectAbout.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AboutActivity.class)));
    }

    private void refreshStorageBreakdown() {
        if (binding == null || ioExecutor == null || ioExecutor.isShutdown()) {
            return;
        }
        Context appContext = requireContext().getApplicationContext();
        List<DownloadItem> snapshot = new ArrayList<>(latestDownloads);
        ioExecutor.execute(() -> {
            StorageUtils.StorageBreakdown breakdown =
                    StorageUtils.calculateStorageUsage(appContext, snapshot);
            mainHandler.post(() -> applyStorageBreakdown(breakdown));
        });
    }

    private void clearCacheAsync() {
        if (binding == null || ioExecutor == null || ioExecutor.isShutdown()) {
            return;
        }
        Context appContext = requireContext().getApplicationContext();
        long beforeBytes = lastCacheBytes;
        binding.btnClearCache.setEnabled(false);

        ioExecutor.execute(() -> {
            long measuredBefore = beforeBytes > 0L ? beforeBytes : StorageUtils.getCacheSizeBytes(appContext);
            StorageUtils.clearAppCache(appContext);
            List<DownloadItem> snapshot = new ArrayList<>(latestDownloads);
            StorageUtils.StorageBreakdown updated =
                    StorageUtils.calculateStorageUsage(appContext, snapshot);
            long freed = Math.max(0L, measuredBefore - updated.cacheBytes);

            mainHandler.post(() -> {
                if (binding == null || !isAdded()) {
                    return;
                }
                binding.btnClearCache.setEnabled(true);
                applyStorageBreakdown(updated);
                String msg = freed > 0L
                        ? getString(R.string.toast_cache_freed, StorageUtils.formatStorageMb(freed))
                        : getString(R.string.toast_cache_cleared);
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void applyStorageBreakdown(StorageUtils.StorageBreakdown breakdown) {
        if (binding == null || !isAdded()) {
            return;
        }
        lastCacheBytes = breakdown.cacheBytes;

        binding.tvStorageTotal.setText(StorageUtils.formatStorageMb(breakdown.getTotalBytes()));
        binding.tvStorageSummary.setText(getString(
                R.string.settings_storage_summary,
                breakdown.getTotalFiles(),
                StorageUtils.formatStorageMb(breakdown.cacheBytes)
        ));

        binding.tvStorageVideoCount.setText(getString(R.string.storage_file_count, breakdown.videoCount));
        binding.tvStorageVideoSize.setText(StorageUtils.formatStorageMb(breakdown.videoBytes));

        binding.tvStorageAudioCount.setText(getString(R.string.storage_file_count, breakdown.audioCount));
        binding.tvStorageAudioSize.setText(StorageUtils.formatStorageMb(breakdown.audioBytes));

        binding.tvStorageImageCount.setText(getString(R.string.storage_file_count, breakdown.imageCount));
        binding.tvStorageImageSize.setText(StorageUtils.formatStorageMb(breakdown.imageBytes));

        binding.tvCacheSize.setText(StorageUtils.formatStorageMb(breakdown.cacheBytes));

        updateSegmentedBar(breakdown);
    }

    private void updateSegmentedBar(StorageUtils.StorageBreakdown breakdown) {
        long total = breakdown.getTotalBytes();
        if (total <= 0L) {
            setBarWeight(binding.barStorageVideo, 0f);
            setBarWeight(binding.barStorageAudio, 0f);
            setBarWeight(binding.barStorageImage, 0f);
            setBarWeight(binding.barStorageCache, 0f);
            setBarWeight(binding.barStorageEmpty, 100f);
            return;
        }
        float videoPct = (breakdown.videoBytes * 100f) / total;
        float audioPct = (breakdown.audioBytes * 100f) / total;
        float imagePct = (breakdown.imageBytes * 100f) / total;
        float cachePct = (breakdown.cacheBytes * 100f) / total;
        float used = videoPct + audioPct + imagePct + cachePct;
        float emptyPct = Math.max(0f, 100f - used);

        setBarWeight(binding.barStorageVideo, videoPct);
        setBarWeight(binding.barStorageAudio, audioPct);
        setBarWeight(binding.barStorageImage, imagePct);
        setBarWeight(binding.barStorageCache, cachePct);
        setBarWeight(binding.barStorageEmpty, emptyPct);
    }

    private void setBarWeight(View segment, float weight) {
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) segment.getLayoutParams();
        params.weight = Math.max(0f, weight);
        segment.setLayoutParams(params);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        bindingInitialized = false;
        mainHandler.removeCallbacksAndMessages(null);
        if (ioExecutor != null) {
            ioExecutor.shutdownNow();
            ioExecutor = null;
        }
        binding = null;
    }
}
