package com.zorvex.zorvexclip.ui.about;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.style.UnderlineSpan;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.card.MaterialCardView;
import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.config.AppConfig;
import com.zorvex.zorvexclip.databinding.ActivityPrivacyPolicyBinding;
import com.zorvex.zorvexclip.utils.ExternalLinkManager;

/**
 * Dedicated Privacy Policy screen featuring a premium dark black UI, red section headings,
 * all 14 transparent policy sections aligned with the actual app implementation, and clickable links.
 */
public class PrivacyPolicyActivity extends AppCompatActivity {

    private ActivityPrivacyPolicyBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        binding = ActivityPrivacyPolicyBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        configureDarkSystemBars();
        applyWindowInsets();
        setupToolbar();
        populatePolicySections();
        setupLinks();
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
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootPrivacyPolicy, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.rootPrivacyPolicy.setPadding(
                    systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    private void setupToolbar() {
        binding.btnPrivacyBack.setOnClickListener(v -> finish());
        binding.tvPrivacyLastUpdated.setText(
                getString(R.string.privacy_last_updated, AppConfig.PRIVACY_LAST_UPDATED));
        binding.tvPrivacyCopyright.setText(AppConfig.COPYRIGHT_NOTICE);
    }

    private void populatePolicySections() {
        int[][] sectionResIds = new int[][]{
                {R.string.pp_s1_title, R.string.pp_s1_body},
                {R.string.pp_s2_title, R.string.pp_s2_body},
                {R.string.pp_s3_title, R.string.pp_s3_body},
                {R.string.pp_s4_title, R.string.pp_s4_body},
                {R.string.pp_s5_title, R.string.pp_s5_body},
                {R.string.pp_s6_title, R.string.pp_s6_body},
                {R.string.pp_s7_title, R.string.pp_s7_body},
                {R.string.pp_s8_title, R.string.pp_s8_body},
                {R.string.pp_s9_title, R.string.pp_s9_body},
                {R.string.pp_s10_title, R.string.pp_s10_body},
                {R.string.pp_s11_title, R.string.pp_s11_body},
                {R.string.pp_s12_title, R.string.pp_s12_body},
                {R.string.pp_s13_title, R.string.pp_s13_body},
                {R.string.pp_s14_title, R.string.pp_s14_body}
        };

        float density = getResources().getDisplayMetrics().density;
        int pad = Math.round(16f * density);
        int bottomGap = Math.round(12f * density);
        int strokePx = Math.max(1, Math.round(1f * density));

        int cardBg = ContextCompat.getColor(this, R.color.brand_card_dark);
        int strokeColor = ContextCompat.getColor(this, R.color.brand_card_stroke);
        int redHeading = ContextCompat.getColor(this, R.color.brand_red);
        int bodyColor = ContextCompat.getColor(this, R.color.brand_text_gray);

        binding.layoutPrivacySections.removeAllViews();

        for (int i = 0; i < sectionResIds.length; i++) {
            String heading = (i + 1) + ". " + getString(sectionResIds[i][0]);
            String body = getString(sectionResIds[i][1]);

            MaterialCardView card = new MaterialCardView(this);
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardParams.bottomMargin = bottomGap;
            card.setLayoutParams(cardParams);
            card.setCardBackgroundColor(cardBg);
            card.setStrokeColor(strokeColor);
            card.setStrokeWidth(strokePx);
            card.setRadius(16f * density);
            card.setCardElevation(0f);

            LinearLayout content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(pad, pad, pad, pad);

            TextView tvTitle = new TextView(this);
            tvTitle.setText(heading);
            tvTitle.setTextColor(redHeading);
            tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            tvTitle.setTypeface(null, Typeface.BOLD);

            TextView tvBody = new TextView(this);
            LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bodyParams.topMargin = Math.round(8f * density);
            tvBody.setLayoutParams(bodyParams);
            tvBody.setText(body);
            tvBody.setTextColor(bodyColor);
            tvBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            tvBody.setLineSpacing(Math.round(4f * density), 1.0f);

            content.addView(tvTitle);
            content.addView(tvBody);
            card.addView(content);
            binding.layoutPrivacySections.addView(card);
        }
    }

    private void setupLinks() {
        String linkLabel = ExternalLinkManager.isConfiguredUrl(AppConfig.PRIVACY_POLICY_URL)
                ? getString(R.string.privacy_open_online_link) + "\n" + AppConfig.PRIVACY_POLICY_URL
                : getString(R.string.privacy_open_online_link_pending);
        SpannableString underlined = new SpannableString(linkLabel);
        underlined.setSpan(new UnderlineSpan(), 0, linkLabel.length(), 0);
        binding.tvPrivacyOnlineLink.setText(underlined);
        binding.tvPrivacyOnlineLink.setOnClickListener(v ->
                ExternalLinkManager.openPrivacyPolicyUrl(this));

        binding.btnPrivacyWebsite.setOnClickListener(v ->
                ExternalLinkManager.openWebsite(this, AppConfig.WEBSITE_URL));

        binding.btnPrivacyEmail.setOnClickListener(v ->
                ExternalLinkManager.openEmail(
                        this, AppConfig.SUPPORT_EMAIL, getString(R.string.email_privacy_subject)));
    }
}
