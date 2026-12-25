package com.zorvex.zorvexclip.ui.about;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.config.AppConfig;
import com.zorvex.zorvexclip.data.model.SocialMediaModel;
import com.zorvex.zorvexclip.databinding.ActivitySocialMediaBinding;
import com.zorvex.zorvexclip.utils.ExternalLinkManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Dedicated screen displaying official ZORVEX CLIP website, GitHub, Telegram,
 * and email support cards with safe external intent handling.
 */
public class SocialMediaActivity extends AppCompatActivity {

    private ActivitySocialMediaBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        binding = ActivitySocialMediaBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        configureDarkSystemBars();
        applyWindowInsets();
        setupToolbar();
        setupSocialCards();
    }

    private void configureDarkSystemBars() {
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(false);
            controller.setAppearanceLightNavigationBars(false);
        }
    }

    private void applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootSocialMedia, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.rootSocialMedia.setPadding(
                    systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    private void setupToolbar() {
        binding.btnSocialBack.setOnClickListener(v -> finish());
    }

    private void setupSocialCards() {
        List<SocialMediaModel> items = new ArrayList<>();
        items.add(new SocialMediaModel(
                SocialMediaModel.PLATFORM_WEBSITE,
                getString(R.string.connect_website),
                getString(R.string.social_desc_website),
                AppConfig.WEBSITE_URL,
                R.drawable.ic_globe,
                ExternalLinkManager.isConfiguredUrl(AppConfig.WEBSITE_URL)
        ));
        items.add(new SocialMediaModel(
                SocialMediaModel.PLATFORM_GITHUB,
                getString(R.string.connect_github),
                getString(R.string.social_desc_github),
                AppConfig.GITHUB_URL,
                R.drawable.ic_github,
                ExternalLinkManager.isConfiguredUrl(AppConfig.GITHUB_URL)
        ));
        items.add(new SocialMediaModel(
                SocialMediaModel.PLATFORM_TELEGRAM,
                getString(R.string.connect_telegram),
                getString(R.string.social_desc_telegram),
                AppConfig.TELEGRAM_URL,
                R.drawable.ic_telegram,
                ExternalLinkManager.isConfiguredUrl(AppConfig.TELEGRAM_URL)
        ));
        items.add(new SocialMediaModel(
                SocialMediaModel.PLATFORM_EMAIL,
                getString(R.string.connect_email),
                getString(R.string.social_desc_email),
                AppConfig.SUPPORT_EMAIL,
                R.drawable.ic_email,
                ExternalLinkManager.isConfiguredEmail(AppConfig.SUPPORT_EMAIL)
        ));

        SocialMediaAdapter adapter = new SocialMediaAdapter(this::handleSocialClick);
        adapter.submitList(items);
        binding.rvSocialMedia.setLayoutManager(new LinearLayoutManager(this));
        binding.rvSocialMedia.setAdapter(adapter);
    }

    private void handleSocialClick(SocialMediaModel item) {
        String type = item.getPlatformType();
        if (SocialMediaModel.PLATFORM_WEBSITE.equals(type)) {
            ExternalLinkManager.openWebsite(this, AppConfig.WEBSITE_URL);
        } else if (SocialMediaModel.PLATFORM_GITHUB.equals(type)) {
            ExternalLinkManager.openGitHub(this, AppConfig.GITHUB_URL);
        } else if (SocialMediaModel.PLATFORM_TELEGRAM.equals(type)) {
            ExternalLinkManager.openTelegram(this, AppConfig.TELEGRAM_URL);
        } else if (SocialMediaModel.PLATFORM_EMAIL.equals(type)) {
            ExternalLinkManager.openEmail(
                    this, AppConfig.SUPPORT_EMAIL, getString(R.string.email_support_subject));
        }
    }
}
