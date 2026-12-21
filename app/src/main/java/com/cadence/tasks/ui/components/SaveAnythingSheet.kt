package com.cadence.tasks.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cadence.tasks.data.local.SavedItemEntity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.model.SavedContentType
import com.cadence.tasks.data.preferences.UserSettings
import com.cadence.tasks.domain.SaveAnythingParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

data class IncomingShareDraft(
    val subject: String = "",
    val text: String = "",
    val imageUri: Uri? = null,
    val nonce: Long = System.nanoTime()
)

private enum class SaveReminderChoice(val label: String) {
    SAVE_ONLY("Save only"),
    REMIND_LATER("Remind later"),
    CUSTOM("Custom date & time")
}

private enum class RemindLaterPreset(val label: String) {
    TWO_HOURS("In 2 hours"),
    TONIGHT("Tonight 8 PM"),
    TOMORROW("Tomorrow 9 AM"),
    WEEKEND("Weekend"),
    NEXT_WEEK("Next week")
}

enum class SaveShareDestination(val label: String) {
    SAVED("Saved Items"),
    IDEA("Ideas"),
    TASK("Tasks")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SaveAnythingSheet(
    existingItem: SavedItemEntity?,
    existingLinkedTask: TaskEntity?,
    incomingShare: IncomingShareDraft?,
    availableCategories: List<String>,
    userSettings: UserSettings,
    onDismiss: () -> Unit,
    onSave: (
        item: SavedItemEntity,
        reminderAtMillis: Long?,
        reminderMode: ReminderMode,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean
    ) -> Unit,
    onSaveAsIdea: ((title: String, content: String, tagsCsv: String, categoryName: String) -> Unit)? = null,
    onSaveAsTask: ((title: String, notes: String, dueAtMillis: Long?, reminderMode: ReminderMode, soundEnabled: Boolean, vibrationEnabled: Boolean) -> Unit)? = null,
    onCancelReminder: ((SavedItemEntity) -> Unit)? = null,
    onDelete: ((SavedItemEntity, Boolean) -> Unit)? = null,
    onOpenUrl: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val zone = remember { ZoneId.systemDefault() }

    val parsedShare = remember(incomingShare?.nonce) {
        incomingShare?.let {
            SaveAnythingParser.parseTextOrUrl(
                subject = it.subject,
                rawText = it.text,
                hasImage = it.imageUri != null
            )
        }
    }

    var url by remember(existingItem?.id, incomingShare?.nonce) {
        mutableStateOf(existingItem?.url ?: parsedShare?.url ?: "")
    }
    var title by remember(existingItem?.id, incomingShare?.nonce) {
        mutableStateOf(existingItem?.title ?: parsedShare?.title ?: "")
    }
    var note by remember(existingItem?.id, incomingShare?.nonce) {
        mutableStateOf(existingItem?.note ?: parsedShare?.note ?: "")
    }
    val sharedText = remember(existingItem?.id, incomingShare?.nonce) {
        existingItem?.sharedText ?: parsedShare?.sharedText ?: ""
    }
    var contentType by remember(existingItem?.id, incomingShare?.nonce) {
        mutableStateOf(existingItem?.contentType ?: parsedShare?.contentType ?: SavedContentType.WEBSITE)
    }
    var userTouchedType by remember(existingItem?.id, incomingShare?.nonce) {
        mutableStateOf(existingItem != null)
    }
    var categoryName by remember(existingItem?.id, incomingShare?.nonce) {
        mutableStateOf(existingItem?.categoryName?.ifBlank { "General" } ?: "General")
    }
    var isPinned by remember(existingItem?.id, incomingShare?.nonce) {
        mutableStateOf(existingItem?.isPinned ?: false)
    }
    var isViewed by remember(existingItem?.id, incomingShare?.nonce) {
        mutableStateOf(existingItem?.isViewed ?: false)
    }
    var thumbnailPath by remember(existingItem?.id, incomingShare?.nonce) {
        mutableStateOf(existingItem?.thumbnailPath)
    }
    var destination by remember(existingItem?.id, incomingShare?.nonce) {
        mutableStateOf(SaveShareDestination.SAVED)
    }

    val tags = remember(existingItem?.id, incomingShare?.nonce) {
        mutableStateListOf<String>().apply {
            existingItem?.tagList()?.let { addAll(it) }
        }
    }
    var newTagInput by remember { mutableStateOf("") }

    // Copy shared image locally into app private storage
    LaunchedEffect(incomingShare?.nonce) {
        val uri = incomingShare?.imageUri
        if (uri != null) {
            val savedPath = withContext(Dispatchers.IO) {
                SaveAnythingParser.persistImageLocally(context, uri)
            }
            if (savedPath != null) {
                thumbnailPath = savedPath
            }
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    SaveAnythingParser.persistImageLocally(context, uri)
                }
                if (savedPath != null) {
                    thumbnailPath = savedPath
                    if (!userTouchedType && url.isBlank()) {
                        contentType = SavedContentType.IMAGE
                    }
                    if (title.isBlank()) {
                        title = "Saved Image"
                    }
                }
            }
        }
    }

    // Reminder setup state
    val hasActiveLinkedReminder = existingLinkedTask != null &&
        !existingLinkedTask.isCompleted &&
        existingLinkedTask.reminderMode != ReminderMode.NONE &&
        existingLinkedTask.effectiveTriggerMillis() != null

    val initialReminderChoice = if (hasActiveLinkedReminder) {
        SaveReminderChoice.CUSTOM
    } else {
        SaveReminderChoice.SAVE_ONLY
    }
    var reminderChoice by remember(existingItem?.id, existingLinkedTask?.id, incomingShare?.nonce) {
        mutableStateOf(initialReminderChoice)
    }
    var remindPreset by remember { mutableStateOf(RemindLaterPreset.TOMORROW) }

    val existingReminderDateTime = existingLinkedTask?.effectiveTriggerMillis()?.let {
        Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime()
    } ?: LocalDateTime.now(zone).plusDays(1).withHour(9).withMinute(0)

    var customDate by remember(existingItem?.id, existingLinkedTask?.id) {
        mutableStateOf(existingReminderDateTime.toLocalDate())
    }
    var customTime by remember(existingItem?.id, existingLinkedTask?.id) {
        mutableStateOf(existingReminderDateTime.toLocalTime())
    }
    var reminderMode by remember(existingItem?.id, existingLinkedTask?.id) {
        mutableStateOf(
            existingLinkedTask?.reminderMode?.takeIf { it != ReminderMode.NONE }
                ?: ReminderMode.NOTIFICATION
        )
    }
    var soundEnabled by remember(existingItem?.id, existingLinkedTask?.id) {
        mutableStateOf(existingLinkedTask?.soundEnabled ?: userSettings.defaultSoundEnabled)
    }
    var vibrationEnabled by remember(existingItem?.id, existingLinkedTask?.id) {
        mutableStateOf(existingLinkedTask?.vibrationEnabled ?: userSettings.defaultVibrationEnabled)
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val mergedCategories = remember(availableCategories, categoryName) {
        (listOf("General", "Watch Later", "Read Later", "Inspiration", "Learning") + availableCategories + listOf(categoryName))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
    }

    val thumbnailBitmap = remember(thumbnailPath) {
        thumbnailPath?.let { path ->
            val file = File(path)
            if (file.exists()) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
            } else null
        }
    }

    fun computeReminderMillis(): Long? {
        val nowZdt = LocalDateTime.now(zone)
        return when (reminderChoice) {
            SaveReminderChoice.SAVE_ONLY -> null
            SaveReminderChoice.REMIND_LATER -> {
                val target = when (remindPreset) {
                    RemindLaterPreset.TWO_HOURS -> nowZdt.plusHours(2)
                    RemindLaterPreset.TONIGHT -> {
                        val tonight = nowZdt.toLocalDate().atTime(20, 0)
                        if (tonight.isAfter(nowZdt)) tonight else nowZdt.toLocalDate().plusDays(1).atTime(20, 0)
                    }
                    RemindLaterPreset.TOMORROW -> nowZdt.toLocalDate().plusDays(1).atTime(9, 0)
                    RemindLaterPreset.WEEKEND -> {
                        val sat = nowZdt.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.SATURDAY))
                        sat.atTime(10, 0)
                    }
                    RemindLaterPreset.NEXT_WEEK -> nowZdt.toLocalDate().plusWeeks(1).atTime(9, 0)
                }
                target.atZone(zone).toInstant().toEpochMilli()
            }
            SaveReminderChoice.CUSTOM -> {
                LocalDateTime.of(customDate, customTime).atZone(zone).toInstant().toEpochMilli()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (incomingShare != null) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = when {
                            incomingShare != null -> "Save to Tymora"
                            existingItem != null -> "Edit Saved Item"
                            else -> "Save Anything"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (existingItem != null && onDelete != null) {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete saved item",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (incomingShare != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Detected ${contentType.label} content from Share menu. Choose where to save it below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (existingItem == null && (onSaveAsIdea != null || onSaveAsTask != null)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Save To",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SaveShareDestination.entries.forEach { dest ->
                            val enabled = when (dest) {
                                SaveShareDestination.SAVED -> true
                                SaveShareDestination.IDEA -> onSaveAsIdea != null
                                SaveShareDestination.TASK -> onSaveAsTask != null
                            }
                            if (enabled) {
                                FilterChip(
                                    selected = destination == dest,
                                    onClick = { destination = dest },
                                    label = { Text(dest.label) }
                                )
                            }
                        }
                    }
                }
            }

            // URL / Link Input
            OutlinedTextField(
                value = url,
                onValueChange = { input ->
                    url = input
                    validationError = null
                    val extractedUrl = SaveAnythingParser.extractFirstUrl(input)
                    if (!userTouchedType && extractedUrl.isNotBlank()) {
                        contentType = SaveAnythingParser.detectContentType(
                            url = extractedUrl,
                            hasImage = thumbnailPath != null
                        )
                    }
                    if (title.isBlank() && extractedUrl.isNotBlank()) {
                        title = SaveAnythingParser.fallbackTitle(extractedUrl, contentType)
                    }
                },
                label = { Text("URL / Link (Optional)") },
                placeholder = { Text("Paste YouTube, Instagram, or website URL...") },
                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                trailingIcon = {
                    if (SaveAnythingParser.isValidWebUrl(url) && onOpenUrl != null) {
                        IconButton(onClick = { onOpenUrl(SaveAnythingParser.normalizeUrl(url)) }) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = "Open URL")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Title Input
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    validationError = null
                },
                label = { Text("Title *") },
                placeholder = { Text("Give this video, reel, quote, or note a title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Description / Personal Note
            OutlinedTextField(
                value = note,
                onValueChange = {
                    note = it
                    validationError = null
                },
                label = { Text("Description / Personal Note") },
                placeholder = { Text("Paste a quote, summary, or why you saved this...") },
                minLines = 3,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )

            // Content Type Picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Content Type",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SavedContentType.entries.forEach { type ->
                        FilterChip(
                            selected = contentType == type,
                            onClick = {
                                contentType = type
                                userTouchedType = true
                            },
                            label = { Text(type.label) }
                        )
                    }
                }
            }

            // Image / Thumbnail Preview & Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Image / Thumbnail (Offline)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            imagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (thumbnailBitmap == null) "Attach Image" else "Change Image")
                    }
                }

                if (thumbnailBitmap != null) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            bitmap = thumbnailBitmap,
                            contentDescription = "Saved image preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        IconButton(
                            onClick = { thumbnailPath = null },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove image",
                                    modifier = Modifier.padding(4.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Optional Reminder Section
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = if (reminderChoice == SaveReminderChoice.SAVE_ONLY) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (reminderChoice == SaveReminderChoice.SAVE_ONLY) {
                                    Icons.Rounded.NotificationsOff
                                } else {
                                    Icons.Rounded.NotificationsActive
                                },
                                contentDescription = null,
                                tint = if (reminderChoice == SaveReminderChoice.SAVE_ONLY) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Optional Reminder",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (hasActiveLinkedReminder && existingItem != null && onCancelReminder != null) {
                            TextButton(
                                onClick = {
                                    reminderChoice = SaveReminderChoice.SAVE_ONLY
                                    onCancelReminder(existingItem)
                                }
                            ) {
                                Text("Cancel Reminder", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SaveReminderChoice.entries.forEach { choice ->
                            FilterChip(
                                selected = reminderChoice == choice,
                                onClick = { reminderChoice = choice },
                                label = { Text(choice.label) }
                            )
                        }
                    }

                    if (reminderChoice == SaveReminderChoice.SAVE_ONLY) {
                        Text(
                            text = "Saves directly to your Save Anything library with zero tasks, alarms, or notifications.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        if (reminderChoice == SaveReminderChoice.REMIND_LATER) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                RemindLaterPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = remindPreset == preset,
                                        onClick = { remindPreset = preset },
                                        label = { Text(preset.label) }
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showDatePicker = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(customDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy")))
                                }
                                OutlinedButton(
                                    onClick = { showTimePicker = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(customTime.format(DateTimeFormatter.ofPattern("h:mm a")))
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = reminderMode == ReminderMode.NOTIFICATION,
                                onClick = { reminderMode = ReminderMode.NOTIFICATION },
                                label = { Text("Notification") },
                                leadingIcon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            )
                            FilterChip(
                                selected = reminderMode == ReminderMode.ALARM,
                                onClick = { reminderMode = ReminderMode.ALARM },
                                label = { Text("Continuous Alarm") },
                                leadingIcon = { Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Sound", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = soundEnabled, onCheckedChange = { soundEnabled = it })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Vibration", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = vibrationEnabled, onCheckedChange = { vibrationEnabled = it })
                        }
                    }
                }
            }

            // Category & Tags
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { showNewCategoryDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Custom")
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    mergedCategories.forEach { cat ->
                        FilterChip(
                            selected = categoryName.equals(cat, ignoreCase = true),
                            onClick = { categoryName = cat },
                            label = { Text(cat) },
                            leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tags",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newTagInput,
                        onValueChange = { newTagInput = it },
                        placeholder = { Text("Add tag (e.g. coding, workout)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val clean = newTagInput.trim().replace(",", "")
                            if (clean.isNotEmpty() && tags.none { it.equals(clean, ignoreCase = true) }) {
                                tags.add(clean)
                                newTagInput = ""
                            }
                        }
                    ) {
                        Text("Add")
                    }
                }
                if (tags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        tags.forEach { tag ->
                            FilterChip(
                                selected = true,
                                onClick = { tags.remove(tag) },
                                label = { Text("#$tag") },
                                trailingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove tag", modifier = Modifier.size(14.dp))
                                }
                            )
                        }
                    }
                }
            }

            // Pin & Viewed toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Pin to top", style = MaterialTheme.typography.bodyLarge)
                }
                Switch(checked = isPinned, onCheckedChange = { isPinned = it })
            }

            if (existingItem != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Marked as viewed / completed", style = MaterialTheme.typography.bodyLarge)
                    }
                    Switch(checked = isViewed, onCheckedChange = { isViewed = it })
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val normalizedUrl = if (url.isNotBlank()) SaveAnythingParser.normalizeUrl(url) else ""
                        if (normalizedUrl.isBlank() && title.isBlank() && note.isBlank() && thumbnailPath == null) {
                            validationError = "Add a URL, title, note, or image before saving."
                            return@Button
                        }
                        val resolvedTitle = title.trim()
                            .ifBlank {
                                if (normalizedUrl.isNotBlank()) {
                                    SaveAnythingParser.fallbackTitle(normalizedUrl, contentType)
                                } else {
                                    note.trim().lineSequence().firstOrNull { it.isNotBlank() }?.take(90)
                                        ?: if (thumbnailPath != null) "Saved Image" else "Saved Item"
                                }
                            }

                        val reminderAt = computeReminderMillis()
                        val effectiveMode = if (reminderAt != null) reminderMode else ReminderMode.NONE
                        val combinedContent = buildString {
                            if (normalizedUrl.isNotBlank()) append(normalizedUrl)
                            if (note.isNotBlank()) {
                                if (isNotEmpty()) append("\n\n")
                                append(note.trim())
                            } else if (sharedText.isNotBlank() && isEmpty()) {
                                append(sharedText.trim())
                            }
                        }

                        when {
                            existingItem == null && destination == SaveShareDestination.IDEA && onSaveAsIdea != null -> {
                                onSaveAsIdea(
                                    resolvedTitle,
                                    combinedContent,
                                    tags.joinToString(","),
                                    categoryName.trim().ifBlank { "General" }
                                )
                            }
                            existingItem == null && destination == SaveShareDestination.TASK && onSaveAsTask != null -> {
                                onSaveAsTask(
                                    resolvedTitle,
                                    combinedContent,
                                    reminderAt,
                                    effectiveMode,
                                    soundEnabled,
                                    vibrationEnabled
                                )
                            }
                            else -> {
                                onSave(
                                    SavedItemEntity(
                                        id = existingItem?.id ?: 0L,
                                        title = resolvedTitle,
                                        url = normalizedUrl,
                                        note = note.trim(),
                                        sharedText = sharedText,
                                        contentType = contentType,
                                        categoryName = categoryName.trim().ifBlank { "General" },
                                        tagsCsv = tags.joinToString(","),
                                        thumbnailPath = thumbnailPath,
                                        isPinned = isPinned,
                                        isViewed = isViewed,
                                        linkedTaskId = existingItem?.linkedTaskId,
                                        createdAtMillis = existingItem?.createdAtMillis ?: System.currentTimeMillis(),
                                        updatedAtMillis = System.currentTimeMillis()
                                    ),
                                    reminderAt,
                                    effectiveMode,
                                    soundEnabled,
                                    vibrationEnabled
                                )
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(100.dp)
                ) {
                    Text(
                        text = when {
                            existingItem == null && destination == SaveShareDestination.IDEA -> "Save to Ideas"
                            existingItem == null && destination == SaveShareDestination.TASK -> "Create Task"
                            reminderChoice == SaveReminderChoice.SAVE_ONLY -> "Save Only"
                            else -> "Save & Remind"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = customDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            customDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val is24Hour = android.text.format.DateFormat.is24HourFormat(androidx.compose.ui.platform.LocalContext.current)
        val timePickerState = rememberTimePickerState(
            initialHour = customTime.hour,
            initialMinute = customTime.minute,
            is24Hour = is24Hour
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Reminder Time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        customTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                        showTimePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }

    if (showNewCategoryDialog) {
        var customCat by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCategoryDialog = false },
            title = { Text("Custom Category") },
            text = {
                OutlinedTextField(
                    value = customCat,
                    onValueChange = { customCat = it },
                    label = { Text("Category name") },
                    placeholder = { Text("e.g. Tutorials, Design, Recipes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = customCat.trim()
                        if (clean.isNotEmpty()) {
                            categoryName = clean
                        }
                        showNewCategoryDialog = false
                    }
                ) { Text("Use") }
            },
            dismissButton = {
                TextButton(onClick = { showNewCategoryDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm && existingItem != null && onDelete != null) {
        val hasLinked = existingItem.linkedTaskId != null
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete saved item?") },
            text = {
                Text(
                    if (hasLinked) {
                        "\"${existingItem.title}\" has a linked reminder. Delete the saved item and cancel its reminder too, or keep the reminder?"
                    } else {
                        "\"${existingItem.title}\" will be permanently deleted from Save Anything."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existingItem, true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (hasLinked) "Delete Both" else "Delete")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("Cancel")
                    }
                    if (hasLinked) {
                        TextButton(
                            onClick = {
                                showDeleteConfirm = false
                                onDelete(existingItem, false)
                            }
                        ) {
                            Text("Keep Reminder")
                        }
                    }
                }
            }
        )
    }
}
