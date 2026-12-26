package com.zorvex.zorvexclip;

import android.Manifest;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.bumptech.glide.Glide;
import com.zorvex.zorvexclip.data.model.DownloadItem;
import com.zorvex.zorvexclip.data.model.MusicModel;
import com.zorvex.zorvexclip.data.repository.TikTokRepository;
import com.zorvex.zorvexclip.databinding.ActivityMainBinding;
import com.zorvex.zorvexclip.databinding.DialogExitAppBinding;
import com.zorvex.zorvexclip.player.MusicPlayerManager;
import com.zorvex.zorvexclip.ui.home.HomeViewModel;
import com.zorvex.zorvexclip.ui.player.ImageViewerActivity;
import com.zorvex.zorvexclip.ui.player.VideoPlayerActivity;
import com.zorvex.zorvexclip.utils.LanguageManager;
import com.zorvex.zorvexclip.utils.StorageUtils;

import java.util.ArrayList;

/**
 * Main host Activity managing Edge-to-Edge WindowInsets, Navigation Component tabs,
 * persistent floating mini-player, share-link intents, and runtime notification permission.
 */
public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_OPEN_MUSIC_TAB = "extra_open_music_tab";

    private static final long SNACKBAR_DURATION_MS = 3800L;

    private ActivityMainBinding binding;
    private NavController navController;
    private MusicPlayerManager playerManager;
    private TikTokRepository repository;
    private HomeViewModel homeViewModel;
    private final Handler snackbarHandler = new Handler(Looper.getMainLooper());
    private final Runnable hideSnackbarRunnable = this::hideDownloadCompleteSnackbar;
    private Dialog exitDialog;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                // App works seamlessly whether notification permission is granted or denied.
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        playerManager = MusicPlayerManager.getInstance(this);
        repository = TikTokRepository.getInstance(this);
        homeViewModel = new ViewModelProvider(this).get(HomeViewModel.class);

        configureDarkSystemBars();
        applyWindowInsets();
        setupNavigation();
        setupBackPressDialog();
        setupMiniPlayer();
        setupDownloadCompleteObserver();
        requestNotificationPermissionIfNeeded();
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    private void configureDarkSystemBars() {
        LanguageManager.applySystemBars(this);
    }

    private void applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootMain, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.navHostFragment.setPadding(
                    systemBars.left, systemBars.top, systemBars.right, 0);
            binding.bottomNavigation.setPadding(
                    0, 0, 0, systemBars.bottom);
            return insets;
        });
    }

    private void setupNavigation() {
        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();
            NavigationUI.setupWithNavController(binding.bottomNavigation, navController);
            navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
                updateMiniPlayerVisibility(destination.getId());
            });
        }
    }

    private void setupBackPressDialog() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (navController != null
                        && navController.getCurrentDestination() != null
                        && navController.getCurrentDestination().getId() != R.id.navigation_home) {
                    openHomeTab();
                    return;
                }
                showExitConfirmationDialog();
            }
        });
    }

    private void showExitConfirmationDialog() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        if (exitDialog != null && exitDialog.isShowing()) {
            return;
        }

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        DialogExitAppBinding dialogBinding = DialogExitAppBinding.inflate(getLayoutInflater());
        dialog.setContentView(dialogBinding.getRoot());

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int maxWidth = Math.round(380f * getResources().getDisplayMetrics().density);
            int screenWidth = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
            dialog.getWindow().setLayout(Math.min(screenWidth, maxWidth), ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        dialogBinding.btnExitCancel.setOnClickListener(v -> dialog.dismiss());
        dialogBinding.btnExitConfirm.setOnClickListener(v -> {
            dialog.dismiss();
            finish();
        });
        dialog.setOnDismissListener(d -> {
            if (exitDialog == dialog) {
                exitDialog = null;
            }
        });

        exitDialog = dialog;
        dialog.show();
    }

    private void setupMiniPlayer() {
        binding.miniPlayerCard.setOnClickListener(v -> openMusicTab());
        binding.miniPlayerCard.setOnSwipeDismissListener(() -> playerManager.stopAndClear());
        ViewCompat.addAccessibilityAction(
                binding.miniPlayerCard,
                getString(R.string.mini_player_dismiss),
                (view, arguments) -> {
                    playerManager.stopAndClear();
                    return true;
                });
        binding.miniPlayerPlayPause.setOnClickListener(v -> playerManager.togglePlayPause());
        binding.miniPlayerNext.setOnClickListener(v -> playerManager.skipNext());

        playerManager.getCurrentTrack().observe(this, track -> {
            if (track != null) {
                binding.miniPlayerCard.resetPosition();
                binding.miniPlayerTitle.setText(track.getTitle());
                binding.miniPlayerArtist.setText(track.getAuthor());
                Glide.with(this)
                        .load(track.getCoverUrl())
                        .placeholder(R.drawable.img_music_vinyl)
                        .error(R.drawable.img_music_vinyl)
                        .centerCrop()
                        .into(binding.miniPlayerArt);
            }
            int currentDest = (navController != null && navController.getCurrentDestination() != null)
                    ? navController.getCurrentDestination().getId()
                    : R.id.navigation_home;
            updateMiniPlayerVisibility(currentDest);
        });

        playerManager.getIsPlaying().observe(this, playing -> {
            boolean isPlaying = Boolean.TRUE.equals(playing);
            binding.miniPlayerPlayPause.setImageResource(
                    isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
        });
    }

    private void updateMiniPlayerVisibility(int destinationId) {
        boolean hasTrack = playerManager.getCurrentTrack().getValue() != null;
        boolean onMusicTab = destinationId == R.id.navigation_music;
        if (hasTrack && !onMusicTab) {
            if (!binding.miniPlayerCard.isDismissing()) {
                binding.miniPlayerCard.resetPosition();
                binding.miniPlayerCard.setVisibility(View.VISIBLE);
            }
        } else {
            binding.miniPlayerCard.resetPosition();
            binding.miniPlayerCard.setVisibility(View.GONE);
        }
    }

    public void openMusicTab() {
        if (navController != null) {
            binding.bottomNavigation.setSelectedItemId(R.id.navigation_music);
        }
    }

    public void openHomeTab() {
        if (navController != null) {
            binding.bottomNavigation.setSelectedItemId(R.id.navigation_home);
        }
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null) {
            return;
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_MUSIC_TAB, false)) {
            openMusicTab();
            intent.removeExtra(EXTRA_OPEN_MUSIC_TAB);
            return;
        }
        if (Intent.ACTION_SEND.equals(intent.getAction())
                && "text/plain".equals(intent.getType())) {
            String sharedText = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (sharedText != null && !sharedText.trim().isEmpty()) {
                binding.bottomNavigation.setSelectedItemId(R.id.navigation_home);
                homeViewModel.setSharedUrl(sharedText);
            }
        }
    }

    private void setupDownloadCompleteObserver() {
        binding.floatingDownloadSnackbar.btnSnackbarDismiss.setOnClickListener(
                v -> hideDownloadCompleteSnackbar());

        repository.getCompletedDownloadEvent().observe(this, item -> {
            if (item != null) {
                showDownloadCompleteSnackbar(item);
                repository.clearCompletedDownloadEvent();
            }
        });
    }

    private void showDownloadCompleteSnackbar(DownloadItem item) {
        snackbarHandler.removeCallbacks(hideSnackbarRunnable);

        View card = binding.floatingDownloadSnackbar.cardFloatingSnackbar;
        View progressStrip = binding.floatingDownloadSnackbar.viewSnackbarProgress;

        card.animate().cancel();
        progressStrip.animate().cancel();

        binding.floatingDownloadSnackbar.tvSnackbarTitle.setText(R.string.snackbar_download_complete);

        String subtitle = item.getTitle();
        if (item.getFileSizeBytes() > 0L) {
            subtitle = getString(
                    R.string.snackbar_download_complete_meta,
                    item.getTitle(),
                    StorageUtils.formatFileSize(item.getFileSizeBytes())
            );
        }
        binding.floatingDownloadSnackbar.tvSnackbarSubtitle.setText(subtitle);

        boolean isImage = DownloadItem.TYPE_IMAGE.equals(item.getMediaType());
        binding.floatingDownloadSnackbar.btnSnackbarAction.setText(
                isImage ? R.string.action_view : R.string.action_play);
        binding.floatingDownloadSnackbar.btnSnackbarAction.setOnClickListener(v -> {
            hideDownloadCompleteSnackbar();
            openCompletedDownloadInApp(item);
        });

        card.setVisibility(View.VISIBLE);
        card.setAlpha(0f);
        card.setScaleX(0.92f);
        card.setScaleY(0.92f);
        float offsetY = 48f * getResources().getDisplayMetrics().density;
        card.setTranslationY(offsetY);

        card.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .setDuration(320L)
                .setInterpolator(new OvershootInterpolator(1.15f))
                .start();

        binding.floatingDownloadSnackbar.viewSnackbarCheckmark.playAnimation();

        // Subtle confirmation haptic tick
        try {
            int feedback = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? HapticFeedbackConstants.CONFIRM
                    : HapticFeedbackConstants.VIRTUAL_KEY;
            card.performHapticFeedback(feedback);
        } catch (Exception ignored) {
        }

        // Countdown bar smoothly shrinks from left pivot to zero
        progressStrip.post(() -> {
            progressStrip.setPivotX(0f);
            progressStrip.setScaleX(1f);
            progressStrip.animate()
                    .scaleX(0f)
                    .setDuration(SNACKBAR_DURATION_MS)
                    .start();
        });

        snackbarHandler.postDelayed(hideSnackbarRunnable, SNACKBAR_DURATION_MS);
    }

    private void hideDownloadCompleteSnackbar() {
        snackbarHandler.removeCallbacks(hideSnackbarRunnable);
        if (binding == null) {
            return;
        }
        View card = binding.floatingDownloadSnackbar.cardFloatingSnackbar;
        if (card.getVisibility() != View.VISIBLE) {
            return;
        }
        binding.floatingDownloadSnackbar.viewSnackbarProgress.animate().cancel();
        float offsetY = 36f * getResources().getDisplayMetrics().density;
        card.animate()
                .alpha(0f)
                .scaleX(0.94f)
                .scaleY(0.94f)
                .translationY(offsetY)
                .setDuration(220L)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    if (binding != null) {
                        card.setVisibility(View.GONE);
                        card.setTranslationY(0f);
                        card.setAlpha(1f);
                        card.setScaleX(1f);
                        card.setScaleY(1f);
                    }
                })
                .start();
    }

    private void openCompletedDownloadInApp(DownloadItem item) {
        if (item == null) {
            return;
        }
        String type = item.getMediaType();
        if (DownloadItem.TYPE_IMAGE.equals(type)) {
            ArrayList<DownloadItem> single = new ArrayList<>();
            single.add(item);
            startActivity(ImageViewerActivity.createIntent(this, single, 0));
        } else if (DownloadItem.TYPE_MUSIC.equals(type)) {
            boolean hasLocal = item.getLocalUri() != null && !item.getLocalUri().trim().isEmpty();
            MusicModel model = new MusicModel(
                    item.getId(),
                    item.getTitle(),
                    item.getAuthor(),
                    item.getThumbnailUrl(),
                    item.getRemoteUrl(),
                    hasLocal ? item.getLocalUri().trim() : null,
                    0,
                    hasLocal
            );
            playerManager.playTrack(model);
            openMusicTab();
        } else if (item.getLocalUri() != null && !item.getLocalUri().trim().isEmpty()) {
            startActivity(VideoPlayerActivity.createLocalIntent(this, item));
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }

    @Override
    protected void onDestroy() {
        snackbarHandler.removeCallbacks(hideSnackbarRunnable);
        if (exitDialog != null && exitDialog.isShowing()) {
            exitDialog.dismiss();
        }
        exitDialog = null;
        super.onDestroy();
    }
}
