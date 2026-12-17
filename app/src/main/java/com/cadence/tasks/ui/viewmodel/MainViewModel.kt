package com.cadence.tasks.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cadence.tasks.AppContainer
import com.cadence.tasks.alarm.NotificationHelper
import com.cadence.tasks.data.backup.RestoreSummary
import com.cadence.tasks.data.local.CategoryEntity
import com.cadence.tasks.data.local.CompletionHistoryEntity
import com.cadence.tasks.data.local.EventEntity
import com.cadence.tasks.data.local.EventWithPerson
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.SubtaskEntity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.local.TaskWithDetails
import com.cadence.tasks.data.local.VoiceRecordingEntity
import com.cadence.tasks.data.model.PersistentNotificationBehavior
import com.cadence.tasks.data.model.PersistentNotificationScope
import com.cadence.tasks.data.model.Priority
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.model.ThemeMode
import com.cadence.tasks.data.preferences.UserSettings
import com.cadence.tasks.data.repository.VoiceRecordingUsage
import com.cadence.tasks.importfeature.SmartImportCandidate
import com.cadence.tasks.importfeature.SmartImportReminderConfig
import com.cadence.tasks.importfeature.SmartImportSaver
import com.cadence.tasks.importfeature.SmartImportSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class TaskFilter(val label: String) {
    ALL("All"),
    TODAY("Today"),
    UPCOMING("Upcoming"),
    OVERDUE("Overdue"),
    RECURRING("Recurring"),
    COMPLETED("Completed")
}

data class PermissionStatus(
    val hasNotifications: Boolean = true,
    val canExactAlarms: Boolean = true
)

data class TaskFilterState(
    val searchQuery: String = "",
    val quickFilter: TaskFilter = TaskFilter.ALL,
    val categoryId: Long? = null,
    val priority: Priority? = null,
    val reminderMode: ReminderMode? = null,
    val tag: String? = null
)

class MainViewModel(
    private val app: Application,
    private val container: AppContainer
) : AndroidViewModel(app) {

    private val repository = container.repository
    private val preferences = container.preferences
    private val backupManager = container.backupManager

    val allTasks: StateFlow<List<TaskWithDetails>> = repository.tasksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = repository.categoriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<CompletionHistoryEntity>> = repository.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPeople: StateFlow<List<PersonEntity>> = repository.peopleFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allEvents: StateFlow<List<EventWithPerson>> = repository.eventsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val voiceRecordings: StateFlow<List<VoiceRecordingEntity>> = repository.voiceRecordingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<UserSettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _filterState = MutableStateFlow(TaskFilterState())
    val filterState: StateFlow<TaskFilterState> = _filterState

    private val _permissionStatus = MutableStateFlow(readPermissions())
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus

    val filteredTasks: StateFlow<List<TaskWithDetails>> = combine(allTasks, _filterState) { tasks, filter ->
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val now = System.currentTimeMillis()
        val q = filter.searchQuery.trim().lowercase()

        tasks.filter { item ->
            val t = item.task
            val matchesQuery = if (q.isEmpty()) true else {
                t.title.lowercase().contains(q) ||
                    t.notes.lowercase().contains(q) ||
                    t.tagsCsv.lowercase().contains(q) ||
                    (item.category?.name?.lowercase()?.contains(q) == true) ||
                    item.subtasks.any { it.title.lowercase().contains(q) }
            }

            val dueDate = t.dueAtMillis?.let {
                Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
            }

            val matchesQuickFilter = when (filter.quickFilter) {
                TaskFilter.ALL -> !t.isCompleted
                TaskFilter.TODAY -> !t.isCompleted && dueDate == today
                TaskFilter.UPCOMING -> !t.isCompleted && dueDate != null && dueDate.isAfter(today)
                TaskFilter.OVERDUE -> !t.isCompleted && t.dueAtMillis != null && t.dueAtMillis < now
                TaskFilter.RECURRING -> !t.isCompleted && t.recurrenceType != RecurrenceType.NONE
                TaskFilter.COMPLETED -> t.isCompleted
            }

            val matchesCategory = filter.categoryId == null || t.categoryId == filter.categoryId
            val matchesPriority = filter.priority == null || t.priority == filter.priority
            val matchesMode = filter.reminderMode == null || t.reminderMode == filter.reminderMode
            val matchesTag = filter.tag == null || t.tagList().any { it.equals(filter.tag, ignoreCase = true) }

            matchesQuery && matchesQuickFilter && matchesCategory && matchesPriority && matchesMode && matchesTag
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun refreshPermissions() {
        _permissionStatus.value = readPermissions()
    }

    private fun readPermissions(): PermissionStatus {
        return PermissionStatus(
            hasNotifications = NotificationHelper.hasNotificationPermission(app),
            canExactAlarms = container.alarmScheduler.canScheduleExactAlarms()
        )
    }

    fun updateSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun updateQuickFilter(filter: TaskFilter) {
        _filterState.value = _filterState.value.copy(quickFilter = filter)
    }

    fun updateCategoryFilter(categoryId: Long?) {
        _filterState.value = _filterState.value.copy(categoryId = categoryId)
    }

    fun updatePriorityFilter(priority: Priority?) {
        _filterState.value = _filterState.value.copy(priority = priority)
    }

    fun updateReminderModeFilter(mode: ReminderMode?) {
        _filterState.value = _filterState.value.copy(reminderMode = mode)
    }

    fun updateTagFilter(tag: String?) {
        _filterState.value = _filterState.value.copy(tag = tag)
    }

    fun clearExtraFilters() {
        _filterState.value = _filterState.value.copy(
            categoryId = null,
            priority = null,
            reminderMode = null,
            tag = null
        )
    }

    fun saveTask(task: TaskEntity, subtasks: List<SubtaskEntity>, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveTask(task, subtasks)
            onDone()
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch { repository.deleteTask(taskId) }
    }

    fun completeTask(taskId: Long) {
        viewModelScope.launch { repository.completeTask(taskId) }
    }

    fun reopenTask(taskId: Long) {
        viewModelScope.launch { repository.reopenTask(taskId) }
    }

    fun toggleSubtask(subtask: SubtaskEntity) {
        viewModelScope.launch { repository.toggleSubtask(subtask) }
    }

    fun snoozeTask(taskId: Long, minutes: Int) {
        viewModelScope.launch { repository.snoozeTask(taskId, minutes) }
    }

    fun clearSnooze(taskId: Long) {
        viewModelScope.launch { repository.clearSnooze(taskId) }
    }

    fun rescheduleTaskToToday(taskId: Long) {
        viewModelScope.launch { repository.rescheduleTaskToToday(taskId) }
    }

    fun saveCategory(name: String, colorHex: Long, existingId: Long = 0L) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.saveCategory(
                CategoryEntity(
                    id = existingId,
                    name = trimmed,
                    colorHex = colorHex
                )
            )
        }
    }

    fun deleteCategory(categoryId: Long) {
        viewModelScope.launch {
            if (_filterState.value.categoryId == categoryId) {
                _filterState.value = _filterState.value.copy(categoryId = null)
            }
            repository.deleteCategory(categoryId)
        }
    }

    fun deleteHistoryEntry(historyId: Long) {
        viewModelScope.launch { repository.deleteHistoryEntry(historyId) }
    }

    fun clearHistory() {
        viewModelScope.launch { repository.clearHistory() }
    }

    fun savePerson(person: PersonEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.savePerson(person)
            onDone()
        }
    }

    fun deletePerson(personId: Long) {
        viewModelScope.launch { repository.deletePerson(personId) }
    }

    fun saveEvent(event: EventEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveEvent(event)
            onDone()
        }
    }

    fun deleteEvent(eventId: Long) {
        viewModelScope.launch { repository.deleteEvent(eventId) }
    }

    fun saveVoiceRecording(recording: VoiceRecordingEntity, onDone: (VoiceRecordingEntity) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.saveVoiceRecording(recording)
            onDone(recording.copy(id = id))
        }
    }

    fun renameVoiceRecording(recording: VoiceRecordingEntity, newTitle: String) {
        viewModelScope.launch {
            repository.renameVoiceRecording(recording, newTitle)
            val currentSettings = preferences.getSettingsOnce()
            if (currentSettings.defaultAlarmSoundUri == recording.uriString()) {
                preferences.setDefaultAlarmSound(currentSettings.defaultAlarmSoundUri, newTitle.trim())
            }
        }
    }

    suspend fun getVoiceRecordingUsage(recording: VoiceRecordingEntity): VoiceRecordingUsage {
        val base = repository.getVoiceRecordingUsage(recording)
        val currentSettings = preferences.getSettingsOnce()
        return if (currentSettings.defaultAlarmSoundUri == recording.uriString()) {
            VoiceRecordingUsage(
                count = base.count + 1,
                titles = listOf("App Default Alarm Sound") + base.titles
            )
        } else base
    }

    fun deleteVoiceRecording(recording: VoiceRecordingEntity) {
        viewModelScope.launch {
            val currentSettings = preferences.getSettingsOnce()
            if (currentSettings.defaultAlarmSoundUri == recording.uriString()) {
                preferences.setDefaultAlarmSound(null, "System default alarm")
            }
            repository.deleteVoiceRecording(recording)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferences.setUseDynamicColor(enabled) }
    }

    fun setDefaultSnoozeMinutes(minutes: Int) {
        viewModelScope.launch { preferences.setDefaultSnoozeMinutes(minutes) }
    }

    fun setDefaultSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setDefaultSoundEnabled(enabled) }
    }

    fun setDefaultVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setDefaultVibrationEnabled(enabled) }
    }

    fun setDefaultAlarmSound(uri: String?, title: String) {
        viewModelScope.launch { preferences.setDefaultAlarmSound(uri, title) }
    }

    fun setPersistentNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPersistentNotificationsEnabled(enabled)
            repository.resyncActiveNotifications()
        }
    }

    fun setPersistentNotificationScope(scope: PersistentNotificationScope) {
        viewModelScope.launch {
            preferences.setPersistentNotificationScope(scope)
            repository.resyncActiveNotifications()
        }
    }

    fun setPersistentNotificationBehavior(behavior: PersistentNotificationBehavior) {
        viewModelScope.launch {
            preferences.setPersistentNotificationBehavior(behavior)
            repository.resyncActiveNotifications()
        }
    }

    suspend fun exportBackupJson(): String = backupManager.exportJson()

    suspend fun importBackupJson(raw: String, replaceExisting: Boolean): Result<RestoreSummary> =
        backupManager.importJson(raw, replaceExisting)

    suspend fun importSmartItems(
        candidates: List<SmartImportCandidate>,
        defaultReminderConfig: SmartImportReminderConfig
    ): SmartImportSummary {
        return SmartImportSaver.saveConfirmedItems(
            candidates = candidates,
            defaultReminderConfig = defaultReminderConfig,
            repository = repository,
            userSettings = preferences.getSettingsOnce()
        )
    }

    class Factory(
        private val application: Application,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(application, container) as T
        }
    }
}
