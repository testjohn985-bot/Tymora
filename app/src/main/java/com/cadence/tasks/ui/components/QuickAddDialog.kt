package com.cadence.tasks.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cadence.tasks.data.local.CategoryEntity
import com.cadence.tasks.data.local.EventEntity
import com.cadence.tasks.data.local.IdeaMemoryEntity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.local.VoiceRecordingEntity
import com.cadence.tasks.data.model.EventType
import com.cadence.tasks.data.model.IdeaCategory
import com.cadence.tasks.data.model.Priority
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.repository.VoiceRecordingUsage
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class QuickAddMode(val label: String) {
    TASK("Task"),
    REMINDER("Reminder"),
    EVENT("Event"),
    IDEA("Idea")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAddDialog(
    categories: List<CategoryEntity>,
    voiceRecordings: List<VoiceRecordingEntity> = emptyList(),
    onSaveVoiceRecording: ((VoiceRecordingEntity, (VoiceRecordingEntity) -> Unit) -> Unit)? = null,
    onRenameVoiceRecording: ((VoiceRecordingEntity, String) -> Unit)? = null,
    onCheckVoiceUsage: (suspend (VoiceRecordingEntity) -> VoiceRecordingUsage)? = null,
    onDeleteVoiceRecording: ((VoiceRecordingEntity) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSaveTask: (TaskEntity) -> Unit,
    onSaveEvent: (EventEntity) -> Unit,
    onSaveIdea: ((IdeaMemoryEntity) -> Unit)? = null,
    onSaveAnythingClick: (() -> Unit)? = null,
    onSmartImportClick: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }

    var selectedMode by remember { mutableStateOf(QuickAddMode.TASK) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var showMoreOptions by remember { mutableStateOf(false) }

    // Task & Reminder specific
    var selectedDateChoice by remember { mutableStateOf<String?>("none") }
    var selectedPriority by remember { mutableStateOf(Priority.MEDIUM) }
    var reminderMode by remember { mutableStateOf(ReminderMode.NOTIFICATION) }
    var reminderHour by remember { mutableIntStateOf(10) }
    var reminderMinute by remember { mutableIntStateOf(0) }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var customSoundUri by remember { mutableStateOf<String?>(null) }
    var customSoundTitle by remember { mutableStateOf<String?>(null) }

    // Event specific
    var eventType by remember { mutableStateOf(EventType.SPECIAL_OCCASION) }

    // Idea specific
    var ideaCategory by remember { mutableStateOf(IdeaCategory.IDEA) }

    var isError by remember { mutableStateOf(false) }

    fun commitSave() {
        val trimmed = title.trim()
        if (trimmed.isBlank()) {
            isError = true
            return
        }

        when (selectedMode) {
            QuickAddMode.TASK -> {
                val targetDate = when (selectedDateChoice) {
                    "today" -> today
                    "tomorrow" -> today.plusDays(1)
                    "next_week" -> today.plusWeeks(1)
                    else -> null
                }
                val dueMillis = targetDate?.atTime(reminderHour, reminderMinute)?.atZone(zone)?.toInstant()?.toEpochMilli()

                val task = TaskEntity(
                    title = trimmed,
                    notes = notes.trim(),
                    dueAtMillis = dueMillis,
                    reminderMode = if (dueMillis != null) reminderMode else ReminderMode.NONE,
                    customSoundUri = if (dueMillis != null) customSoundUri else null,
                    customSoundTitle = if (dueMillis != null) customSoundTitle else null,
                    priority = selectedPriority,
                    categoryId = selectedCategoryId
                )
                onSaveTask(task)
            }
            QuickAddMode.REMINDER -> {
                val targetDate = when (selectedDateChoice) {
                    "tomorrow" -> today.plusDays(1)
                    else -> today
                }
                val triggerMillis = targetDate.atTime(reminderHour, reminderMinute).atZone(zone).toInstant().toEpochMilli()

                val task = TaskEntity(
                    title = trimmed,
                    notes = notes.trim(),
                    dueAtMillis = triggerMillis,
                    reminderMode = reminderMode,
                    customSoundUri = customSoundUri,
                    customSoundTitle = customSoundTitle,
                    priority = selectedPriority,
                    tagsCsv = "Reminder"
                )
                onSaveTask(task)
            }
            QuickAddMode.EVENT -> {
                val targetDate = when (selectedDateChoice) {
                    "tomorrow" -> today.plusDays(1)
                    "next_week" -> today.plusWeeks(1)
                    else -> today
                }
                val eventDateMillis = targetDate.atTime(reminderHour, reminderMinute).atZone(zone).toInstant().toEpochMilli()

                val event = EventEntity(
                    title = trimmed,
                    eventType = eventType,
                    eventDateMillis = eventDateMillis,
                    hasTime = true,
                    description = notes.trim(),
                    reminderMode = reminderMode,
                    customSoundUri = customSoundUri,
                    customSoundTitle = customSoundTitle
                )
                onSaveEvent(event)
            }
            QuickAddMode.IDEA -> {
                if (onSaveIdea != null) {
                    onSaveIdea(
                        IdeaMemoryEntity(
                            title = trimmed,
                            content = notes.trim(),
                            entryType = ideaCategory,
                            folderName = "General"
                        )
                    )
                } else {
                    val noteTask = TaskEntity(
                        title = trimmed,
                        notes = notes.trim(),
                        dueAtMillis = null,
                        reminderMode = ReminderMode.NONE,
                        priority = Priority.LOW,
                        tagsCsv = "Note"
                    )
                    onSaveTask(noteTask)
                }
            }
        }
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Tabs
            SecondaryTabRow(
                selectedTabIndex = selectedMode.ordinal,
                modifier = Modifier.fillMaxWidth()
            ) {
                QuickAddMode.entries.forEach { mode ->
                    Tab(
                        selected = selectedMode == mode,
                        onClick = {
                            selectedMode = mode
                            if (mode == QuickAddMode.REMINDER && selectedDateChoice == "none") {
                                selectedDateChoice = "today"
                            }
                        },
                        text = { Text(mode.label) },
                                icon = {
                                    Icon(
                                        imageVector = when (mode) {
                                            QuickAddMode.TASK -> Icons.Rounded.CheckCircle
                                            QuickAddMode.REMINDER -> Icons.Rounded.Alarm
                                            QuickAddMode.EVENT -> Icons.Rounded.Event
                                            QuickAddMode.IDEA -> Icons.Rounded.Lightbulb
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                    )
                }
            }

            if (onSmartImportClick != null || onSaveAnythingClick != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onSaveAnythingClick != null) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onSaveAnythingClick()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Bookmarks, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Link / Media", maxLines = 1)
                        }
                    }
                    if (onSmartImportClick != null) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onSmartImportClick()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Smart Import", maxLines = 1)
                        }
                    }
                }
            }

            // Title input with integrated instant Save action button
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (it.isNotBlank()) isError = false
                },
                label = {
                    Text(
                        when (selectedMode) {
                            QuickAddMode.TASK -> "Task Title *"
                            QuickAddMode.REMINDER -> "What to remind you of? *"
                            QuickAddMode.EVENT -> "Event or Occasion *"
                            QuickAddMode.IDEA -> "Idea or Memory Title *"
                        }
                    )
                },
                placeholder = {
                    Text(
                        when (selectedMode) {
                            QuickAddMode.TASK -> "e.g. Finish chemistry assignment"
                            QuickAddMode.REMINDER -> "e.g. Call dentist to confirm visit"
                            QuickAddMode.EVENT -> "e.g. Team dinner at Italian bistro"
                            QuickAddMode.IDEA -> "e.g. Business idea or locker code"
                        }
                    )
                },
                isError = isError,
                trailingIcon = {
                    if (title.isNotBlank()) {
                        IconButton(onClick = ::commitSave) {
                            Icon(
                                Icons.Rounded.Send,
                                contentDescription = "Save immediately",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Mode-specific fast pill selectors
            when (selectedMode) {
                QuickAddMode.TASK -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Due Date", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "none" to "No Date",
                                "today" to "Today",
                                "tomorrow" to "Tomorrow",
                                "next_week" to "Next Week"
                            ).forEach { (choice, label) ->
                                FilterChip(
                                    selected = selectedDateChoice == choice,
                                    onClick = { selectedDateChoice = choice },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Priority", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Priority.entries.forEach { prio ->
                                FilterChip(
                                    selected = selectedPriority == prio,
                                    onClick = { selectedPriority = prio },
                                    label = { Text(prio.label) }
                                )
                            }
                        }
                    }
                }

                QuickAddMode.REMINDER -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("When", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "today" to "Today",
                                "tomorrow" to "Tomorrow"
                            ).forEach { (choice, label) ->
                                FilterChip(
                                    selected = selectedDateChoice == choice,
                                    onClick = { selectedDateChoice = choice },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    // Quick time presets
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Time", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                (9 to 0) to "9:00 AM",
                                (14 to 0) to "2:00 PM",
                                (18 to 0) to "6:00 PM",
                                (20 to 0) to "8:00 PM"
                            ).forEach { (pair, label) ->
                                val (h, m) = pair
                                FilterChip(
                                    selected = reminderHour == h && reminderMinute == m,
                                    onClick = {
                                        reminderHour = h
                                        reminderMinute = m
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    // Alert style
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = reminderMode == ReminderMode.NOTIFICATION,
                            onClick = { reminderMode = ReminderMode.NOTIFICATION },
                            label = { Text("Notification") },
                            leadingIcon = { Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        )
                        FilterChip(
                            selected = reminderMode == ReminderMode.ALARM,
                            onClick = { reminderMode = ReminderMode.ALARM },
                            label = { Text("Continuous Alarm") },
                            leadingIcon = { Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        )
                    }
                }

                QuickAddMode.EVENT -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Event Date", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "today" to "Today",
                                "tomorrow" to "Tomorrow",
                                "next_week" to "Next Week"
                            ).forEach { (choice, label) ->
                                FilterChip(
                                    selected = selectedDateChoice == choice,
                                    onClick = { selectedDateChoice = choice },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                EventType.SPECIAL_OCCASION,
                                EventType.ANNIVERSARY,
                                EventType.MEETING,
                                EventType.FAMILY,
                                EventType.MILESTONE
                            ).forEach { type ->
                                FilterChip(
                                    selected = eventType == type,
                                    onClick = { eventType = type },
                                    label = { Text(type.label) }
                                )
                            }
                        }
                    }
                }

                QuickAddMode.IDEA -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IdeaCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = ideaCategory == cat,
                                onClick = { ideaCategory = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Details / Thought") },
                        placeholder = { Text("Write freely—saved to Ideas & Memory with no alerts...") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Optional Details expansion for Task/Reminder/Event
            if (selectedMode != QuickAddMode.IDEA) {
                if (!showMoreOptions) {
                    androidx.compose.material3.TextButton(
                        onClick = { showMoreOptions = true }
                    ) {
                        Text("+ Add optional notes or voice alert")
                    }
                } else {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Additional notes (Optional)") },
                        placeholder = { Text("Extra context, links, or notes...") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val showAlertSound = selectedMode != QuickAddMode.TASK || selectedDateChoice != "none"
                    if (showAlertSound) {
                        SoundPickerControl(
                            label = "Alert Sound / Voice Note (Optional)",
                            currentSoundTitle = customSoundTitle ?: "Default sound",
                            currentSoundUri = customSoundUri,
                            fallbackDefaultTitle = "Default sound",
                            onSoundSelected = { uri, title ->
                                customSoundUri = uri
                                customSoundTitle = title
                            },
                            voiceRecordings = voiceRecordings,
                            onSaveVoiceRecording = onSaveVoiceRecording,
                            onRenameVoiceRecording = onRenameVoiceRecording,
                            onCheckVoiceUsage = onCheckVoiceUsage,
                            onDeleteVoiceRecording = onDeleteVoiceRecording
                        )
                    }
                }
            }

            // Save & Cancel row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                androidx.compose.material3.OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }

                Button(
                    onClick = ::commitSave,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save Immediately", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
