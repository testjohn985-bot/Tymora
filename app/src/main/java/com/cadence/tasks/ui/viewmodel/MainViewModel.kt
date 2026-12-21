package com.cadence.tasks.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cadence.tasks.AppContainer
import com.cadence.tasks.alarm.NotificationHelper
import com.cadence.tasks.data.backup.BackupExportSummary
import com.cadence.tasks.data.backup.RestoreSummary
import com.cadence.tasks.data.local.CategoryEntity
import com.cadence.tasks.data.local.CompletionHistoryEntity
import com.cadence.tasks.data.local.EventEntity
import com.cadence.tasks.data.local.EventWithPerson
import com.cadence.tasks.data.local.IdeaAttachmentEntity
import com.cadence.tasks.data.local.IdeaMemoryEntity
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.SavedItemEntity
import com.cadence.tasks.data.local.SubtaskEntity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.local.TaskWithDetails
import com.cadence.tasks.data.cleanup.CompletedCleanupScheduler
import com.cadence.tasks.data.local.VoiceRecordingEntity
import com.cadence.tasks.data.model.AppColorTheme
import com.cadence.tasks.data.model.CompletedCleanupDuration
import com.cadence.tasks.data.model.IdeaCategory
import com.cadence.tasks.data.model.PersistentNotificationBehavior
import com.cadence.tasks.data.model.PersistentNotificationScope
import com.cadence.tasks.data.model.Priority
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.model.SavedContentType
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
import kotlinx.coroutines.flow.map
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

data class IdeasFilterState(
    val searchQuery: String = "",
    val entryType: IdeaCategory? = null,
    val folderName: String? = null,
    val tag: String? = null,
    val pinnedOnly: Boolean = false
)

data class SavedFilterState(
    val searchQuery: String = "",
    val contentType: SavedContentType? = null,
    val categoryName: String? = null,
    val tag: String? = null,
    val pinnedOnly: Boolean = false,
    val unviewedOnly: Boolean = false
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

    val allIdeas: StateFlow<List<IdeaMemoryEntity>> = repository.ideasFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allIdeaAttachments: StateFlow<List<IdeaAttachmentEntity>> = repository.ideaAttachmentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attachmentsByIdeaId: StateFlow<Map<Long, List<IdeaAttachmentEntity>>> = allIdeaAttachments
        .map { list -> list.groupBy { it.ideaId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val allSavedItems: StateFlow<List<SavedItemEntity>> = repository.savedItemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<UserSettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _filterState = MutableStateFlow(TaskFilterState())
    val filterState: StateFlow<TaskFilterState> = _filterState

    private val _ideasFilterState = MutableStateFlow(IdeasFilterState())
    val ideasFilterState: StateFlow<IdeasFilterState> = _ideasFilterState

    private val _savedFilterState = MutableStateFlow(SavedFilterState())
    val savedFilterState: StateFlow<SavedFilterState> = _savedFilterState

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

    val filteredIdeas: StateFlow<List<IdeaMemoryEntity>> = combine(allIdeas, _ideasFilterState) { ideas, filter ->
        val q = filter.searchQuery.trim().lowercase()
        ideas.filter { idea ->
            val matchesQuery = if (q.isEmpty()) true else {
                idea.title.lowercase().contains(q) ||
                    idea.content.lowercase().contains(q) ||
                    idea.folderName.lowercase().contains(q) ||
                    idea.tagsCsv.lowercase().contains(q) ||
                    idea.entryType.label.lowercase().contains(q)
            }
            val matchesType = filter.entryType == null || idea.entryType == filter.entryType
            val matchesFolder = filter.folderName == null || idea.folderName.equals(filter.folderName, ignoreCase = true)
            val matchesTag = filter.tag == null || idea.tagList().any { it.equals(filter.tag, ignoreCase = true) }
            val matchesPin = !filter.pinnedOnly || idea.isPinned
            matchesQuery && matchesType && matchesFolder && matchesTag && matchesPin
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredSavedItems: StateFlow<List<SavedItemEntity>> = combine(allSavedItems, _savedFilterState) { items, filter ->
        val q = filter.searchQuery.trim().lowercase()
        items.filter { item ->
            val matchesQuery = if (q.isEmpty()) true else {
                item.title.lowercase().contains(q) ||
                    item.url.lowercase().contains(q) ||
                    item.note.lowercase().contains(q) ||
                    item.sharedText.lowercase().contains(q) ||
                    item.categoryName.lowercase().contains(q) ||
                    item.tagsCsv.lowercase().contains(q) ||
                    item.contentType.label.lowercase().contains(q)
            }
            val matchesType = filter.contentType == null || item.contentType == filter.contentType
            val matchesCategory = filter.categoryName == null || item.categoryName.equals(filter.categoryName, ignoreCase = true)
            val matchesTag = filter.tag == null || item.tagList().any { it.equals(filter.tag, ignoreCase = true) }
            val matchesPin = !filter.pinnedOnly || item.isPinned
            val matchesViewed = !filter.unviewedOnly || !item.isViewed
            matchesQuery && matchesType && matchesCategory && matchesTag && matchesPin && matchesViewed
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

    suspend fun countTasksInCategory(categoryId: Long): Int =
        repository.countTasksInCategory(categoryId)

    fun deleteCategory(categoryId: Long) {
        viewModelScope.launch {
            if (_filterState.value.categoryId == categoryId) {
                _filterState.value = _filterState.value.copy(categoryId = null)
            }
            repository.deleteCategory(categoryId)
        }
    }

    fun deleteCategorySafe(categoryId: Long, moveToPersonal: Boolean) {
        viewModelScope.launch {
            if (_filterState.value.categoryId == categoryId) {
                _filterState.value = _filterState.value.copy(categoryId = null)
            }
            repository.deleteCategorySafe(categoryId, moveToPersonal)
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

    fun setColorTheme(theme: AppColorTheme) {
        viewModelScope.launch { preferences.setColorTheme(theme) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferences.setUseDynamicColor(enabled) }
    }

    fun setAutoCleanupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoCleanupEnabled(enabled)
            val updated = preferences.getSettingsOnce()
            val ctx = getApplication<Application>()
            CompletedCleanupScheduler.syncSchedule(ctx, enabled, updated.completedCleanupDuration)
            if (enabled && updated.completedCleanupDuration.retentionMillis != null) {
                CompletedCleanupScheduler.runNow(ctx)
            }
        }
    }

    fun setCompletedCleanupDuration(duration: CompletedCleanupDuration) {
        viewModelScope.launch {
            preferences.setCompletedCleanupDuration(duration)
            val updated = preferences.getSettingsOnce()
            val ctx = getApplication<Application>()
            CompletedCleanupScheduler.syncSchedule(ctx, updated.autoCleanupEnabled, duration)
            if (updated.autoCleanupEnabled && duration.retentionMillis != null) {
                CompletedCleanupScheduler.runNow(ctx)
            }
        }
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

    suspend fun exportBackupZip(outputStream: java.io.OutputStream): Result<BackupExportSummary> =
        backupManager.exportZipToStream(outputStream)

    suspend fun importBackupUri(uri: Uri, replaceExisting: Boolean): Result<RestoreSummary> =
        backupManager.importFromUri(uri, replaceExisting)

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

    // =========================================================================
    // Ideas & Memory
    // =========================================================================

    fun updateIdeasSearchQuery(query: String) {
        _ideasFilterState.value = _ideasFilterState.value.copy(searchQuery = query)
    }

    fun updateIdeasEntryType(type: IdeaCategory?) {
        _ideasFilterState.value = _ideasFilterState.value.copy(entryType = type)
    }

    fun updateIdeasFolder(folder: String?) {
        _ideasFilterState.value = _ideasFilterState.value.copy(folderName = folder)
    }

    fun updateIdeasTag(tag: String?) {
        _ideasFilterState.value = _ideasFilterState.value.copy(tag = tag)
    }

    fun toggleIdeasPinnedOnly() {
        _ideasFilterState.value = _ideasFilterState.value.copy(pinnedOnly = !_ideasFilterState.value.pinnedOnly)
    }

    fun clearIdeasFilters() {
        _ideasFilterState.value = IdeasFilterState()
    }

    fun saveIdea(idea: IdeaMemoryEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveIdea(idea)
            onDone()
        }
    }

    fun saveIdeaWithAttachments(
        idea: IdeaMemoryEntity,
        pendingAttachments: List<IdeaAttachmentEntity>,
        removedAttachmentIds: List<Long>,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveIdeaWithAttachments(
                idea = idea,
                pendingAttachments = pendingAttachments,
                removedAttachmentIds = removedAttachmentIds
            )
            onDone()
        }
    }

    fun removeIdeaAttachment(attachment: IdeaAttachmentEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.removeIdeaAttachment(attachment)
            onDone()
        }
    }

    fun replaceIdeaAttachment(
        oldAttachment: IdeaAttachmentEntity,
        newAttachment: IdeaAttachmentEntity,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.replaceIdeaAttachment(oldAttachment, newAttachment)
            onDone()
        }
    }

    fun toggleIdeaPinned(idea: IdeaMemoryEntity) {
        viewModelScope.launch { repository.toggleIdeaPinned(idea) }
    }

    fun deleteIdea(ideaId: Long) {
        viewModelScope.launch { repository.deleteIdea(ideaId) }
    }

    // =========================================================================
    // Save Anything
    // =========================================================================

    fun updateSavedSearchQuery(query: String) {
        _savedFilterState.value = _savedFilterState.value.copy(searchQuery = query)
    }

    fun updateSavedContentType(type: SavedContentType?) {
        _savedFilterState.value = _savedFilterState.value.copy(contentType = type)
    }

    fun updateSavedCategory(category: String?) {
        _savedFilterState.value = _savedFilterState.value.copy(categoryName = category)
    }

    fun updateSavedTag(tag: String?) {
        _savedFilterState.value = _savedFilterState.value.copy(tag = tag)
    }

    fun toggleSavedPinnedOnly() {
        _savedFilterState.value = _savedFilterState.value.copy(pinnedOnly = !_savedFilterState.value.pinnedOnly)
    }

    fun toggleSavedUnviewedOnly() {
        _savedFilterState.value = _savedFilterState.value.copy(unviewedOnly = !_savedFilterState.value.unviewedOnly)
    }

    fun clearSavedFilters() {
        _savedFilterState.value = SavedFilterState()
    }

    fun saveSavedItem(
        item: SavedItemEntity,
        reminderAtMillis: Long?,
        reminderMode: ReminderMode,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveSavedItemWithOptionalReminder(
                item = item,
                reminderAtMillis = reminderAtMillis,
                reminderMode = reminderMode,
                soundEnabled = soundEnabled,
                vibrationEnabled = vibrationEnabled
            )
            onDone()
        }
    }

    fun cancelSavedItemReminder(item: SavedItemEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.cancelSavedItemReminder(item)
            onDone()
        }
    }

    fun toggleSavedItemPinned(item: SavedItemEntity) {
        viewModelScope.launch { repository.toggleSavedItemPinned(item) }
    }

    fun toggleSavedItemViewed(item: SavedItemEntity) {
        viewModelScope.launch { repository.toggleSavedItemViewed(item) }
    }

    fun deleteSavedItem(item: SavedItemEntity, deleteLinkedReminder: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteSavedItem(item, deleteLinkedReminder)
            onDone()
        }
    }

    fun copySavedItemToIdea(
        item: SavedItemEntity,
        removeFromSaved: Boolean = false,
        deleteLinkedReminder: Boolean = false,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.copySavedItemToIdea(
                item = item,
                removeFromSaved = removeFromSaved,
                deleteLinkedReminder = deleteLinkedReminder
            )
            onDone()
        }
    }

    fun copyIdeaToSavedItem(
        idea: IdeaMemoryEntity,
        removeFromIdeas: Boolean = false,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.copyIdeaToSavedItem(
                idea = idea,
                removeFromIdeas = removeFromIdeas
            )
            onDone()
        }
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
