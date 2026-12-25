package com.zorvex.zorvexclip.ui.music;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.SeekBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.media3.common.Player;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.data.model.MusicModel;
import com.zorvex.zorvexclip.databinding.FragmentMusicBinding;
import com.zorvex.zorvexclip.player.EqualizerManager;
import com.zorvex.zorvexclip.player.MusicPlayerManager;

import java.util.List;

/**
 * Music Player screen powered by AndroidX Media3 ExoPlayer with queue management.
 */
public class MusicFragment extends Fragment {

    private FragmentMusicBinding binding;
    private MusicViewModel viewModel;
    private MusicAdapter adapter;
    private boolean userSeeking = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentMusicBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(MusicViewModel.class);

        setupRecyclerView();
        setupControls();
        observePlayerState();
    }

    private void setupRecyclerView() {
        adapter = new MusicAdapter(new MusicAdapter.OnMusicActionListener() {
            @Override
            public void onTrackClicked(List<MusicModel> queue, int position) {
                viewModel.playFromQueue(queue, position);
            }

            @Override
            public void onDownloadTrack(MusicModel track) {
                viewModel.downloadTrack(track);
                Toast.makeText(requireContext(), R.string.toast_download_started, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onDeleteTrack(MusicModel track) {
                viewModel.deleteTrack(track);
                Toast.makeText(requireContext(), R.string.toast_deleted, Toast.LENGTH_SHORT).show();
            }
        });

        binding.rvMusicLibrary.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvMusicLibrary.setAdapter(adapter);
    }

    private void setupControls() {
        binding.btnPlayPause.setOnClickListener(v -> viewModel.togglePlayPause());
        binding.btnNext.setOnClickListener(v -> viewModel.skipNext());
        binding.btnPrev.setOnClickListener(v -> viewModel.skipPrevious());
        binding.btnShuffle.setOnClickListener(v -> viewModel.toggleShuffle());
        binding.btnRepeat.setOnClickListener(v -> viewModel.cycleRepeatMode());

        binding.btnEqualizer.setOnClickListener(v ->
                EqualizerDialog.show(requireActivity(), viewModel.getEqualizerManager()));

        binding.seekPlayer.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && binding != null) {
                    binding.tvTimeCurrent.setText(MusicPlayerManager.formatTimeMs(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                userSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                userSeeking = false;
                viewModel.seekTo(seekBar.getProgress());
            }
        });
    }

    private void observePlayerState() {
        viewModel.getMusicLibrary().observe(getViewLifecycleOwner(), tracks -> {
            adapter.submitList(tracks);
            boolean empty = tracks == null || tracks.isEmpty();
            binding.layoutMusicEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.rvMusicLibrary.setVisibility(empty ? View.GONE : View.VISIBLE);
        });

        viewModel.getCurrentTrack().observe(getViewLifecycleOwner(), track -> {
            if (track == null) {
                binding.tvPlayerTitle.setText(R.string.music_no_track);
                binding.tvPlayerArtist.setText(R.string.music_no_artist);
                binding.ivPlayerArtwork.setImageResource(R.drawable.img_music_vinyl);
                adapter.setActiveTrackId(null);
                return;
            }

            binding.tvPlayerTitle.setText(track.getTitle());
            binding.tvPlayerArtist.setText(track.getAuthor());
            adapter.setActiveTrackId(track.getId());

            Glide.with(this)
                    .load(track.getCoverUrl())
                    .placeholder(R.drawable.img_music_vinyl)
                    .error(R.drawable.img_music_vinyl)
                    .circleCrop()
                    .into(binding.ivPlayerArtwork);
        });

        viewModel.getIsPlaying().observe(getViewLifecycleOwner(), playing -> {
            boolean isPlaying = Boolean.TRUE.equals(playing);
            binding.btnPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
        });

        viewModel.getDurationMs().observe(getViewLifecycleOwner(), duration -> {
            long dur = duration != null ? duration : 0L;
            binding.seekPlayer.setMax((int) Math.max(dur, 100L));
            binding.tvTimeTotal.setText(MusicPlayerManager.formatTimeMs(dur));
        });

        viewModel.getPositionMs().observe(getViewLifecycleOwner(), pos -> {
            if (!userSeeking) {
                long position = pos != null ? pos : 0L;
                binding.seekPlayer.setProgress((int) Math.min(position, binding.seekPlayer.getMax()));
                binding.tvTimeCurrent.setText(MusicPlayerManager.formatTimeMs(position));
            }
        });

        viewModel.getShuffleEnabled().observe(getViewLifecycleOwner(), enabled -> {
            int color = Boolean.TRUE.equals(enabled)
                    ? ContextCompat.getColor(requireContext(), R.color.zorvex_cyan)
                    : ContextCompat.getColor(requireContext(), R.color.text_tertiary);
            binding.btnShuffle.setColorFilter(color);
        });

        viewModel.getRepeatMode().observe(getViewLifecycleOwner(), mode -> {
            int repeatMode = mode != null ? mode : Player.REPEAT_MODE_OFF;
            if (repeatMode == Player.REPEAT_MODE_ONE) {
                binding.btnRepeat.setImageResource(R.drawable.ic_repeat_one);
                binding.btnRepeat.setColorFilter(
                        ContextCompat.getColor(requireContext(), R.color.zorvex_cyan));
            } else if (repeatMode == Player.REPEAT_MODE_ALL) {
                binding.btnRepeat.setImageResource(R.drawable.ic_repeat);
                binding.btnRepeat.setColorFilter(
                        ContextCompat.getColor(requireContext(), R.color.zorvex_cyan));
            } else {
                binding.btnRepeat.setImageResource(R.drawable.ic_repeat);
                binding.btnRepeat.setColorFilter(
                        ContextCompat.getColor(requireContext(), R.color.text_tertiary));
            }
        });

        viewModel.getPlaybackError().observe(getViewLifecycleOwner(), error -> {
            if (error != null && !error.isEmpty()) {
                Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
                viewModel.clearError();
            }
        });

        EqualizerManager eqManager = viewModel.getEqualizerManager();
        eqManager.getEnabled().observe(getViewLifecycleOwner(), enabled ->
                updateEqualizerIndicator(Boolean.TRUE.equals(enabled), eqManager.getCurrentPreset()));
        eqManager.getActivePreset().observe(getViewLifecycleOwner(), preset ->
                updateEqualizerIndicator(eqManager.isEnabled(), preset));
    }

    private void updateEqualizerIndicator(boolean enabled, String preset) {
        if (binding == null || !isAdded()) {
            return;
        }
        int tint = enabled
                ? ContextCompat.getColor(requireContext(), R.color.zorvex_cyan)
                : ContextCompat.getColor(requireContext(), R.color.text_secondary);
        binding.btnEqualizer.setColorFilter(tint);

        if (enabled) {
            binding.tvEqBadge.setText(EqualizerDialog.getPresetDisplayName(requireContext(), preset));
            binding.tvEqBadge.setVisibility(View.VISIBLE);
        } else {
            binding.tvEqBadge.setVisibility(View.GONE);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
