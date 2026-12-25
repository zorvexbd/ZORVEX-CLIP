package com.zorvex.zorvexclip.ui.downloads;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.zorvex.zorvexclip.MainActivity;
import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.data.model.DownloadItem;
import com.zorvex.zorvexclip.data.model.MusicModel;
import com.zorvex.zorvexclip.databinding.FragmentDownloadsBinding;
import com.zorvex.zorvexclip.player.MusicPlayerManager;
import com.zorvex.zorvexclip.ui.player.ImageViewerActivity;
import com.zorvex.zorvexclip.ui.player.VideoPlayerActivity;
import com.zorvex.zorvexclip.utils.StorageUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Downloads screen showing active progress, completed files, type filters, and in-app playback/viewing.
 */
public class DownloadsFragment extends Fragment {

    private FragmentDownloadsBinding binding;
    private DownloadsViewModel viewModel;
    private DownloadAdapter adapter;
    private List<DownloadItem> latestAllItems = new ArrayList<>();
    private String activeFilter = DownloadsViewModel.FILTER_ALL;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDownloadsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(DownloadsViewModel.class);

        setupRecyclerView();
        setupFilters();
        observeData();
    }

    private void setupRecyclerView() {
        adapter = new DownloadAdapter(new DownloadAdapter.OnDownloadActionListener() {
            @Override
            public void onOpen(DownloadItem item) {
                openItemInApp(item);
            }

            @Override
            public void onShare(DownloadItem item) {
                Intent shareIntent = StorageUtils.buildShareIntent(
                        requireContext(), item.getLocalUri(), item.getMimeType(), item.getTitle());
                if (shareIntent != null) {
                    startActivity(shareIntent);
                }
            }

            @Override
            public void onRetry(DownloadItem item) {
                viewModel.retry(item);
                Toast.makeText(requireContext(), R.string.toast_download_started, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onDelete(DownloadItem item) {
                viewModel.delete(item);
                Toast.makeText(requireContext(), R.string.toast_deleted, Toast.LENGTH_SHORT).show();
            }
        });

        binding.rvDownloads.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvDownloads.setAdapter(adapter);
    }

    private void openItemInApp(DownloadItem item) {
        if (item == null) {
            return;
        }
        String mediaType = item.getMediaType();
        if (DownloadItem.TYPE_IMAGE.equals(mediaType)) {
            openImageInApp(item);
        } else if (DownloadItem.TYPE_MUSIC.equals(mediaType)) {
            playAudioInApp(item);
        } else {
            playVideoInApp(item);
        }
    }

    private void playVideoInApp(DownloadItem item) {
        if (item.getLocalUri() != null && !item.getLocalUri().trim().isEmpty()) {
            startActivity(VideoPlayerActivity.createLocalIntent(requireContext(), item));
            return;
        }
        if (item.getRemoteUrl() != null && !item.getRemoteUrl().trim().isEmpty()) {
            Intent intent = new Intent(requireContext(), VideoPlayerActivity.class);
            intent.putExtra(VideoPlayerActivity.EXTRA_VIDEO_URL, item.getRemoteUrl().trim());
            intent.putExtra(VideoPlayerActivity.EXTRA_VIDEO_TITLE, item.getTitle());
            intent.putExtra(VideoPlayerActivity.EXTRA_VIDEO_AUTHOR, item.getAuthor());
            intent.putExtra(VideoPlayerActivity.EXTRA_THUMB_URL, item.getThumbnailUrl());
            intent.putExtra(VideoPlayerActivity.EXTRA_IS_LOCAL, false);
            intent.putExtra(VideoPlayerActivity.EXTRA_MIME_TYPE, item.getMimeType());
            startActivity(intent);
            return;
        }
        Toast.makeText(requireContext(), R.string.toast_media_unavailable, Toast.LENGTH_SHORT).show();
    }

    private void openImageInApp(DownloadItem target) {
        ArrayList<DownloadItem> imageGallery = new ArrayList<>();
        int startIndex = 0;
        for (DownloadItem entry : latestAllItems) {
            if (DownloadItem.TYPE_IMAGE.equals(entry.getMediaType())
                    && DownloadItem.STATUS_COMPLETED.equals(entry.getStatus())) {
                if (isSameItem(entry, target)) {
                    startIndex = imageGallery.size();
                }
                imageGallery.add(entry);
            }
        }
        if (imageGallery.isEmpty()) {
            imageGallery.add(target);
            startIndex = 0;
        }
        startActivity(ImageViewerActivity.createIntent(requireContext(), imageGallery, startIndex));
    }

    private void playAudioInApp(DownloadItem target) {
        List<MusicModel> queue = new ArrayList<>();
        int startIndex = 0;
        for (DownloadItem entry : latestAllItems) {
            if (DownloadItem.TYPE_MUSIC.equals(entry.getMediaType())
                    && DownloadItem.STATUS_COMPLETED.equals(entry.getStatus())) {
                MusicModel model = toMusicModel(entry);
                if (model.getPlayableUri() == null || model.getPlayableUri().trim().isEmpty()) {
                    continue;
                }
                if (isSameItem(entry, target)) {
                    startIndex = queue.size();
                }
                queue.add(model);
            }
        }
        if (queue.isEmpty()) {
            MusicModel single = toMusicModel(target);
            if (single.getPlayableUri() == null || single.getPlayableUri().trim().isEmpty()) {
                Toast.makeText(requireContext(), R.string.toast_media_unavailable, Toast.LENGTH_SHORT).show();
                return;
            }
            queue.add(single);
            startIndex = 0;
        }
        MusicPlayerManager.getInstance(requireContext()).playQueue(queue, startIndex);
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openMusicTab();
        }
    }

    private MusicModel toMusicModel(DownloadItem item) {
        boolean hasLocal = item.getLocalUri() != null && !item.getLocalUri().trim().isEmpty();
        return new MusicModel(
                item.getId(),
                item.getTitle(),
                item.getAuthor(),
                item.getThumbnailUrl(),
                item.getRemoteUrl(),
                hasLocal ? item.getLocalUri().trim() : null,
                0,
                hasLocal
        );
    }

    private boolean isSameItem(DownloadItem a, DownloadItem b) {
        if (a == b) {
            return true;
        }
        return a.getId() != null && a.getId().equals(b.getId());
    }

    private void setupFilters() {
        binding.chipGroupFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chip_videos) {
                viewModel.setFilter(DownloadItem.TYPE_VIDEO);
            } else if (id == R.id.chip_images) {
                viewModel.setFilter(DownloadItem.TYPE_IMAGE);
            } else if (id == R.id.chip_music) {
                viewModel.setFilter(DownloadItem.TYPE_MUSIC);
            } else {
                viewModel.setFilter(DownloadsViewModel.FILTER_ALL);
            }
        });

        binding.btnClearCompleted.setOnClickListener(v -> {
            viewModel.clearCompleted();
            Toast.makeText(requireContext(), R.string.toast_cleared_completed, Toast.LENGTH_SHORT).show();
        });
    }

    private void observeData() {
        viewModel.getDownloads().observe(getViewLifecycleOwner(), items -> {
            latestAllItems = items != null ? items : new ArrayList<>();
            binding.tvDownloadsSubtitle.setText(
                    getString(R.string.downloads_subtitle, latestAllItems.size()));
            applyFilter();
        });

        viewModel.getCurrentFilter().observe(getViewLifecycleOwner(), filter -> {
            activeFilter = filter != null ? filter : DownloadsViewModel.FILTER_ALL;
            applyFilter();
        });
    }

    private void applyFilter() {
        List<DownloadItem> filtered = new ArrayList<>();
        for (DownloadItem item : latestAllItems) {
            if (DownloadsViewModel.FILTER_ALL.equals(activeFilter)
                    || activeFilter.equals(item.getMediaType())) {
                filtered.add(item);
            }
        }
        adapter.submitList(filtered);
        boolean isEmpty = filtered.isEmpty();
        binding.layoutDownloadsEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        binding.rvDownloads.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
