package com.campusdesk.app.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.campusdesk.app.data.entity.ExpenseEntity;
import com.campusdesk.app.data.entity.FocusSessionEntity;
import com.campusdesk.app.data.entity.FolderEntity;
import com.campusdesk.app.data.entity.NoteEntity;
import com.campusdesk.app.data.entity.NotificationHistoryEntity;
import com.campusdesk.app.data.entity.QuoteEntity;
import com.campusdesk.app.data.entity.RealityMessageEntity;
import com.campusdesk.app.data.entity.SubjectEntity;
import com.campusdesk.app.data.entity.TaskEntity;
import com.campusdesk.app.data.entity.WheelEntity;
import com.campusdesk.app.data.entity.WheelItemEntity;
import com.campusdesk.app.repository.CampusRepository;

import java.util.List;

/**
 * Shared ViewModel surviving configuration changes and syncing live data across screens.
 */
public class CampusViewModel extends AndroidViewModel {

    private final CampusRepository repository;
    private final MutableLiveData<Integer> dashboardRefreshTick = new MutableLiveData<>(0);

    public CampusViewModel(@NonNull Application application) {
        super(application);
        repository = CampusRepository.getInstance(application);
        repository.refreshDailyHabitsIfNeeded();
    }

    public CampusRepository getRepository() {
        return repository;
    }

    public LiveData<Integer> observeDashboardRefreshTick() {
        return dashboardRefreshTick;
    }

    public void notifyDashboardPrefsChanged() {
        Integer current = dashboardRefreshTick.getValue();
        dashboardRefreshTick.setValue((current == null ? 0 : current) + 1);
    }

    public LiveData<List<TaskEntity>> observeTasks() { return repository.observeTasks(); }
    public LiveData<List<SubjectEntity>> observeSubjects() { return repository.observeSubjects(); }
    public LiveData<List<FolderEntity>> observeFolders() { return repository.observeFolders(); }
    public LiveData<List<NoteEntity>> observeNotes() { return repository.observeNotes(); }
    public LiveData<List<ExpenseEntity>> observeExpenses() { return repository.observeExpenses(); }
    public LiveData<List<QuoteEntity>> observeQuotes() { return repository.observeQuotes(); }
    public LiveData<List<WheelEntity>> observeWheels() { return repository.observeWheels(); }
    public LiveData<List<WheelItemEntity>> observeWheelItems() { return repository.observeWheelItems(); }
    public LiveData<List<RealityMessageEntity>> observeRealityMessages() { return repository.observeRealityMessages(); }
    public LiveData<List<FocusSessionEntity>> observeFocusSessions() { return repository.observeFocusSessions(); }
    public LiveData<List<NotificationHistoryEntity>> observeNotificationHistory() { return repository.observeNotificationHistory(); }
}
