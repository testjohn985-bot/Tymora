package com.cadence.tasks.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cadence.tasks.data.local.CategoryEntity
import com.cadence.tasks.data.local.SubtaskEntity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.local.TaskWithDetails
import com.cadence.tasks.data.local.VoiceRecordingEntity
import com.cadence.tasks.data.model.Priority
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.preferences.UserSettings
import com.cadence.tasks.data.repository.VoiceRecordingUsage
import com.cadence.tasks.domain.RecurrenceCalculator
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    existingTask: TaskWithDetails?,
    initialDate: LocalDate? = null,
    prefillTitle: String? = null,
    prefillNotes: String? = null,
    categories: List<CategoryEntity>,
    userSettings: UserSettings,
    voiceRecordings: List<VoiceRecordingEntity> = emptyList(),
    onSaveVoiceRecording: ((VoiceRecordingEntity, (VoiceRecordingEntity) -> Unit) -> Unit)? = null,
    onRenameVoiceRecording: ((VoiceRecordingEntity, String) -> Unit)? = null,
    onCheckVoiceUsage: (suspend (VoiceRecordingEntity) -> VoiceRecordingUsage)? = null,
    onDeleteVoiceRecording: ((VoiceRecordingEntity) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (TaskEntity, List<SubtaskEntity>) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
    onCreateCategory: (String, Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val zone = ZoneId.systemDefault()

    val existing = existingTask?.task
    var title by remember { mutableStateOf(existing?.title ?: prefillTitle.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes ?: prefillNotes.orEmpty()) }

    val initialDateTime = existing?.dueAtMillis?.let {
        Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime()
    } ?: initialDate?.atTime(9, 0)

    var selectedDate by remember { mutableStateOf(initialDateTime?.toLocalDate()) }
    var selectedTime by remember { mutableStateOf(initialDateTime?.toLocalTime() ?: LocalTime.of(9, 0)) }
    var hasTime by remember { mutableStateOf(existing?.dueAtMillis != null || initialDate != null) }

    var reminderMode by remember { mutableStateOf(existing?.reminderMode ?: ReminderMode.NONE) }
    var soundEnabled by remember { mutableStateOf(existing?.soundEnabled ?: userSettings.defaultSoundEnabled) }
    var vibrationEnabled by remember { mutableStateOf(existing?.vibrationEnabled ?: userSettings.defaultVibrationEnabled) }
    var customSoundUri by remember { mutableStateOf(existing?.customSoundUri) }
    var customSoundTitle by remember { mutableStateOf(existing?.customSoundTitle) }

    var recurrenceType by remember { mutableStateOf(existing?.recurrenceType ?: RecurrenceType.NONE) }
    var recurrenceIntervalText by remember { mutableStateOf((existing?.recurrenceInterval ?: 1).toString()) }
    var recurrenceDaysMask by remember { mutableIntStateOf(existing?.recurrenceDaysMask ?: 0) }

    var priority by remember { mutableStateOf(existing?.priority ?: Priority.MEDIUM) }
    var selectedCategoryId by remember { mutableStateOf(existing?.categoryId) }

    val tags = remember {
        mutableStateListOf<String>().apply {
            existing?.tagList()?.let { addAll(it) }
        }
    }
    var newTagInput by remember { mutableStateOf("") }

    val subtasks = remember {
        mutableStateListOf<SubtaskEntity>().apply {
            existingTask?.sortedSubtasks?.let { addAll(it) }
        }
    }
    var newSubtaskInput by remember { mutableStateOf("") }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showNewCategoryDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "New Task" else "Edit Task",
                    style = MaterialTheme.typography.titleLarge
                )
                if (existing != null && onDelete != null) {
                    IconButton(onClick = { onDelete(existing.id) }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete task",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Task title") },
                placeholder = { Text("e.g., Take evening medication") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            // Date & Time Section
            Text("Schedule", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { showDatePicker = true }) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        selectedDate?.format(DateTimeFormatter.ofPattern("EEE, MMM d")) ?: "Pick Date"
                    )
                }

                if (selectedDate != null) {
                    OutlinedButton(onClick = { showTimePicker = true }) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(selectedTime.format(DateTimeFormatter.ofPattern("h:mm a")))
                    }
                }

                FilterChip(
                    selected = selectedDate == LocalDate.now(zone),
                    onClick = {
                        selectedDate = LocalDate.now(zone)
                        hasTime = true
                    },
                    label = { Text("Today") }
                )
                FilterChip(
                    selected = selectedDate == LocalDate.now(zone).plusDays(1),
                    onClick = {
                        selectedDate = LocalDate.now(zone).plusDays(1)
                        hasTime = true
                    },
                    label = { Text("Tomorrow") }
                )
                if (selectedDate != null) {
                    TextButton(onClick = {
                        selectedDate = null
                        hasTime = false
                        reminderMode = ReminderMode.NONE
                    }) {
                        Text("Clear")
                    }
                }
            }

            // Reminder Mode Section
            Text("Reminder Mode", style = MaterialTheme.typography.titleMedium)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val modes = listOf(
                    Triple(ReminderMode.NONE, "Task Only", Icons.Rounded.NotificationsOff),
                    Triple(ReminderMode.NOTIFICATION, "Notify", Icons.Rounded.NotificationsActive),
                    Triple(ReminderMode.ALARM, "Alarm", Icons.Rounded.Alarm)
                )
                modes.forEachIndexed { index, (mode, label, icon) ->
                    SegmentedButton(
                        selected = reminderMode == mode,
                        onClick = {
                            reminderMode = mode
                            if (mode != ReminderMode.NONE && selectedDate == null) {
                                val nextHour = LocalDateTime.now(zone).plusHours(1).withMinute(0).withSecond(0)
                                selectedDate = nextHour.toLocalDate()
                                selectedTime = nextHour.toLocalTime()
                                hasTime = true
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }

            if (reminderMode != ReminderMode.NONE) {
                Text(
                    text = if (reminderMode == ReminderMode.ALARM) {
                        "Rings continuously with a full-screen alarm until dismissed or snoozed."
                    } else {
                        "Triggers an Android notification at the scheduled time even when closed."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sound", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = soundEnabled, onCheckedChange = { soundEnabled = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Vibration", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = vibrationEnabled, onCheckedChange = { vibrationEnabled = it })
                }

                if (soundEnabled) {
                    val defaultTitle = if (reminderMode == ReminderMode.ALARM) {
                        "App default (${userSettings.defaultAlarmSoundTitle})"
                    } else {
                        "Default notification sound"
                    }
                    SoundPickerControl(
                        label = if (reminderMode == ReminderMode.ALARM) "Alarm Sound / Voice Note" else "Reminder Sound / Voice Note",
                        currentSoundTitle = customSoundTitle ?: defaultTitle,
                        currentSoundUri = customSoundUri ?: if (reminderMode == ReminderMode.ALARM) userSettings.defaultAlarmSoundUri else null,
                        fallbackDefaultTitle = defaultTitle,
                        onSoundSelected = { uri, selectedTitle ->
                            customSoundUri = uri
                            customSoundTitle = selectedTitle
                        },
                        voiceRecordings = voiceRecordings,
                        onSaveVoiceRecording = onSaveVoiceRecording,
                        onRenameVoiceRecording = onRenameVoiceRecording,
                        onCheckVoiceUsage = onCheckVoiceUsage,
                        onDeleteVoiceRecording = onDeleteVoiceRecording
                    )
                }
            }

            // Recurrence Section
            Text("Repeat", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    RecurrenceType.NONE to "None",
                    RecurrenceType.DAILY to "Daily",
                    RecurrenceType.WEEKLY to "Weekly",
                    RecurrenceType.MONTHLY to "Monthly",
                    RecurrenceType.YEARLY to "Yearly",
                    RecurrenceType.CUSTOM to "Custom"
                ).forEach { (type, label) ->
                    FilterChip(
                        selected = recurrenceType == type,
                        onClick = {
                            recurrenceType = type
                            if (type != RecurrenceType.NONE && selectedDate == null) {
                                selectedDate = LocalDate.now(zone)
                                hasTime = true
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }

            if (recurrenceType != RecurrenceType.NONE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = recurrenceIntervalText,
                        onValueChange = { input ->
                            recurrenceIntervalText = input.filter { it.isDigit() }.take(3)
                        },
                        label = { Text("Every") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(100.dp)
                    )
                    Text(
                        text = when (recurrenceType) {
                            RecurrenceType.DAILY -> "day(s)"
                            RecurrenceType.WEEKLY -> "week(s)"
                            RecurrenceType.MONTHLY -> "month(s)"
                            RecurrenceType.YEARLY -> "year(s) on same date"
                            RecurrenceType.CUSTOM -> if (recurrenceDaysMask != 0) "week(s) on selected days" else "day(s)"
                            RecurrenceType.NONE -> ""
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (recurrenceType == RecurrenceType.WEEKLY || recurrenceType == RecurrenceType.CUSTOM) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DayOfWeek.entries.forEach { day ->
                            val selected = RecurrenceCalculator.hasDay(recurrenceDaysMask, day)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    recurrenceDaysMask = RecurrenceCalculator.toggleDay(recurrenceDaysMask, day)
                                },
                                label = {
                                    Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault()))
                                }
                            )
                        }
                    }
                }
            }

            // Priority Section
            Text("Priority", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Priority.entries.forEach { p ->
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = { Text(p.label) }
                    )
                }
            }

            // Category Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Category", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { showNewCategoryDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedCategoryId == null,
                    onClick = { selectedCategoryId = null },
                    label = { Text("None") }
                )
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(cat.colorHex))
                            )
                        },
                        label = { Text(cat.name) }
                    )
                }
            }

            // Tags Section
            Text("Tags", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newTagInput,
                    onValueChange = { newTagInput = it },
                    label = { Text("Add tag") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        val cleaned = newTagInput.trim().removePrefix("#")
                        if (cleaned.isNotEmpty() && tags.none { it.equals(cleaned, ignoreCase = true) }) {
                            tags.add(cleaned)
                        }
                        newTagInput = ""
                    }
                ) {
                    Text("Add")
                }
            }
            if (tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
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

            // Subtasks Checklist Section
            Text("Subtasks & Checklist", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newSubtaskInput,
                    onValueChange = { newSubtaskInput = it },
                    label = { Text("Add checklist item") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        val cleaned = newSubtaskInput.trim()
                        if (cleaned.isNotEmpty()) {
                            subtasks.add(SubtaskEntity(taskId = existing?.id ?: 0L, title = cleaned))
                            newSubtaskInput = ""
                        }
                    }
                ) {
                    Text("Add")
                }
            }

            subtasks.forEachIndexed { index, sub ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = sub.isDone,
                        onCheckedChange = { checked ->
                            subtasks[index] = sub.copy(isDone = checked)
                        }
                    )
                    Text(
                        text = sub.title,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { subtasks.removeAt(index) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove subtask", modifier = Modifier.size(18.dp))
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val trimmedTitle = title.trim()
                        if (trimmedTitle.isEmpty()) return@Button

                        val dueMillis = selectedDate?.let { date ->
                            val dt = LocalDateTime.of(date, if (hasTime) selectedTime else LocalTime.of(9, 0))
                            dt.atZone(zone).toInstant().toEpochMilli()
                        }

                        val interval = (recurrenceIntervalText.toIntOrNull() ?: 1).coerceAtLeast(1)
                        val entity = TaskEntity(
                            id = existing?.id ?: 0L,
                            title = trimmedTitle,
                            notes = notes.trim(),
                            dueAtMillis = dueMillis,
                            reminderMode = reminderMode,
                            soundEnabled = soundEnabled,
                            vibrationEnabled = vibrationEnabled,
                            customSoundUri = customSoundUri,
                            customSoundTitle = customSoundTitle,
                            recurrenceType = recurrenceType,
                            recurrenceInterval = interval,
                            recurrenceDaysMask = recurrenceDaysMask,
                            priority = priority,
                            categoryId = selectedCategoryId,
                            tagsCsv = tags.joinToString(","),
                            isCompleted = existing?.isCompleted ?: false,
                            completedAtMillis = existing?.completedAtMillis,
                            snoozedUntilMillis = null,
                            createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis()
                        )
                        onSave(entity, subtasks.toList())
                    },
                    enabled = title.trim().isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(if (existing == null) "Save Task" else "Update Task", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = (selectedDate ?: LocalDate.now(zone))
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        selectedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        hasTime = true
                    }
                    showDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showTimePicker) {
        val is24Hour = android.text.format.DateFormat.is24HourFormat(androidx.compose.ui.platform.LocalContext.current)
        val timeState = rememberTimePickerState(
            initialHour = selectedTime.hour,
            initialMinute = selectedTime.minute,
            is24Hour = is24Hour
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    selectedTime = LocalTime.of(timeState.hour, timeState.minute)
                    hasTime = true
                    showTimePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showNewCategoryDialog) {
        NewCategoryDialog(
            onDismiss = { showNewCategoryDialog = false },
            onConfirm = { name, colorHex ->
                onCreateCategory(name, colorHex)
                showNewCategoryDialog = false
            }
        )
    }
}

val CATEGORY_COLOR_SWATCHES = listOf(
    0xFF3559E0L,
    0xFF0F766EL,
    0xFF15803DL,
    0xFFD97706L,
    0xFFDC2626L,
    0xFF7C3AEDL,
    0xFFDB2777L,
    0xFF475569L
)

@Composable
fun NewCategoryDialog(
    initialName: String = "",
    initialColor: Long = CATEGORY_COLOR_SWATCHES.first(),
    onDismiss: () -> Unit,
    onConfirm: (String, Long) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var colorHex by remember { mutableStateOf(initialColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialName.isEmpty()) "New Category" else "Edit Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CATEGORY_COLOR_SWATCHES.forEach { hex ->
                        val selected = hex == colorHex
                        Box(
                            modifier = Modifier
                                .size(if (selected) 32.dp else 28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), colorHex) },
                enabled = name.trim().isNotEmpty()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
