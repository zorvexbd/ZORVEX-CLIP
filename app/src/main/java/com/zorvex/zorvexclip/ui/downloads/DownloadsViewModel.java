package com.zorvex.zorvexclip.ui.downloads;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.zorvex.zorvexclip.data.model.DownloadItem;
import com.zorvex.zorvexclip.data.repository.TikTokRepository;

import java.util.List;

/**
 * ViewModel for DownloadsFragment managing list observations, filter state, and actions.
 */
public class DownloadsViewModel extends AndroidViewModel {

    public static final String FILTER_ALL = "ALL";

    private final TikTokRepository repository;
    private final MutableLiveData<String> currentFilter = new MutableLiveData<>(FILTER_ALL);

    public DownloadsViewModel(@NonNull Application application) {
        super(application);
        this.repository = TikTokRepository.getInstance(application);
    }

    public LiveData<List<DownloadItem>> getDownloads() {
        return repository.getDownloads();
    }

    public LiveData<String> getCurrentFilter() {
        return currentFilter;
    }

    public void setFilter(String filter) {
        currentFilter.setValue(filter != null ? filter : FILTER_ALL);
    }

    public void retry(DownloadItem item) {
        repository.retryDownload(item);
    }

    public void delete(DownloadItem item) {
        repository.deleteDownload(item);
    }

    public void clearCompleted() {
        repository.clearCompletedDownloads();
    }
}
