package com.cadence.tasks.data.backup

import android.content.Context
import android.net.Uri
import com.cadence.tasks.data.local.CadenceDao
import com.cadence.tasks.data.local.CategoryEntity
import com.cadence.tasks.data.local.CompletionHistoryEntity
import com.cadence.tasks.data.local.EventEntity
import com.cadence.tasks.data.local.IdeaAttachmentEntity
import com.cadence.tasks.data.local.IdeaAttachmentHelper
import com.cadence.tasks.data.local.IdeaMemoryEntity
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.SavedItemEntity
import com.cadence.tasks.data.local.SubtaskEntity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.local.VoiceRecordingEntity
import com.cadence.tasks.data.cleanup.CompletedCleanupScheduler
import com.cadence.tasks.data.model.AppColorTheme
import com.cadence.tasks.data.model.AttachmentType
import com.cadence.tasks.data.model.CompletedCleanupDuration
import com.cadence.tasks.data.model.EventType
import com.cadence.tasks.data.model.IdeaCategory
import com.cadence.tasks.data.model.PersistentNotificationBehavior
import com.cadence.tasks.data.model.PersistentNotificationScope
import com.cadence.tasks.data.model.Priority
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.model.SavedContentType
import com.cadence.tasks.data.model.ThemeMode
import com.cadence.tasks.data.model.WidgetContentMode
import com.cadence.tasks.data.model.WidgetLayoutDensity
import com.cadence.tasks.data.model.WidgetThemeMode
import com.cadence.tasks.data.model.WidgetTimeScope
import com.cadence.tasks.data.preferences.UserPreferencesRepository
import com.cadence.tasks.data.preferences.UserSettings
import com.cadence.tasks.data.repository.TaskRepository
import com.cadence.tasks.widget.WidgetConfig
import com.cadence.tasks.widget.WidgetPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class CadenceBackup(
    val schemaVersion: Int = 6,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val categories: List<BackupCategory> = emptyList(),
    val tasks: List<BackupTask> = emptyList(),
    val history: List<BackupHistory> = emptyList(),
    val people: List<BackupPerson> = emptyList(),
    val events: List<BackupEvent> = emptyList(),
    val ideasMemory: List<BackupIdeaMemory> = emptyList(),
    val ideaAttachments: List<BackupIdeaAttachment> = emptyList(),
    val savedItems: List<BackupSavedItem> = emptyList(),
    val voiceRecordings: List<BackupVoiceRecording> = emptyList(),
    val widgetPreferences: Map<String, BackupWidgetConfig> = emptyMap(),
    val preferences: BackupPreferences = BackupPreferences()
)

@Serializable
data class BackupCategory(
    val id: Long,
    val name: String,
    val colorHex: Long,
    val sortOrder: Int = 0
)

@Serializable
data class BackupSubtask(
    val title: String,
    val isDone: Boolean = false,
    val sortOrder: Int = 0
)

@Serializable
data class BackupTask(
    val id: Long = 0,
    val title: String,
    val notes: String = "",
    val dueAtMillis: Long? = null,
    val reminderMode: ReminderMode = ReminderMode.NONE,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val customSoundUri: String? = null,
    val customSoundTitle: String? = null,
    val recurrenceType: RecurrenceType = RecurrenceType.NONE,
    val recurrenceInterval: Int = 1,
    val recurrenceDaysMask: Int = 0,
    val priority: Priority = Priority.MEDIUM,
    val categoryId: Long? = null,
    val tagsCsv: String = "",
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val snoozedUntilMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val subtasks: List<BackupSubtask> = emptyList()
)

@Serializable
data class BackupHistory(
    val title: String,
    val categoryName: String,
    val priority: Priority = Priority.MEDIUM,
    val completedAtMillis: Long
)

@Serializable
data class BackupPerson(
    val id: Long = 0,
    val name: String,
    val relationship: String = "Friend",
    val birthMonth: Int? = null,
    val birthDay: Int? = null,
    val birthYear: Int? = null,
    val profilePictureUri: String? = null,
    val notes: String = "",
    val giftIdeas: String = "",
    val advanceReminderDays: Int = 0,
    val reminderTimeHour: Int = 9,
    val reminderTimeMinute: Int = 0,
    val reminderMode: ReminderMode = ReminderMode.NOTIFICATION,
    val customSoundUri: String? = null,
    val customSoundTitle: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val avatarArchiveEntry: String? = null
)

@Serializable
data class BackupEvent(
    val id: Long = 0,
    val title: String,
    val eventType: EventType = EventType.SPECIAL_OCCASION,
    val personId: Long? = null,
    val eventDateMillis: Long,
    val hasTime: Boolean = false,
    val description: String = "",
    val recurrenceType: RecurrenceType = RecurrenceType.NONE,
    val reminderMode: ReminderMode = ReminderMode.NOTIFICATION,
    val advanceReminderDays: Int = 0,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val customSoundUri: String? = null,
    val customSoundTitle: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class BackupPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorTheme: AppColorTheme = AppColorTheme.DEFAULT,
    val useDynamicColor: Boolean = false,
    val defaultSnoozeMinutes: Int = 10,
    val defaultSoundEnabled: Boolean = true,
    val defaultVibrationEnabled: Boolean = true,
    val defaultAlarmSoundUri: String? = null,
    val defaultAlarmSoundTitle: String = "System default alarm",
    val persistentNotificationsEnabled: Boolean = false,
    val persistentNotificationScope: PersistentNotificationScope = PersistentNotificationScope.ALL_TASKS,
    val persistentNotificationBehavior: PersistentNotificationBehavior = PersistentNotificationBehavior.STICKY_ONGOING,
    val autoCleanupEnabled: Boolean = false,
    val completedCleanupDuration: CompletedCleanupDuration = CompletedCleanupDuration.THIRTY_DAYS
)

@Serializable
data class BackupIdeaMemory(
    val id: Long = 0,
    val title: String,
    val content: String = "",
    val entryType: IdeaCategory = IdeaCategory.IDEA,
    val folderName: String = "General",
    val tagsCsv: String = "",
    val isPinned: Boolean = false,
    val sourceSavedItemId: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class BackupIdeaAttachment(
    val ideaId: Long,
    val attachmentType: AttachmentType = AttachmentType.DOCUMENT,
    val fileName: String,
    val fileExtension: String = "",
    val mimeType: String = "application/octet-stream",
    val fileSizeBytes: Long = 0L,
    val localPath: String? = null,
    val sourceUri: String? = null,
    val thumbnailPath: String? = null,
    val durationMillis: Long = 0L,
    val isManagedLocally: Boolean = true,
    val contentSignature: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val archiveEntry: String? = null,
    val thumbnailArchiveEntry: String? = null
)

@Serializable
data class BackupSavedItem(
    val id: Long = 0,
    val title: String,
    val url: String = "",
    val note: String = "",
    val sharedText: String = "",
    val contentType: SavedContentType = SavedContentType.OTHER,
    val categoryName: String = "General",
    val tagsCsv: String = "",
    val thumbnailPath: String? = null,
    val isPinned: Boolean = false,
    val isViewed: Boolean = false,
    val linkedTaskId: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val thumbnailArchiveEntry: String? = null
)

@Serializable
data class BackupVoiceRecording(
    val id: Long = 0,
    val title: String,
    val filePath: String,
    val durationMillis: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val archiveEntry: String? = null
)

@Serializable
data class BackupWidgetConfig(
    val contentMode: WidgetContentMode = WidgetContentMode.ALL,
    val timeScope: WidgetTimeScope = WidgetTimeScope.TODAY,
    val themeMode: WidgetThemeMode = WidgetThemeMode.DARK,
    val layoutDensity: WidgetLayoutDensity = WidgetLayoutDensity.DETAILED
)

data class BackupExportSummary(
    val tasksCount: Int = 0,
    val ideasCount: Int = 0,
    val savedItemsCount: Int = 0,
    val attachmentsBundled: Int = 0,
    val voiceRecordingsBundled: Int = 0,
    val savedMediaBundled: Int = 0,
    val avatarsBundled: Int = 0,
    val missingFilesSkipped: Int = 0
)

data class RestoreSummary(
    val categoriesRestored: Int,
    val tasksRestored: Int,
    val historyRestored: Int,
    val peopleRestored: Int = 0,
    val eventsRestored: Int = 0,
    val ideasRestored: Int = 0,
    val savedItemsRestored: Int = 0,
    val attachmentsRestored: Int = 0,
    val voiceRecordingsRestored: Int = 0,
    val savedMediaRestored: Int = 0,
    val avatarsRestored: Int = 0,
    val duplicatesSkipped: Int = 0,
    val missingFilesCount: Int = 0,
    val widgetPrefsRestored: Boolean = false,
    val sourceSchemaVersion: Int = 6
)

class BackupManager(
    private val context: Context,
    private val dao: CadenceDao,
    private val preferences: UserPreferencesRepository,
    private val repository: TaskRepository
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private companion object {
        const val MANIFEST_ENTRY = "backup.json"
        const val ATTACHMENTS_ENTRY_PREFIX = "idea_attachments/"
        const val THUMBS_ENTRY_PREFIX = "idea_thumbnails/"
        const val VOICE_ENTRY_PREFIX = "voice_recordings/"
        const val SAVED_MEDIA_ENTRY_PREFIX = "saved_media/"
        const val PERSON_AVATARS_ENTRY_PREFIX = "person_avatars/"

        const val VOICE_DIR_NAME = "voice_recordings"
        const val SAVED_MEDIA_DIR_NAME = "saved_media"
        const val PERSON_AVATARS_DIR_NAME = "person_avatars"
    }

    private data class ExportBundle(
        val payload: CadenceBackup,
        val entriesToPack: Map<String, File>,
        val savedMediaBundled: Int,
        val avatarsBundled: Int,
        val missingFiles: Int
    )

    private suspend fun buildBackupPayload(
        includeArchiveEntries: Boolean
    ): ExportBundle {
        val categories = dao.getAllCategoriesOnce()
        val tasks = dao.getAllTasksWithDetailsOnce()
        val history = dao.getAllCompletionHistoryOnce()
        val people = dao.getAllPeopleOnce()
        val events = dao.getAllEventsOnce()
        val ideas = dao.getAllIdeasOnce()
        val ideaAttachments = dao.getAllIdeaAttachmentsOnce()
        val savedItems = dao.getAllSavedItemsOnce()
        val voiceRecordings = dao.getAllVoiceRecordingsOnce()
        val settings = preferences.getSettingsOnce()
        val widgetConfigs = WidgetPreferences.exportAllConfigs(context)

        val entriesToPack = linkedMapOf<String, File>()
        val savedMediaDir = File(context.filesDir, SAVED_MEDIA_DIR_NAME)
        val personAvatarsDir = File(context.filesDir, PERSON_AVATARS_DIR_NAME)
        var missingFiles = 0
        var savedMediaBundled = 0
        var avatarsBundled = 0

        val backupAttachments = ideaAttachments.mapIndexed { idx, att ->
            var archiveEntry: String? = null
            var thumbArchiveEntry: String? = null

            if (includeArchiveEntries) {
                val localFile = att.localPath?.let { File(it) }
                if (localFile != null && localFile.exists() && localFile.isFile) {
                    val safeName = sanitizeEntryName(localFile.name, "att_${idx}")
                    val entryName = "${ATTACHMENTS_ENTRY_PREFIX}${idx}_${safeName}"
                    entriesToPack[entryName] = localFile
                    archiveEntry = entryName
                } else if (att.isManagedLocally && !att.localPath.isNullOrBlank()) {
                    missingFiles++
                }

                val thumbFile = att.thumbnailPath?.let { File(it) }
                if (thumbFile != null && thumbFile.exists() && thumbFile.isFile) {
                    val safeThumb = sanitizeEntryName(thumbFile.name, "thumb_${idx}.jpg")
                    val entryName = "${THUMBS_ENTRY_PREFIX}${idx}_${safeThumb}"
                    entriesToPack[entryName] = thumbFile
                    thumbArchiveEntry = entryName
                }
            }

            BackupIdeaAttachment(
                ideaId = att.ideaId,
                attachmentType = att.attachmentType,
                fileName = att.fileName,
                fileExtension = att.fileExtension,
                mimeType = att.mimeType,
                fileSizeBytes = att.fileSizeBytes,
                localPath = att.localPath,
                sourceUri = att.sourceUri,
                thumbnailPath = att.thumbnailPath,
                durationMillis = att.durationMillis,
                isManagedLocally = att.isManagedLocally,
                contentSignature = att.contentSignature,
                createdAtMillis = att.createdAtMillis,
                archiveEntry = archiveEntry,
                thumbnailArchiveEntry = thumbArchiveEntry
            )
        }

        val backupVoiceRecordings = voiceRecordings.mapIndexed { idx, rec ->
            var archiveEntry: String? = null
            if (includeArchiveEntries) {
                val file = File(rec.filePath)
                if (file.exists() && file.isFile) {
                    val safeName = sanitizeEntryName(file.name, "voice_${idx}.m4a")
                    val entryName = "${VOICE_ENTRY_PREFIX}${idx}_${safeName}"
                    entriesToPack[entryName] = file
                    archiveEntry = entryName
                } else {
                    missingFiles++
                }
            }
            BackupVoiceRecording(
                id = rec.id,
                title = rec.title,
                filePath = rec.filePath,
                durationMillis = rec.durationMillis,
                createdAtMillis = rec.createdAtMillis,
                archiveEntry = archiveEntry
            )
        }

        val backupPeople = people.mapIndexed { idx, person ->
            var avatarArchiveEntry: String? = null
            if (includeArchiveEntries) {
                val localAvatar = resolveLocalFileIfNotExternalUri(person.profilePictureUri)
                if (localAvatar != null && isManagedUnder(localAvatar, personAvatarsDir)) {
                    if (localAvatar.exists() && localAvatar.isFile) {
                        val safeName = sanitizeEntryName(localAvatar.name, "avatar_${idx}.jpg")
                        val entryName = "${PERSON_AVATARS_ENTRY_PREFIX}${idx}_${safeName}"
                        entriesToPack[entryName] = localAvatar
                        avatarArchiveEntry = entryName
                        avatarsBundled++
                    } else {
                        missingFiles++
                    }
                }
            }
            BackupPerson(
                id = person.id,
                name = person.name,
                relationship = person.relationship,
                birthMonth = person.birthMonth,
                birthDay = person.birthDay,
                birthYear = person.birthYear,
                profilePictureUri = person.profilePictureUri,
                notes = person.notes,
                giftIdeas = person.giftIdeas,
                advanceReminderDays = person.advanceReminderDays,
                reminderTimeHour = person.reminderTimeHour,
                reminderTimeMinute = person.reminderTimeMinute,
                reminderMode = person.reminderMode,
                customSoundUri = person.customSoundUri,
                customSoundTitle = person.customSoundTitle,
                createdAtMillis = person.createdAtMillis,
                avatarArchiveEntry = avatarArchiveEntry
            )
        }

        val backupSavedItems = savedItems.mapIndexed { idx, saved ->
            var thumbArchiveEntry: String? = null
            if (includeArchiveEntries) {
                val localThumb = resolveLocalFileIfNotExternalUri(saved.thumbnailPath)
                if (localThumb != null && isManagedUnder(localThumb, savedMediaDir)) {
                    if (localThumb.exists() && localThumb.isFile) {
                        val safeName = sanitizeEntryName(localThumb.name, "saved_${idx}.jpg")
                        val entryName = "${SAVED_MEDIA_ENTRY_PREFIX}${idx}_${safeName}"
                        entriesToPack[entryName] = localThumb
                        thumbArchiveEntry = entryName
                        savedMediaBundled++
                    } else {
                        missingFiles++
                    }
                }
            }
            BackupSavedItem(
                id = saved.id,
                title = saved.title,
                url = saved.url,
                note = saved.note,
                sharedText = saved.sharedText,
                contentType = saved.contentType,
                categoryName = saved.categoryName,
                tagsCsv = saved.tagsCsv,
                thumbnailPath = saved.thumbnailPath,
                isPinned = saved.isPinned,
                isViewed = saved.isViewed,
                linkedTaskId = saved.linkedTaskId,
                createdAtMillis = saved.createdAtMillis,
                updatedAtMillis = saved.updatedAtMillis,
                thumbnailArchiveEntry = thumbArchiveEntry
            )
        }

        val payload = CadenceBackup(
            schemaVersion = 6,
            exportedAtMillis = System.currentTimeMillis(),
            categories = categories.map {
                BackupCategory(
                    id = it.id,
                    name = it.name,
                    colorHex = it.colorHex,
                    sortOrder = it.sortOrder
                )
            },
            tasks = tasks.map { details ->
                val t = details.task
                BackupTask(
                    id = t.id,
                    title = t.title,
                    notes = t.notes,
                    dueAtMillis = t.dueAtMillis,
                    reminderMode = t.reminderMode,
                    soundEnabled = t.soundEnabled,
                    vibrationEnabled = t.vibrationEnabled,
                    customSoundUri = t.customSoundUri,
                    customSoundTitle = t.customSoundTitle,
                    recurrenceType = t.recurrenceType,
                    recurrenceInterval = t.recurrenceInterval,
                    recurrenceDaysMask = t.recurrenceDaysMask,
                    priority = t.priority,
                    categoryId = t.categoryId,
                    tagsCsv = t.tagsCsv,
                    isCompleted = t.isCompleted,
                    completedAtMillis = t.completedAtMillis,
                    snoozedUntilMillis = t.snoozedUntilMillis,
                    createdAtMillis = t.createdAtMillis,
                    updatedAtMillis = t.updatedAtMillis,
                    subtasks = details.sortedSubtasks.map { s ->
                        BackupSubtask(
                            title = s.title,
                            isDone = s.isDone,
                            sortOrder = s.sortOrder
                        )
                    }
                )
            },
            history = history.map {
                BackupHistory(
                    title = it.title,
                    categoryName = it.categoryName,
                    priority = it.priority,
                    completedAtMillis = it.completedAtMillis
                )
            },
            people = backupPeople,
            events = events.map {
                BackupEvent(
                    id = it.id,
                    title = it.title,
                    eventType = it.eventType,
                    personId = it.personId,
                    eventDateMillis = it.eventDateMillis,
                    hasTime = it.hasTime,
                    description = it.description,
                    recurrenceType = it.recurrenceType,
                    reminderMode = it.reminderMode,
                    advanceReminderDays = it.advanceReminderDays,
                    soundEnabled = it.soundEnabled,
                    vibrationEnabled = it.vibrationEnabled,
                    customSoundUri = it.customSoundUri,
                    customSoundTitle = it.customSoundTitle,
                    createdAtMillis = it.createdAtMillis
                )
            },
            ideasMemory = ideas.map {
                BackupIdeaMemory(
                    id = it.id,
                    title = it.title,
                    content = it.content,
                    entryType = it.entryType,
                    folderName = it.folderName,
                    tagsCsv = it.tagsCsv,
                    isPinned = it.isPinned,
                    sourceSavedItemId = it.sourceSavedItemId,
                    createdAtMillis = it.createdAtMillis,
                    updatedAtMillis = it.updatedAtMillis
                )
            },
            ideaAttachments = backupAttachments,
            savedItems = backupSavedItems,
            voiceRecordings = backupVoiceRecordings,
            widgetPreferences = widgetConfigs.mapValues { (_, cfg) ->
                BackupWidgetConfig(
                    contentMode = cfg.contentMode,
                    timeScope = cfg.timeScope,
                    themeMode = cfg.themeMode,
                    layoutDensity = cfg.layoutDensity
                )
            },
            preferences = BackupPreferences(
                themeMode = settings.themeMode,
                colorTheme = settings.colorTheme,
                useDynamicColor = settings.useDynamicColor,
                defaultSnoozeMinutes = settings.defaultSnoozeMinutes,
                defaultSoundEnabled = settings.defaultSoundEnabled,
                defaultVibrationEnabled = settings.defaultVibrationEnabled,
                defaultAlarmSoundUri = settings.defaultAlarmSoundUri,
                defaultAlarmSoundTitle = settings.defaultAlarmSoundTitle,
                persistentNotificationsEnabled = settings.persistentNotificationsEnabled,
                persistentNotificationScope = settings.persistentNotificationScope,
                persistentNotificationBehavior = settings.persistentNotificationBehavior,
                autoCleanupEnabled = settings.autoCleanupEnabled,
                completedCleanupDuration = settings.completedCleanupDuration
            )
        )

        return ExportBundle(
            payload = payload,
            entriesToPack = entriesToPack,
            savedMediaBundled = savedMediaBundled,
            avatarsBundled = avatarsBundled,
            missingFiles = missingFiles
        )
    }

    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        json.encodeToString(buildBackupPayload(includeArchiveEntries = false).payload)
    }

    suspend fun exportZipToStream(outputStream: OutputStream): Result<BackupExportSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bundle = buildBackupPayload(includeArchiveEntries = true)
                val manifestJson = json.encodeToString(bundle.payload)
                val buffer = ByteArray(16 * 1024)

                ZipOutputStream(outputStream).use { zos ->
                    zos.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                    zos.write(manifestJson.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    bundle.entriesToPack.forEach { (entryName, file) ->
                        if (file.exists() && file.isFile) {
                            zos.putNextEntry(ZipEntry(entryName))
                            file.inputStream().use { input ->
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read <= 0) break
                                    zos.write(buffer, 0, read)
                                }
                            }
                            zos.closeEntry()
                        }
                    }
                    zos.finish()
                }

                BackupExportSummary(
                    tasksCount = bundle.payload.tasks.size,
                    ideasCount = bundle.payload.ideasMemory.size,
                    savedItemsCount = bundle.payload.savedItems.size,
                    attachmentsBundled = bundle.payload.ideaAttachments.count { it.archiveEntry != null },
                    voiceRecordingsBundled = bundle.payload.voiceRecordings.count { it.archiveEntry != null },
                    savedMediaBundled = bundle.savedMediaBundled,
                    avatarsBundled = bundle.avatarsBundled,
                    missingFilesSkipped = bundle.missingFiles
                )
            }
        }

    suspend fun importFromUri(uri: Uri, replaceExisting: Boolean): Result<RestoreSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val header = ByteArray(4)
                val headerRead = resolver.openInputStream(uri)?.use { it.read(header) }
                    ?: error("Unable to open selected backup file")

                val isZip = headerRead >= 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()
                if (isZip) {
                    importZipUri(uri, replaceExisting).getOrThrow()
                } else {
                    val rawJson = resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Unable to read selected backup file")
                    restoreFromParsedBackup(
                        backup = json.decodeFromString<CadenceBackup>(rawJson),
                        extractedFiles = emptyMap(),
                        replaceExisting = replaceExisting
                    )
                }
            }
        }

    suspend fun importJson(rawJson: String, replaceExisting: Boolean): Result<RestoreSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val backup = json.decodeFromString<CadenceBackup>(rawJson)
                restoreFromParsedBackup(
                    backup = backup,
                    extractedFiles = emptyMap(),
                    replaceExisting = replaceExisting
                )
            }
        }

    private suspend fun importZipUri(uri: Uri, replaceExisting: Boolean): Result<RestoreSummary> {
        val tempRoot = File(context.cacheDir, "backup_restore_${UUID.randomUUID().toString().take(8)}").apply {
            mkdirs()
        }
        return runCatching {
            val extractedFiles = mutableMapOf<String, File>()
            var manifestJson: String? = null
            val buffer = ByteArray(16 * 1024)
            val canonicalRootPrefix = tempRoot.canonicalPath + File.separator

            context.contentResolver.openInputStream(uri)?.use { rawIn ->
                ZipInputStream(BufferedInputStream(rawIn)).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        val name = entry.name.replace('\\', '/')
                        val hasTraversalSegment = name.split('/').any { it == ".." }
                        if (entry.isDirectory || name.startsWith("/") || hasTraversalSegment) {
                            zis.closeEntry()
                            continue
                        }
                        if (name == MANIFEST_ENTRY) {
                            manifestJson = zis.readBytes().toString(Charsets.UTF_8)
                        } else {
                            val outFile = File(tempRoot, name)
                            if (!outFile.canonicalPath.startsWith(canonicalRootPrefix)) {
                                zis.closeEntry()
                                continue
                            }
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos ->
                                while (true) {
                                    val read = zis.read(buffer)
                                    if (read <= 0) break
                                    fos.write(buffer, 0, read)
                                }
                            }
                            extractedFiles[name] = outFile
                        }
                        zis.closeEntry()
                    }
                }
            } ?: error("Unable to open backup archive")

            val jsonText = manifestJson ?: error("Backup archive is missing backup.json manifest")
            val backup = json.decodeFromString<CadenceBackup>(jsonText)
            restoreFromParsedBackup(
                backup = backup,
                extractedFiles = extractedFiles,
                replaceExisting = replaceExisting
            )
        }.also {
            runCatching { tempRoot.deleteRecursively() }
        }
    }

    private suspend fun restoreFromParsedBackup(
        backup: CadenceBackup,
        extractedFiles: Map<String, File>,
        replaceExisting: Boolean
    ): RestoreSummary {
        val voiceDir = File(context.filesDir, VOICE_DIR_NAME).apply { mkdirs() }
        val savedMediaDir = File(context.filesDir, SAVED_MEDIA_DIR_NAME).apply { mkdirs() }
        val personAvatarsDir = File(context.filesDir, PERSON_AVATARS_DIR_NAME).apply { mkdirs() }

        var missingFilesCount = 0
        var duplicatesSkipped = 0
        var categoriesRestored = 0
        var voiceRestored = 0
        var peopleRestored = 0
        var eventsRestored = 0
        var tasksRestored = 0
        var savedItemsRestored = 0
        var ideasRestored = 0
        var attachmentsRestored = 0
        var historyRestored = 0
        var savedMediaRestored = 0
        var avatarsRestored = 0

        if (replaceExisting) {
            val existingTasks = dao.getAllTasksWithDetailsOnce()
            existingTasks.forEach { repository.alarmScheduler.cancelTask(it.task.id) }
            val existingPeople = dao.getAllPeopleOnce()
            existingPeople.forEach { repository.alarmScheduler.cancelPersonBirthday(it.id) }
            val existingEvents = dao.getAllEventsOnce()
            existingEvents.forEach { repository.alarmScheduler.cancelEvent(it.id) }

            val oldAttachments = dao.getAllIdeaAttachmentsOnce()
            val oldVoice = dao.getAllVoiceRecordingsOnce()
            val oldSaved = dao.getAllSavedItemsOnce()

            dao.deleteAllSavedItems()
            dao.deleteAllIdeaAttachments()
            dao.deleteAllIdeas()
            dao.deleteAllTasks()
            dao.deleteAllCategories()
            dao.clearCompletionHistory()
            dao.deleteAllEvents()
            dao.deleteAllPeople()
            dao.deleteAllVoiceRecordings()

            oldAttachments.forEach { IdeaAttachmentHelper.deleteAttachmentFiles(context, it) }
            oldVoice.forEach { rec -> deleteIfManaged(File(rec.filePath), voiceDir) }
            oldSaved.forEach { s ->
                resolveLocalFileIfNotExternalUri(s.thumbnailPath)?.let { deleteIfManaged(it, savedMediaDir) }
            }
            existingPeople.forEach { p ->
                resolveLocalFileIfNotExternalUri(p.profilePictureUri)?.let { deleteIfManaged(it, personAvatarsDir) }
            }
        }

        // Load existing records for safe Merge deduplication (empty in Replace mode)
        val existingVoice = if (replaceExisting) mutableListOf() else dao.getAllVoiceRecordingsOnce().toMutableList()
        val existingCategories = if (replaceExisting) mutableListOf() else dao.getAllCategoriesOnce().toMutableList()
        val existingPeople = if (replaceExisting) mutableListOf() else dao.getAllPeopleOnce().toMutableList()
        val existingEvents = if (replaceExisting) mutableListOf() else dao.getAllEventsOnce().toMutableList()
        val existingTasks = if (replaceExisting) mutableListOf() else dao.getAllTasksWithDetailsOnce().map { it.task }.toMutableList()
        val existingSavedItems = if (replaceExisting) mutableListOf() else dao.getAllSavedItemsOnce().toMutableList()
        val existingIdeas = if (replaceExisting) mutableListOf() else dao.getAllIdeasOnce().toMutableList()
        val existingAttachments = if (replaceExisting) mutableListOf() else dao.getAllIdeaAttachmentsOnce().toMutableList()
        val existingHistory = if (replaceExisting) mutableListOf() else dao.getAllCompletionHistoryOnce().toMutableList()

        // 1. Voice Recordings (restored first so customSoundUri references remap cleanly)
        val voiceUriRemap = mutableMapOf<String, String>()
        backup.voiceRecordings.forEach { bv ->
            val oldUri = Uri.fromFile(File(bv.filePath)).toString()
            val normTitle = normText(bv.title)
            val matched = if (!replaceExisting) {
                existingVoice.firstOrNull { ex ->
                    normText(ex.title) == normTitle &&
                        ex.durationMillis == bv.durationMillis &&
                        ex.createdAtMillis == bv.createdAtMillis
                }
            } else null

            if (matched != null) {
                val existingUri = Uri.fromFile(File(matched.filePath)).toString()
                voiceUriRemap[oldUri] = existingUri
                voiceUriRemap[bv.filePath] = existingUri
                duplicatesSkipped++
                return@forEach
            }

            val sourceExtracted = bv.archiveEntry?.let { extractedFiles[it] }
            val finalPath = if (sourceExtracted != null && sourceExtracted.exists()) {
                val safeName = sanitizeEntryName(File(bv.filePath).name, "voice_${System.currentTimeMillis()}.m4a")
                val destFile = File(voiceDir, "restored_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}_$safeName")
                sourceExtracted.copyTo(destFile, overwrite = true)
                destFile.absolutePath
            } else if (File(bv.filePath).exists()) {
                bv.filePath
            } else {
                missingFilesCount++
                bv.filePath
            }
            val newUri = Uri.fromFile(File(finalPath)).toString()
            voiceUriRemap[oldUri] = newUri
            voiceUriRemap[bv.filePath] = newUri

            val entity = VoiceRecordingEntity(
                title = bv.title,
                filePath = finalPath,
                durationMillis = bv.durationMillis,
                createdAtMillis = bv.createdAtMillis
            )
            val newId = dao.insertVoiceRecording(entity)
            existingVoice.add(entity.copy(id = newId))
            voiceRestored++
        }

        fun remapSoundUri(uri: String?): String? {
            if (uri.isNullOrBlank()) return uri
            return voiceUriRemap[uri] ?: uri
        }

        // 2. Categories (case-insensitive name match in Merge mode)
        val categoryIdMap = mutableMapOf<Long, Long>()
        backup.categories.forEach { cat ->
            val match = if (!replaceExisting) {
                existingCategories.firstOrNull { normText(it.name) == normText(cat.name) }
            } else null
            val newId = if (match != null) {
                duplicatesSkipped++
                match.id
            } else {
                val entity = CategoryEntity(
                    name = cat.name,
                    colorHex = cat.colorHex,
                    sortOrder = cat.sortOrder
                )
                val insertedId = dao.insertCategory(entity)
                existingCategories.add(entity.copy(id = insertedId))
                categoriesRestored++
                insertedId
            }
            categoryIdMap[cat.id] = newId
        }

        // 3. People (exact match on name + relationship + birthday + createdAtMillis)
        val personIdMap = mutableMapOf<Long, Long>()
        backup.people.forEach { bp ->
            val matched = if (!replaceExisting) {
                existingPeople.firstOrNull { ex ->
                    normText(ex.name) == normText(bp.name) &&
                        normText(ex.relationship) == normText(bp.relationship) &&
                        ex.birthMonth == bp.birthMonth &&
                        ex.birthDay == bp.birthDay &&
                        ex.birthYear == bp.birthYear &&
                        ex.createdAtMillis == bp.createdAtMillis
                }
            } else null

            if (matched != null) {
                if (bp.id != 0L) personIdMap[bp.id] = matched.id
                duplicatesSkipped++
                return@forEach
            }

            val restoredAvatarUri: String? = restoreManagedMediaRef(
                originalRef = bp.profilePictureUri,
                archiveEntry = bp.avatarArchiveEntry,
                extractedFiles = extractedFiles,
                targetDir = personAvatarsDir,
                fallbackPrefix = "avatar",
                onExtracted = { avatarsRestored++ },
                onMissing = { missingFilesCount++ }
            )

            val entity = PersonEntity(
                name = bp.name,
                relationship = bp.relationship,
                birthMonth = bp.birthMonth,
                birthDay = bp.birthDay,
                birthYear = bp.birthYear,
                profilePictureUri = restoredAvatarUri,
                notes = bp.notes,
                giftIdeas = bp.giftIdeas,
                advanceReminderDays = bp.advanceReminderDays,
                reminderTimeHour = bp.reminderTimeHour,
                reminderTimeMinute = bp.reminderTimeMinute,
                reminderMode = bp.reminderMode,
                customSoundUri = remapSoundUri(bp.customSoundUri),
                customSoundTitle = bp.customSoundTitle,
                createdAtMillis = bp.createdAtMillis
            )
            val newPersonId = dao.insertPerson(entity)
            existingPeople.add(entity.copy(id = newPersonId))
            if (bp.id != 0L) personIdMap[bp.id] = newPersonId
            peopleRestored++
        }

        // 4. Events (exact match on title + type + date + hasTime + mapped person + createdAtMillis)
        backup.events.forEach { be ->
            val mappedPersonId = be.personId?.let { personIdMap[it] }
            val matched = if (!replaceExisting) {
                existingEvents.firstOrNull { ex ->
                    normText(ex.title) == normText(be.title) &&
                        ex.eventType == be.eventType &&
                        ex.eventDateMillis == be.eventDateMillis &&
                        ex.hasTime == be.hasTime &&
                        ex.personId == mappedPersonId &&
                        ex.createdAtMillis == be.createdAtMillis
                }
            } else null

            if (matched != null) {
                duplicatesSkipped++
                return@forEach
            }

            val entity = EventEntity(
                title = be.title,
                eventType = be.eventType,
                personId = mappedPersonId,
                eventDateMillis = be.eventDateMillis,
                hasTime = be.hasTime,
                description = be.description,
                recurrenceType = be.recurrenceType,
                reminderMode = be.reminderMode,
                advanceReminderDays = be.advanceReminderDays,
                soundEnabled = be.soundEnabled,
                vibrationEnabled = be.vibrationEnabled,
                customSoundUri = remapSoundUri(be.customSoundUri),
                customSoundTitle = be.customSoundTitle,
                createdAtMillis = be.createdAtMillis
            )
            val newEventId = dao.insertEvent(entity)
            existingEvents.add(entity.copy(id = newEventId))
            eventsRestored++
        }

        // 5. Tasks & Subtasks (exact match on title + notes + due + recurrence + mapped category + createdAtMillis)
        val taskIdMap = mutableMapOf<Long, Long>()
        backup.tasks.forEach { bt ->
            val mappedCategoryId = bt.categoryId?.let { categoryIdMap[it] }
            val matched = if (!replaceExisting) {
                existingTasks.firstOrNull { ex ->
                    normText(ex.title) == normText(bt.title) &&
                        ex.notes.trim() == bt.notes.trim() &&
                        ex.dueAtMillis == bt.dueAtMillis &&
                        ex.recurrenceType == bt.recurrenceType &&
                        ex.recurrenceInterval == bt.recurrenceInterval &&
                        ex.recurrenceDaysMask == bt.recurrenceDaysMask &&
                        ex.categoryId == mappedCategoryId &&
                        ex.createdAtMillis == bt.createdAtMillis
                }
            } else null

            if (matched != null) {
                if (bt.id != 0L) taskIdMap[bt.id] = matched.id
                duplicatesSkipped++
                return@forEach
            }

            val entity = TaskEntity(
                title = bt.title,
                notes = bt.notes,
                dueAtMillis = bt.dueAtMillis,
                reminderMode = bt.reminderMode,
                soundEnabled = bt.soundEnabled,
                vibrationEnabled = bt.vibrationEnabled,
                customSoundUri = remapSoundUri(bt.customSoundUri),
                customSoundTitle = bt.customSoundTitle,
                recurrenceType = bt.recurrenceType,
                recurrenceInterval = bt.recurrenceInterval,
                recurrenceDaysMask = bt.recurrenceDaysMask,
                priority = bt.priority,
                categoryId = mappedCategoryId,
                tagsCsv = bt.tagsCsv,
                isCompleted = bt.isCompleted,
                completedAtMillis = bt.completedAtMillis,
                snoozedUntilMillis = bt.snoozedUntilMillis,
                createdAtMillis = bt.createdAtMillis,
                updatedAtMillis = bt.updatedAtMillis
            )
            val insertedTaskId = dao.insertTask(entity)
            existingTasks.add(entity.copy(id = insertedTaskId))
            if (bt.id != 0L) taskIdMap[bt.id] = insertedTaskId
            if (bt.subtasks.isNotEmpty()) {
                dao.insertSubtasks(
                    bt.subtasks.mapIndexed { idx, sub ->
                        SubtaskEntity(
                            taskId = insertedTaskId,
                            title = sub.title,
                            isDone = sub.isDone,
                            sortOrder = idx
                        )
                    }
                )
            }
            tasksRestored++
        }

        // 6. Saved Items (before Ideas so sourceSavedItemId remaps cleanly)
        val savedItemIdMap = mutableMapOf<Long, Long>()
        backup.savedItems.forEach { bs ->
            val mappedTaskId = bs.linkedTaskId?.let { taskIdMap[it] }
            val matched = if (!replaceExisting) {
                existingSavedItems.firstOrNull { ex ->
                    normText(ex.title) == normText(bs.title) &&
                        ex.url.trim() == bs.url.trim() &&
                        ex.note.trim() == bs.note.trim() &&
                        ex.sharedText.trim() == bs.sharedText.trim() &&
                        ex.contentType == bs.contentType &&
                        normText(ex.categoryName) == normText(bs.categoryName) &&
                        ex.createdAtMillis == bs.createdAtMillis
                }
            } else null

            if (matched != null) {
                if (bs.id != 0L) savedItemIdMap[bs.id] = matched.id
                duplicatesSkipped++
                return@forEach
            }

            val restoredThumbPath: String? = restoreManagedMediaRef(
                originalRef = bs.thumbnailPath,
                archiveEntry = bs.thumbnailArchiveEntry,
                extractedFiles = extractedFiles,
                targetDir = savedMediaDir,
                fallbackPrefix = "saved",
                onExtracted = { savedMediaRestored++ },
                onMissing = { missingFilesCount++ }
            )

            val entity = SavedItemEntity(
                title = bs.title,
                url = bs.url,
                note = bs.note,
                sharedText = bs.sharedText,
                contentType = bs.contentType,
                categoryName = bs.categoryName,
                tagsCsv = bs.tagsCsv,
                thumbnailPath = restoredThumbPath,
                isPinned = bs.isPinned,
                isViewed = bs.isViewed,
                linkedTaskId = mappedTaskId,
                createdAtMillis = bs.createdAtMillis,
                updatedAtMillis = bs.updatedAtMillis
            )
            val newSavedId = dao.insertSavedItem(entity)
            existingSavedItems.add(entity.copy(id = newSavedId))
            if (bs.id != 0L) savedItemIdMap[bs.id] = newSavedId
            savedItemsRestored++
        }

        // 7. Ideas & Memory (preserving sourceSavedItemId!)
        val ideaIdMap = mutableMapOf<Long, Long>()
        backup.ideasMemory.forEach { bi ->
            val mappedSourceSavedId = bi.sourceSavedItemId?.let { savedItemIdMap[it] }
            val matched = if (!replaceExisting) {
                existingIdeas.firstOrNull { ex ->
                    normText(ex.title) == normText(bi.title) &&
                        ex.content.trim() == bi.content.trim() &&
                        ex.entryType == bi.entryType &&
                        normText(ex.folderName) == normText(bi.folderName) &&
                        ex.sourceSavedItemId == mappedSourceSavedId &&
                        ex.createdAtMillis == bi.createdAtMillis
                }
            } else null

            if (matched != null) {
                if (bi.id != 0L) ideaIdMap[bi.id] = matched.id
                duplicatesSkipped++
                return@forEach
            }

            val entity = IdeaMemoryEntity(
                title = bi.title,
                content = bi.content,
                entryType = bi.entryType,
                folderName = bi.folderName,
                tagsCsv = bi.tagsCsv,
                isPinned = bi.isPinned,
                sourceSavedItemId = mappedSourceSavedId,
                createdAtMillis = bi.createdAtMillis,
                updatedAtMillis = bi.updatedAtMillis
            )
            val insertedIdeaId = dao.insertIdea(entity)
            existingIdeas.add(entity.copy(id = insertedIdeaId))
            if (bi.id != 0L) ideaIdMap[bi.id] = insertedIdeaId
            ideasRestored++
        }

        // 8. Idea Attachments (deduplicated per mapped ideaId using contentSignature or exact metadata)
        val attachmentRoot = IdeaAttachmentHelper.rootDir(context)
        backup.ideaAttachments.forEach { ba ->
            val mappedIdeaId = ideaIdMap[ba.ideaId] ?: return@forEach

            val isDuplicate = if (!replaceExisting) {
                existingAttachments.any { ex ->
                    ex.ideaId == mappedIdeaId && (
                        (ba.contentSignature.isNotBlank() && ex.contentSignature == ba.contentSignature) ||
                            (ba.contentSignature.isBlank() &&
                                ex.attachmentType == ba.attachmentType &&
                                normText(ex.fileName) == normText(ba.fileName) &&
                                ex.fileSizeBytes == ba.fileSizeBytes &&
                                ex.createdAtMillis == ba.createdAtMillis)
                        )
                }
            } else false

            if (isDuplicate) {
                duplicatesSkipped++
                return@forEach
            }

            val restoredLocalPath: String? = run {
                val extracted = ba.archiveEntry?.let { extractedFiles[it] }
                if (extracted != null && extracted.exists()) {
                    val subDirName = when (ba.attachmentType) {
                        AttachmentType.PHOTO -> "photos"
                        AttachmentType.VIDEO -> "videos"
                        AttachmentType.AUDIO -> "audio"
                        AttachmentType.DOCUMENT -> "docs"
                    }
                    val targetDir = File(attachmentRoot, subDirName).apply { mkdirs() }
                    val safeName = sanitizeEntryName(ba.fileName, "att_${System.currentTimeMillis()}")
                    val destFile = File(targetDir, "restored_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}_$safeName")
                    extracted.copyTo(destFile, overwrite = true)
                    destFile.absolutePath
                } else {
                    val oldPath = ba.localPath
                    if (!oldPath.isNullOrBlank() && File(oldPath).exists()) {
                        oldPath
                    } else {
                        if (ba.isManagedLocally && !oldPath.isNullOrBlank()) {
                            missingFilesCount++
                        }
                        oldPath
                    }
                }
            }

            val restoredThumbPath: String? = run {
                val extractedThumb = ba.thumbnailArchiveEntry?.let { extractedFiles[it] }
                if (extractedThumb != null && extractedThumb.exists()) {
                    val thumbDir = File(attachmentRoot, "thumbs").apply { mkdirs() }
                    val destThumb = File(thumbDir, "rthumb_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
                    extractedThumb.copyTo(destThumb, overwrite = true)
                    destThumb.absolutePath
                } else {
                    ba.thumbnailPath?.takeIf { File(it).exists() }
                }
            }

            val entity = IdeaAttachmentEntity(
                ideaId = mappedIdeaId,
                attachmentType = ba.attachmentType,
                fileName = ba.fileName,
                fileExtension = ba.fileExtension,
                mimeType = ba.mimeType,
                fileSizeBytes = ba.fileSizeBytes,
                localPath = restoredLocalPath,
                sourceUri = ba.sourceUri,
                thumbnailPath = restoredThumbPath,
                durationMillis = ba.durationMillis,
                isManagedLocally = ba.isManagedLocally,
                contentSignature = ba.contentSignature,
                createdAtMillis = ba.createdAtMillis
            )
            val insertedAttId = dao.insertIdeaAttachment(entity)
            existingAttachments.add(entity.copy(id = insertedAttId))
            attachmentsRestored++
        }

        // 9. Completion history (exact match on title + category + priority + completedAtMillis)
        val historyToInsert = mutableListOf<CompletionHistoryEntity>()
        backup.history.forEach { bh ->
            val dup = if (!replaceExisting) {
                existingHistory.any { ex ->
                    normText(ex.title) == normText(bh.title) &&
                        normText(ex.categoryName) == normText(bh.categoryName) &&
                        ex.priority == bh.priority &&
                        ex.completedAtMillis == bh.completedAtMillis
                }
            } else false
            if (dup) {
                duplicatesSkipped++
            } else {
                val entity = CompletionHistoryEntity(
                    taskId = null,
                    title = bh.title,
                    categoryName = bh.categoryName,
                    priority = bh.priority,
                    completedAtMillis = bh.completedAtMillis
                )
                historyToInsert.add(entity)
                existingHistory.add(entity)
            }
        }
        if (historyToInsert.isNotEmpty()) {
            dao.insertCompletionHistories(historyToInsert)
            historyRestored = historyToInsert.size
        }

        // 10. App preferences (remapping default alarm sound URI if it was a voice recording)
        preferences.applyBackupSettings(
            UserSettings(
                themeMode = backup.preferences.themeMode,
                colorTheme = backup.preferences.colorTheme,
                useDynamicColor = backup.preferences.useDynamicColor,
                defaultSnoozeMinutes = backup.preferences.defaultSnoozeMinutes,
                defaultSoundEnabled = backup.preferences.defaultSoundEnabled,
                defaultVibrationEnabled = backup.preferences.defaultVibrationEnabled,
                defaultAlarmSoundUri = remapSoundUri(backup.preferences.defaultAlarmSoundUri),
                defaultAlarmSoundTitle = backup.preferences.defaultAlarmSoundTitle,
                persistentNotificationsEnabled = backup.preferences.persistentNotificationsEnabled,
                persistentNotificationScope = backup.preferences.persistentNotificationScope,
                persistentNotificationBehavior = backup.preferences.persistentNotificationBehavior,
                autoCleanupEnabled = backup.preferences.autoCleanupEnabled,
                completedCleanupDuration = backup.preferences.completedCleanupDuration
            )
        )
        CompletedCleanupScheduler.syncSchedule(
            context = context,
            enabled = backup.preferences.autoCleanupEnabled,
            duration = backup.preferences.completedCleanupDuration
        )

        // 11. Widget preferences
        val widgetPrefsRestored = backup.widgetPreferences.isNotEmpty()
        if (widgetPrefsRestored) {
            WidgetPreferences.importAllConfigs(
                context = context,
                configs = backup.widgetPreferences.mapValues { (_, bc) ->
                    WidgetConfig(
                        contentMode = bc.contentMode,
                        timeScope = bc.timeScope,
                        themeMode = bc.themeMode,
                        layoutDensity = bc.layoutDensity
                    )
                },
                replaceExisting = replaceExisting
            )
        }

        repository.rescheduleAllActiveReminders()

        return RestoreSummary(
            categoriesRestored = categoriesRestored,
            tasksRestored = tasksRestored,
            historyRestored = historyRestored,
            peopleRestored = peopleRestored,
            eventsRestored = eventsRestored,
            ideasRestored = ideasRestored,
            savedItemsRestored = savedItemsRestored,
            attachmentsRestored = attachmentsRestored,
            voiceRecordingsRestored = voiceRestored,
            savedMediaRestored = savedMediaRestored,
            avatarsRestored = avatarsRestored,
            duplicatesSkipped = duplicatesSkipped,
            missingFilesCount = missingFilesCount,
            widgetPrefsRestored = widgetPrefsRestored,
            sourceSchemaVersion = backup.schemaVersion
        )
    }

    private fun restoreManagedMediaRef(
        originalRef: String?,
        archiveEntry: String?,
        extractedFiles: Map<String, File>,
        targetDir: File,
        fallbackPrefix: String,
        onExtracted: () -> Unit,
        onMissing: () -> Unit
    ): String? {
        val extracted = archiveEntry?.let { extractedFiles[it] }
        if (extracted != null && extracted.exists()) {
            val origName = resolveLocalFileIfNotExternalUri(originalRef)?.name
                ?: "${fallbackPrefix}_${System.currentTimeMillis()}.jpg"
            val safeName = sanitizeEntryName(origName, "${fallbackPrefix}_${System.currentTimeMillis()}.jpg")
            val destFile = File(
                targetDir,
                "restored_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}_$safeName"
            )
            extracted.copyTo(destFile, overwrite = true)
            onExtracted()
            return destFile.absolutePath
        }
        if (originalRef.isNullOrBlank()) return null
        if (isExternalUri(originalRef)) {
            // Preserve external content:// or http(s):// URIs untouched
            return originalRef
        }
        val localFile = resolveLocalFileIfNotExternalUri(originalRef)
        if (localFile != null && localFile.exists()) {
            return originalRef
        }
        onMissing()
        return originalRef
    }

    private fun isExternalUri(raw: String): Boolean {
        val lower = raw.trim().lowercase(Locale.ROOT)
        return lower.startsWith("content://") ||
            lower.startsWith("http://") ||
            lower.startsWith("https://")
    }

    private fun resolveLocalFileIfNotExternalUri(raw: String?): File? {
        if (raw.isNullOrBlank()) return null
        if (isExternalUri(raw)) return null
        val trimmed = raw.trim()
        return if (trimmed.lowercase(Locale.ROOT).startsWith("file://")) {
            runCatching { Uri.parse(trimmed).path?.let { File(it) } }.getOrNull()
        } else {
            File(trimmed)
        }
    }

    private fun isManagedUnder(file: File, dir: File): Boolean {
        return runCatching {
            val rootPrefix = dir.canonicalPath + File.separator
            file.canonicalPath.startsWith(rootPrefix)
        }.getOrDefault(false)
    }

    private fun deleteIfManaged(file: File, dir: File) {
        runCatching {
            if (file.exists() && isManagedUnder(file, dir)) {
                file.delete()
            }
        }
    }

    private fun normText(raw: String): String =
        raw.trim().lowercase(Locale.ROOT)

    private fun sanitizeEntryName(raw: String, fallback: String): String {
        val clean = raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").trim('_', '.')
        return clean.ifBlank { fallback }.take(80)
    }
}
