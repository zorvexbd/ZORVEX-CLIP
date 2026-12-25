package com.zorvex.zorvexclip.ui.about;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.zorvex.zorvexclip.BuildConfig;
import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.config.AppConfig;
import com.zorvex.zorvexclip.databinding.ActivityAboutBinding;
import com.zorvex.zorvexclip.utils.ExternalLinkManager;

/**
 * Professional About ZORVEX CLIP screen displaying brand identity, version, developer info,
 * official website, social media directory, privacy policy link, and copyright notice.
 */
public class AboutActivity extends AppCompatActivity {

    private ActivityAboutBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        binding = ActivityAboutBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        configureDarkSystemBars();
        applyWindowInsets();
        populateDetails();
        setupActions();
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
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootAbout, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.rootAbout.setPadding(
                    systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    private void populateDetails() {
        binding.tvAboutAppName.setText(AppConfig.APP_NAME);
        binding.tvAboutDeveloper.setText(AppConfig.DEVELOPER_NAME);
        binding.tvAboutVersionBadge.setText(getString(R.string.about_version_badge, BuildConfig.VERSION_NAME));
        binding.tvAboutVersionValue.setText(BuildConfig.VERSION_NAME);
        binding.tvAboutWebsiteUrl.setText(AppConfig.WEBSITE_URL);
        binding.tvAboutCopyright.setText(AppConfig.COPYRIGHT_NOTICE);
    }

    private void setupActions() {
        binding.btnAboutBack.setOnClickListener(v -> finish());
        binding.rowAboutWebsite.setOnClickListener(v ->
                ExternalLinkManager.openWebsite(this, AppConfig.WEBSITE_URL));
        binding.rowAboutSocial.setOnClickListener(v ->
                startActivity(new Intent(this, SocialMediaActivity.class)));
        binding.rowAboutPrivacy.setOnClickListener(v ->
                startActivity(new Intent(this, PrivacyPolicyActivity.class)));
    }
}
