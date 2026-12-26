package com.zorvex.zorvexclip.ui.player;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.data.model.DownloadItem;
import com.zorvex.zorvexclip.databinding.ActivityImageViewerBinding;
import com.zorvex.zorvexclip.databinding.ItemViewerImageBinding;
import com.zorvex.zorvexclip.utils.StorageUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Full-screen in-app image gallery viewer for downloaded photos and thumbnails.
 * Supports left/right paging across all downloaded images, pinch/double-tap zoom,
 * tap-to-toggle overlay chrome, and sharing.
 */
public class ImageViewerActivity extends AppCompatActivity {

    public static final String EXTRA_IMAGE_ITEMS = "extra_image_items";
    public static final String EXTRA_START_INDEX = "extra_start_index";

    private ActivityImageViewerBinding binding;
    private LinearLayoutManager layoutManager;
    private PagerSnapHelper snapHelper;
    private final List<DownloadItem> imageItems = new ArrayList<>();
    private int currentIndex = 0;
    private boolean chromeVisible = true;

    public static Intent createIntent(Context context, ArrayList<DownloadItem> items, int startIndex) {
        Intent intent = new Intent(context, ImageViewerActivity.class);
        intent.putExtra(EXTRA_IMAGE_ITEMS, items);
        intent.putExtra(EXTRA_START_INDEX, Math.max(0, startIndex));
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        binding = ActivityImageViewerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        readExtras();
        if (imageItems.isEmpty()) {
            Toast.makeText(this, R.string.image_viewer_error, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        configureDarkSystemBars();
        applyWindowInsets();
        setupControls();
        setupPager();
        updateMetaForPosition(currentIndex);
    }

    @SuppressWarnings("unchecked")
    private void readExtras() {
        Intent intent = getIntent();
        if (intent == null) {
            return;
        }
        Object extra = intent.getSerializableExtra(EXTRA_IMAGE_ITEMS);
        if (extra instanceof ArrayList<?>) {
            for (Object obj : (ArrayList<?>) extra) {
                if (obj instanceof DownloadItem) {
                    imageItems.add((DownloadItem) obj);
                }
            }
        }
        int start = intent.getIntExtra(EXTRA_START_INDEX, 0);
        currentIndex = Math.max(0, Math.min(start, Math.max(0, imageItems.size() - 1)));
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
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootImageViewer, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.topBarImage.setPadding(
                    systemBars.left + 8,
                    systemBars.top + 8,
                    systemBars.right + 12,
                    10
            );
            binding.bottomBarImage.setPadding(
                    systemBars.left + 12,
                    8,
                    systemBars.right + 12,
                    systemBars.bottom + 8
            );
            return insets;
        });
    }

    private void setupControls() {
        binding.btnImageBack.setOnClickListener(v -> finish());

        binding.btnImageShare.setOnClickListener(v -> {
            if (currentIndex < 0 || currentIndex >= imageItems.size()) {
                return;
            }
            DownloadItem item = imageItems.get(currentIndex);
            Intent share = StorageUtils.buildShareIntent(
                    this, item.getLocalUri(), item.getMimeType(), item.getTitle());
            if (share != null) {
                startActivity(share);
            } else {
                Toast.makeText(this, R.string.image_viewer_error, Toast.LENGTH_SHORT).show();
            }
        });

        binding.btnImagePrev.setOnClickListener(v -> {
            if (currentIndex > 0) {
                binding.rvImagePager.smoothScrollToPosition(currentIndex - 1);
            }
        });

        binding.btnImageNext.setOnClickListener(v -> {
            if (currentIndex < imageItems.size() - 1) {
                binding.rvImagePager.smoothScrollToPosition(currentIndex + 1);
            }
        });
    }

    private void setupPager() {
        layoutManager = new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false);
        binding.rvImagePager.setLayoutManager(layoutManager);

        snapHelper = new PagerSnapHelper();
        snapHelper.attachToRecyclerView(binding.rvImagePager);

        ImagePagerAdapter adapter = new ImagePagerAdapter(imageItems, this::toggleChrome);
        binding.rvImagePager.setAdapter(adapter);
        binding.rvImagePager.scrollToPosition(currentIndex);

        binding.rvImagePager.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    syncCurrentIndex();
                }
            }

            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                syncCurrentIndex();
            }
        });
    }

    private void syncCurrentIndex() {
        View snapped = snapHelper.findSnapView(layoutManager);
        if (snapped == null) {
            return;
        }
        int pos = layoutManager.getPosition(snapped);
        if (pos != RecyclerView.NO_POSITION && pos != currentIndex) {
            currentIndex = pos;
            updateMetaForPosition(currentIndex);
        }
    }

    private void updateMetaForPosition(int position) {
        if (position < 0 || position >= imageItems.size()) {
            return;
        }
        DownloadItem item = imageItems.get(position);
        binding.tvImageTitle.setText(item.getTitle());

        int total = imageItems.size();
        String offlineLabel = getString(R.string.player_label_offline);
        String counter = getString(R.string.image_viewer_counter, position + 1, total);

        String subtitle = item.getAuthor().trim().isEmpty()
                ? offlineLabel
                : item.getAuthor().trim() + " • " + offlineLabel;
        binding.tvImageSubtitle.setText(subtitle);

        String meta = counter;
        if (item.getFileSizeBytes() > 0) {
            meta = counter + " • " + StorageUtils.formatFileSize(item.getFileSizeBytes());
        }
        binding.tvImageMeta.setText(meta);

        boolean hasMultiple = total > 1;
        binding.btnImagePrev.setVisibility(hasMultiple ? View.VISIBLE : View.INVISIBLE);
        binding.btnImageNext.setVisibility(hasMultiple ? View.VISIBLE : View.INVISIBLE);
        binding.btnImagePrev.setEnabled(position > 0);
        binding.btnImagePrev.setAlpha(position > 0 ? 1f : 0.35f);
        binding.btnImageNext.setEnabled(position < total - 1);
        binding.btnImageNext.setAlpha(position < total - 1 ? 1f : 0.35f);

        boolean canShare = item.getLocalUri() != null && !item.getLocalUri().isEmpty();
        binding.btnImageShare.setVisibility(canShare ? View.VISIBLE : View.GONE);
    }

    private void toggleChrome() {
        chromeVisible = !chromeVisible;
        float targetAlpha = chromeVisible ? 1f : 0f;
        binding.topBarImage.animate()
                .alpha(targetAlpha)
                .setDuration(180L)
                .withStartAction(() -> {
                    if (chromeVisible) {
                        binding.topBarImage.setVisibility(View.VISIBLE);
                    }
                })
                .withEndAction(() -> {
                    if (!chromeVisible) {
                        binding.topBarImage.setVisibility(View.GONE);
                    }
                })
                .start();
        binding.bottomBarImage.animate()
                .alpha(targetAlpha)
                .setDuration(180L)
                .withStartAction(() -> {
                    if (chromeVisible) {
                        binding.bottomBarImage.setVisibility(View.VISIBLE);
                    }
                })
                .withEndAction(() -> {
                    if (!chromeVisible) {
                        binding.bottomBarImage.setVisibility(View.GONE);
                    }
                })
                .start();
    }

    private static class ImagePagerAdapter extends RecyclerView.Adapter<ImagePagerAdapter.PhotoViewHolder> {

        private final List<DownloadItem> items;
        private final ZoomableImageView.OnTapListener tapListener;

        ImagePagerAdapter(List<DownloadItem> items, ZoomableImageView.OnTapListener tapListener) {
            this.items = items;
            this.tapListener = tapListener;
        }

        @NonNull
        @Override
        public PhotoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ItemViewerImageBinding itemBinding = ItemViewerImageBinding.inflate(
                    LayoutInflater.from(parent.getContext()),
                    parent,
                    false
            );
            return new PhotoViewHolder(itemBinding);
        }

        @Override
        public void onBindViewHolder(@NonNull PhotoViewHolder holder, int position) {
            holder.bind(items.get(position), tapListener);
        }

        @Override
        public void onViewRecycled(@NonNull PhotoViewHolder holder) {
            holder.binding.ivViewerPhoto.resetZoom();
            super.onViewRecycled(holder);
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class PhotoViewHolder extends RecyclerView.ViewHolder {
            final ItemViewerImageBinding binding;

            PhotoViewHolder(ItemViewerImageBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }

            void bind(DownloadItem item, ZoomableImageView.OnTapListener tapListener) {
                binding.ivViewerPhoto.resetZoom();
                binding.ivViewerPhoto.setOnTapListener(tapListener);
                binding.progressImageLoading.setVisibility(View.VISIBLE);
                binding.tvImageError.setVisibility(View.GONE);

                Object model = resolveImageSource(item);
                if (model == null) {
                    binding.progressImageLoading.setVisibility(View.GONE);
                    binding.tvImageError.setVisibility(View.VISIBLE);
                    return;
                }

                Glide.with(itemView.getContext())
                        .load(model)
                        .fitCenter()
                        .listener(new RequestListener<Drawable>() {
                            @Override
                            public boolean onLoadFailed(@Nullable GlideException e, Object m,
                                                        @NonNull Target<Drawable> target,
                                                        boolean isFirstResource) {
                                binding.progressImageLoading.setVisibility(View.GONE);
                                binding.tvImageError.setVisibility(View.VISIBLE);
                                return false;
                            }

                            @Override
                            public boolean onResourceReady(@NonNull Drawable resource, Object m,
                                                           Target<Drawable> target,
                                                           @NonNull DataSource dataSource,
                                                           boolean isFirstResource) {
                                binding.progressImageLoading.setVisibility(View.GONE);
                                binding.tvImageError.setVisibility(View.GONE);
                                return false;
                            }
                        })
                        .into(binding.ivViewerPhoto);
            }

            @Nullable
            private Object resolveImageSource(DownloadItem item) {
                if (item.getLocalUri() != null && !item.getLocalUri().trim().isEmpty()) {
                    return Uri.parse(item.getLocalUri().trim());
                }
                if (item.getThumbnailUrl() != null && !item.getThumbnailUrl().trim().isEmpty()) {
                    return item.getThumbnailUrl().trim();
                }
                if (item.getRemoteUrl() != null && !item.getRemoteUrl().trim().isEmpty()) {
                    return item.getRemoteUrl().trim();
                }
                return null;
            }
        }
    }
}
