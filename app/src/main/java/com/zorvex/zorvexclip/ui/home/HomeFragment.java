package com.zorvex.zorvexclip.ui.home;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Window;

import com.bumptech.glide.Glide;
import com.zorvex.zorvexclip.MainActivity;
import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.data.model.LinkHistoryItem;
import com.zorvex.zorvexclip.data.model.VideoModel;
import com.zorvex.zorvexclip.databinding.DialogThumbnailPreviewBinding;
import com.zorvex.zorvexclip.databinding.FragmentHomeBinding;
import com.zorvex.zorvexclip.ui.player.VideoPlayerActivity;
import com.zorvex.zorvexclip.ui.player.VideoPreviewDialog;

/**
 * Home screen allowing users to paste TikTok links, fetch metadata,
 * and download HD videos, slideshow photos, or MP3 audio.
 */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private HomeViewModel viewModel;
    private VideoAdapter adapter;
    private LinkHistoryAdapter historyAdapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(HomeViewModel.class);

        setupRecyclerView();
        setupInputControls();
        observeState();
    }

    private void setupRecyclerView() {
        adapter = new VideoAdapter(new VideoAdapter.OnVideoActionListener() {
            @Override
            public void onDownloadPrimary(VideoModel video) {
                viewModel.downloadPrimary(video);
                Toast.makeText(requireContext(), R.string.toast_download_started, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onWatchVideo(VideoModel video) {
                startActivity(VideoPlayerActivity.createOnlineIntent(requireContext(), video));
            }

            @Override
            public void onViewThumbnail(VideoModel video) {
                showThumbnailPreviewDialog(video);
            }

            @Override
            public void onDownloadThumbnail(VideoModel video) {
                viewModel.downloadThumbnail(video);
                Toast.makeText(requireContext(), R.string.toast_thumb_download_started, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onDownloadMusic(VideoModel video) {
                viewModel.downloadMusic(video);
                Toast.makeText(requireContext(), R.string.toast_download_started, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onPlayAudio(VideoModel video) {
                viewModel.playAudio(video);
                Toast.makeText(requireContext(), R.string.toast_audio_queued, Toast.LENGTH_SHORT).show();
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openMusicTab();
                }
            }

            @Override
            public void onRemove(VideoModel video) {
                viewModel.removeVideo(video);
            }
        });

        binding.rvVideos.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvVideos.setAdapter(adapter);

        historyAdapter = new LinkHistoryAdapter(new LinkHistoryAdapter.OnHistoryActionListener() {
            @Override
            public void onHistoryItemClicked(LinkHistoryItem item) {
                binding.etVideoUrl.setText(item.getUrl());
                binding.etVideoUrl.setSelection(item.getUrl().length());
                hideKeyboard();
                viewModel.fetchVideo(item.getUrl());
            }

            @Override
            public void onHistoryThumbnailClicked(LinkHistoryItem item) {
                VideoPreviewDialog.show(requireActivity(), item);
            }

            @Override
            public void onHistoryItemDeleted(LinkHistoryItem item) {
                viewModel.removeLinkHistoryItem(item);
            }
        });

        binding.rvLinkHistory.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvLinkHistory.setAdapter(historyAdapter);

        binding.btnClearHistory.setOnClickListener(v -> {
            viewModel.clearLinkHistory();
            Toast.makeText(requireContext(), R.string.toast_history_cleared, Toast.LENGTH_SHORT).show();
        });
    }

    private void showThumbnailPreviewDialog(VideoModel video) {
        String thumbUrl = (video.getOriginCoverUrl() != null && !video.getOriginCoverUrl().isEmpty())
                ? video.getOriginCoverUrl()
                : video.getCoverUrl();
        if (thumbUrl == null || thumbUrl.trim().isEmpty()) {
            return;
        }

        Dialog dialog = new Dialog(requireContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        DialogThumbnailPreviewBinding dialogBinding = DialogThumbnailPreviewBinding.inflate(getLayoutInflater());
        dialog.setContentView(dialogBinding.getRoot());

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.92f);
            dialog.getWindow().setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        dialogBinding.tvThumbDialogTitle.setText(video.getTitle());
        Glide.with(this)
                .load(thumbUrl)
                .placeholder(R.drawable.img_music_vinyl)
                .error(R.drawable.img_music_vinyl)
                .fitCenter()
                .into(dialogBinding.ivThumbPreview);

        dialogBinding.btnThumbClose.setOnClickListener(v -> dialog.dismiss());
        dialogBinding.btnThumbDownload.setOnClickListener(v -> {
            viewModel.downloadThumbnail(video);
            Toast.makeText(requireContext(), R.string.toast_thumb_download_started, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        dialog.show();
    }

    private void setupInputControls() {
        binding.etVideoUrl.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (binding != null) {
                    binding.btnClearUrl.setVisibility(
                            s != null && s.length() > 0 ? View.VISIBLE : View.GONE);
                    if (s != null && s.length() > 0) {
                        viewModel.clearError();
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        binding.etVideoUrl.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO) {
                triggerFetch();
                return true;
            }
            return false;
        });

        binding.btnClearUrl.setOnClickListener(v -> {
            binding.etVideoUrl.setText("");
            viewModel.clearError();
        });

        binding.btnPaste.setOnClickListener(v -> pasteFromClipboard());
        binding.btnFetch.setOnClickListener(v -> triggerFetch());
    }

    private void pasteFromClipboard() {
        ClipboardManager clipboard = (ClipboardManager) requireContext()
                .getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null || !clipboard.hasPrimaryClip()) {
            Toast.makeText(requireContext(), R.string.home_clipboard_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        ClipData clip = clipboard.getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) {
            Toast.makeText(requireContext(), R.string.home_clipboard_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        CharSequence text = clip.getItemAt(0).coerceToText(requireContext());
        String pasted = text != null ? text.toString().trim() : "";
        if (pasted.isEmpty()) {
            Toast.makeText(requireContext(), R.string.home_clipboard_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        binding.etVideoUrl.setText(pasted);
        binding.etVideoUrl.setSelection(pasted.length());
        viewModel.clearError();
    }

    private void triggerFetch() {
        String input = binding.etVideoUrl.getText() != null
                ? binding.etVideoUrl.getText().toString().trim() : "";
        hideKeyboard();
        viewModel.fetchVideo(input);
    }

    private void observeState() {
        viewModel.getIsLoading().observe(getViewLifecycleOwner(), loading -> {
            boolean isLoading = Boolean.TRUE.equals(loading);
            binding.layoutFetchLoading.setVisibility(isLoading ? View.VISIBLE : View.GONE);
            binding.btnFetch.setEnabled(!isLoading);
            binding.btnPaste.setEnabled(!isLoading);
        });

        viewModel.getErrorMessage().observe(getViewLifecycleOwner(), error -> {
            if (error != null && !error.isEmpty()) {
                binding.tvFetchError.setText(error);
                binding.tvFetchError.setVisibility(View.VISIBLE);
            } else {
                binding.tvFetchError.setVisibility(View.GONE);
            }
        });

        viewModel.getRecentVideos().observe(getViewLifecycleOwner(), videos -> {
            adapter.submitList(videos);
            boolean isEmpty = videos == null || videos.isEmpty();
            binding.tvRecentHeader.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
            binding.rvVideos.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
            updateHomeEmptyState();
        });

        viewModel.getLinkHistory().observe(getViewLifecycleOwner(), history -> {
            historyAdapter.submitList(history);
            boolean hasHistory = history != null && !history.isEmpty();
            binding.layoutHistorySection.setVisibility(hasHistory ? View.VISIBLE : View.GONE);
            updateHomeEmptyState();
        });

        viewModel.getPendingSharedUrl().observe(getViewLifecycleOwner(), sharedUrl -> {
            if (sharedUrl != null && !sharedUrl.isEmpty()) {
                binding.etVideoUrl.setText(sharedUrl);
                binding.etVideoUrl.setSelection(sharedUrl.length());
                viewModel.consumeSharedUrl();
                viewModel.fetchVideo(sharedUrl);
            }
        });
    }

    private void updateHomeEmptyState() {
        boolean noVideos = adapter.getItemCount() == 0;
        boolean noHistory = historyAdapter.getItemCount() == 0;
        binding.layoutHomeEmpty.setVisibility((noVideos && noHistory) ? View.VISIBLE : View.GONE);
    }

    private void hideKeyboard() {
        View focus = requireActivity().getCurrentFocus();
        if (focus != null) {
            InputMethodManager imm = (InputMethodManager) requireContext()
                    .getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
