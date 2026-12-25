package com.zorvex.zorvexclip.ui.history;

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

import com.zorvex.zorvexclip.MainActivity;
import com.zorvex.zorvexclip.R;
import com.zorvex.zorvexclip.data.model.LinkHistoryItem;
import com.zorvex.zorvexclip.databinding.FragmentHistoryBinding;
import com.zorvex.zorvexclip.ui.home.HomeViewModel;
import com.zorvex.zorvexclip.ui.home.LinkHistoryAdapter;
import com.zorvex.zorvexclip.ui.player.VideoPreviewDialog;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dedicated Link History screen accessible from the bottom navigation bar.
 * Includes live search by title, creator, or URL and type filtering (All / Videos / Slideshows).
 */
public class HistoryFragment extends Fragment {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_VIDEOS = 1;
    private static final int FILTER_SLIDESHOWS = 2;

    private FragmentHistoryBinding binding;
    private HomeViewModel viewModel;
    private LinkHistoryAdapter adapter;

    private List<LinkHistoryItem> allHistoryItems = new ArrayList<>();
    private String searchQuery = "";
    private int activeFilter = FILTER_ALL;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHistoryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(HomeViewModel.class);

        setupRecyclerView();
        setupSearchAndFilters();
        observeHistory();
    }

    private void setupRecyclerView() {
        adapter = new LinkHistoryAdapter(new LinkHistoryAdapter.OnHistoryActionListener() {
            @Override
            public void onHistoryItemClicked(LinkHistoryItem item) {
                viewModel.setSharedUrl(item.getUrl());
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openHomeTab();
                }
            }

            @Override
            public void onHistoryThumbnailClicked(LinkHistoryItem item) {
                VideoPreviewDialog.show(requireActivity(), item);
            }

            @Override
            public void onHistoryItemDeleted(LinkHistoryItem item) {
                viewModel.removeLinkHistoryItem(item);
                Toast.makeText(requireContext(), R.string.toast_deleted, Toast.LENGTH_SHORT).show();
            }
        });

        binding.rvHistoryTab.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvHistoryTab.setAdapter(adapter);

        binding.btnClearAllHistory.setOnClickListener(v -> {
            viewModel.clearLinkHistory();
            Toast.makeText(requireContext(), R.string.toast_history_cleared, Toast.LENGTH_SHORT).show();
        });
    }

    private void setupSearchAndFilters() {
        binding.etHistorySearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString().trim().toLowerCase(Locale.US) : "";
                if (binding != null) {
                    binding.btnClearSearch.setVisibility(
                            searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                    applyFilter();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        binding.etHistorySearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard();
                return true;
            }
            return false;
        });

        binding.btnClearSearch.setOnClickListener(v -> {
            binding.etHistorySearch.setText("");
            hideKeyboard();
        });

        binding.chipGroupHistoryFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chip_history_videos) {
                activeFilter = FILTER_VIDEOS;
            } else if (id == R.id.chip_history_slideshows) {
                activeFilter = FILTER_SLIDESHOWS;
            } else {
                activeFilter = FILTER_ALL;
            }
            applyFilter();
        });
    }

    private void observeHistory() {
        viewModel.getLinkHistory().observe(getViewLifecycleOwner(), items -> {
            allHistoryItems = items != null ? items : new ArrayList<>();
            applyFilter();
        });
    }

    private void applyFilter() {
        List<LinkHistoryItem> filtered = new ArrayList<>();
        for (LinkHistoryItem item : allHistoryItems) {
            if (activeFilter == FILTER_VIDEOS && item.isSlideshow()) {
                continue;
            }
            if (activeFilter == FILTER_SLIDESHOWS && !item.isSlideshow()) {
                continue;
            }
            if (!searchQuery.isEmpty()) {
                String title = item.getTitle().toLowerCase(Locale.US);
                String url = item.getUrl().toLowerCase(Locale.US);
                String author = item.getAuthor().toLowerCase(Locale.US);
                if (!title.contains(searchQuery) && !url.contains(searchQuery) && !author.contains(searchQuery)) {
                    continue;
                }
            }
            filtered.add(item);
        }

        adapter.submitList(filtered);

        int totalCount = allHistoryItems.size();
        int matchCount = filtered.size();
        boolean isFiltering = !searchQuery.isEmpty() || activeFilter != FILTER_ALL;

        if (isFiltering && totalCount > 0) {
            binding.tvHistorySubtitle.setText(getString(R.string.history_subtitle_filtered, matchCount, totalCount));
        } else {
            binding.tvHistorySubtitle.setText(getString(R.string.history_subtitle, totalCount));
        }

        boolean totalEmpty = totalCount == 0;
        binding.btnClearAllHistory.setVisibility(totalEmpty ? View.GONE : View.VISIBLE);
        binding.layoutHistorySearch.setVisibility(totalEmpty ? View.GONE : View.VISIBLE);
        binding.scrollHistoryFilters.setVisibility(totalEmpty ? View.GONE : View.VISIBLE);

        boolean listEmpty = matchCount == 0;
        binding.rvHistoryTab.setVisibility(listEmpty ? View.GONE : View.VISIBLE);
        binding.layoutHistoryEmpty.setVisibility(listEmpty ? View.VISIBLE : View.GONE);

        if (listEmpty) {
            if (!totalEmpty && isFiltering) {
                binding.tvHistoryEmptyTitle.setText(R.string.history_no_results_title);
                binding.tvHistoryEmptySubtitle.setText(R.string.history_no_results_subtitle);
            } else {
                binding.tvHistoryEmptyTitle.setText(R.string.history_empty_title);
                binding.tvHistoryEmptySubtitle.setText(R.string.history_empty_subtitle);
            }
        }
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
