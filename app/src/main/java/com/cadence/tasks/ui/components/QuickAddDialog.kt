package com.cadence.tasks.ui.components

import android.text.format.DateFormat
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.cadence.tasks.ui.theme.TymoraSpacing
import com.cadence.tasks.ui.theme.TymoraTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    onAddBirthdayClick: (() -> Unit)? = null,
    onSaveAnythingClick: (() -> Unit)? = null,
    onSmartImportClick: (() -> Unit)? = null,
    onOpenFullEditor: ((QuickAddMode) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val ext = TymoraTheme.colors

    // null = Stitch 2x3 capture grid; non-null = inline quick-entry composer
    var activeMode by remember { mutableStateOf<QuickAddMode?>(null) }

    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var showMoreOptions by remember { mutableStateOf(false) }

    var selectedDateChoice by remember { mutableStateOf<String?>("today") }
    var selectedPriority by remember { mutableStateOf(Priority.MEDIUM) }
    var reminderMode by remember { mutableStateOf(ReminderMode.NOTIFICATION) }
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }

    var reminderHour by remember { mutableIntStateOf(10) }
    var reminderMinute by remember { mutableIntStateOf(0) }
    var showTimePicker by remember { mutableStateOf(false) }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var customSoundUri by remember { mutableStateOf<String?>(null) }
    var customSoundTitle by remember { mutableStateOf<String?>(null) }
    var eventType by remember { mutableStateOf(EventType.SPECIAL_OCCASION) }
    var ideaCategory by remember { mutableStateOf(IdeaCategory.IDEA) }
    var isError by remember { mutableStateOf(false) }

    fun commitSave() {
        val mode = activeMode ?: return
        val trimmed = title.trim()
        if (trimmed.isBlank()) {
            isError = true
            return
        }

        when (mode) {
            QuickAddMode.TASK -> {
                val targetDate = when (selectedDateChoice) {
                    "today" -> today
                    "tomorrow" -> today.plusDays(1)
                    "next_week" -> today.plusWeeks(1)
                    else -> null
                }
                val dueMillis = targetDate?.atTime(reminderHour, reminderMinute)?.atZone(zone)?.toInstant()?.toEpochMilli()

                onSaveTask(
                    TaskEntity(
                        title = trimmed,
                        notes = notes.trim(),
                        dueAtMillis = dueMillis,
                        reminderMode = if (dueMillis != null) reminderMode else ReminderMode.NONE,
                        customSoundUri = if (dueMillis != null) customSoundUri else null,
                        customSoundTitle = if (dueMillis != null) customSoundTitle else null,
                        priority = selectedPriority,
                        categoryId = selectedCategoryId
                    )
                )
            }
            QuickAddMode.REMINDER -> {
                val targetDate = if (selectedDateChoice == "tomorrow") today.plusDays(1) else today
                val triggerMillis = targetDate.atTime(reminderHour, reminderMinute).atZone(zone).toInstant().toEpochMilli()

                onSaveTask(
                    TaskEntity(
                        title = trimmed,
                        notes = notes.trim(),
                        dueAtMillis = triggerMillis,
                        reminderMode = reminderMode,
                        customSoundUri = customSoundUri,
                        customSoundTitle = customSoundTitle,
                        priority = selectedPriority,
                        tagsCsv = "Reminder"
                    )
                )
            }
            QuickAddMode.EVENT -> {
                val targetDate = when (selectedDateChoice) {
                    "tomorrow" -> today.plusDays(1)
                    "next_week" -> today.plusWeeks(1)
                    else -> today
                }
                val eventDateMillis = targetDate.atTime(reminderHour, reminderMinute).atZone(zone).toInstant().toEpochMilli()

                onSaveEvent(
                    EventEntity(
                        title = trimmed,
                        eventType = eventType,
                        eventDateMillis = eventDateMillis,
                        hasTime = true,
                        description = notes.trim(),
                        reminderMode = reminderMode,
                        customSoundUri = customSoundUri,
                        customSoundTitle = customSoundTitle
                    )
                )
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
                    onSaveTask(
                        TaskEntity(
                            title = trimmed,
                            notes = notes.trim(),
                            dueAtMillis = null,
                            reminderMode = ReminderMode.NONE,
                            priority = Priority.LOW,
                            tagsCsv = "Note"
                        )
                    )
                }
            }
        }
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        val currentMode = activeMode
        if (currentMode == null) {
            // Stitch 2x3 Capture Grid + Smart Import Row
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = TymoraSpacing.PageMargin)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(TymoraSpacing.Md)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Quick Add",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Choose what to capture",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Row 1: Task | Reminder
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TymoraSpacing.Md)
                ) {
                    QuickCaptureTile(
                        title = "Task",
                        subtitle = "To-do or checklist",
                        icon = Icons.Outlined.CheckCircle,
                        containerColor = ext.catSage,
                        iconTint = ext.onCatSage,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedDateChoice = "none"
                            activeMode = QuickAddMode.TASK
                        }
                    )
                    QuickCaptureTile(
                        title = "Reminder",
                        subtitle = "Timed alert or alarm",
                        icon = Icons.Outlined.Alarm,
                        containerColor = ext.catAmber,
                        iconTint = ext.onCatAmber,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedDateChoice = "today"
                            reminderMode = ReminderMode.NOTIFICATION
                            activeMode = QuickAddMode.REMINDER
                        }
                    )
                }

                // Row 2: Event | Birthday
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TymoraSpacing.Md)
                ) {
                    QuickCaptureTile(
                        title = "Event",
                        subtitle = "Date & occasion",
                        icon = Icons.Outlined.Event,
                        containerColor = ext.catSky,
                        iconTint = ext.onCatSky,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedDateChoice = "today"
                            activeMode = QuickAddMode.EVENT
                        }
                    )
                    QuickCaptureTile(
                        title = "Birthday",
                        subtitle = "Person & gift ideas",
                        icon = Icons.Outlined.Cake,
                        containerColor = ext.catPeach,
                        iconTint = ext.onCatPeach,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onDismiss()
                            onAddBirthdayClick?.invoke()
                        }
                    )
                }

                // Row 3: Idea | Saved Item
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TymoraSpacing.Md)
                ) {
                    QuickCaptureTile(
                        title = "Idea",
                        subtitle = "Note or memory",
                        icon = Icons.Outlined.Lightbulb,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            activeMode = QuickAddMode.IDEA
                        }
                    )
                    QuickCaptureTile(
                        title = "Saved Item",
                        subtitle = "Link, quote, or clip",
                        icon = Icons.Outlined.Bookmarks,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onDismiss()
                            onSaveAnythingClick?.invoke()
                        }
                    )
                }

                // Smart Import row
                if (onSmartImportClick != null) {
                    Surface(
                        onClick = {
                            onDismiss()
                            onSmartImportClick()
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DocumentScanner,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Smart Import",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Scan photo, camera, or PDF offline with OCR",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            // Inline Quick-Entry Composer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = TymoraSpacing.PageMargin)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { activeMode = null }) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to Quick Add menu"
                            )
                        }
                        Text(
                            text = "New ${currentMode.label}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (onOpenFullEditor != null) {
                        TextButton(onClick = {
                            onDismiss()
                            onOpenFullEditor(currentMode)
                        }) {
                            Text("Full editor")
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (it.isNotBlank()) isError = false
                    },
                    label = {
                        Text(
                            when (currentMode) {
                                QuickAddMode.TASK -> "Task title *"
                                QuickAddMode.REMINDER -> "What should I remind you? *"
                                QuickAddMode.EVENT -> "Event or occasion *"
                                QuickAddMode.IDEA -> "Idea or memory title *"
                            }
                        )
                    },
                    placeholder = {
                        Text(
                            when (currentMode) {
                                QuickAddMode.TASK -> "e.g. Finish report draft"
                                QuickAddMode.REMINDER -> "e.g. Call dentist to confirm visit"
                                QuickAddMode.EVENT -> "e.g. Family dinner"
                                QuickAddMode.IDEA -> "e.g. Gift idea or locker note"
                            }
                        )
                    },
                    isError = isError,
                    supportingText = if (isError) {
                        { Text("Please enter a title") }
                    } else null,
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
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                when (currentMode) {
                    QuickAddMode.TASK -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Due date", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

                        if (selectedDateChoice != "none") {
                            QuickAddTimeSection(
                                hour = reminderHour,
                                minute = reminderMinute,
                                is24Hour = is24Hour,
                                onSelectPreset = { h, m ->
                                    reminderHour = h
                                    reminderMinute = m
                                },
                                onOpenCustomPicker = { showTimePicker = true }
                            )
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

                        if (categories.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = selectedCategoryId == null,
                                        onClick = { selectedCategoryId = null },
                                        label = { Text("None") }
                                    )
                                    categories.forEach { cat ->
                                        FilterChip(
                                            selected = selectedCategoryId == cat.id,
                                            onClick = { selectedCategoryId = cat.id },
                                            label = { Text(cat.name) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    QuickAddMode.REMINDER -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("When", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("today" to "Today", "tomorrow" to "Tomorrow").forEach { (choice, label) ->
                                    FilterChip(
                                        selected = selectedDateChoice == choice,
                                        onClick = { selectedDateChoice = choice },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        QuickAddTimeSection(
                            hour = reminderHour,
                            minute = reminderMinute,
                            is24Hour = is24Hour,
                            onSelectPreset = { h, m ->
                                reminderHour = h
                                reminderMinute = m
                            },
                            onOpenCustomPicker = { showTimePicker = true }
                        )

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
                            Text("Event date", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

                        QuickAddTimeSection(
                            hour = reminderHour,
                            minute = reminderMinute,
                            is24Hour = is24Hour,
                            onSelectPreset = { h, m ->
                                reminderHour = h
                                reminderMinute = m
                            },
                            onOpenCustomPicker = { showTimePicker = true }
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Event type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            label = { Text("Details or thought") },
                            placeholder = { Text("Saved to Ideas & Memory with no alerts...") },
                            maxLines = 4,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (currentMode != QuickAddMode.IDEA) {
                    if (!showMoreOptions) {
                        TextButton(onClick = { showMoreOptions = true }) {
                            Text("+ Add notes or custom alert sound")
                        }
                    } else {
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Additional notes (optional)") },
                            maxLines = 3,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        val showAlertSound = currentMode != QuickAddMode.TASK || selectedDateChoice != "none"
                        if (showAlertSound) {
                            SoundPickerControl(
                                label = "Alert sound or voice note (optional)",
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { activeMode = null },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Back")
                    }
                    Button(
                        onClick = ::commitSave,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Save", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            is24Hour = is24Hour
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Custom Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        reminderHour = timeState.hour
                        reminderMinute = timeState.minute
                        showTimePicker = false
                    }
                ) {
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
}

private val QUICK_ADD_TIME_PRESETS = listOf(
    9 to 0,
    14 to 0,
    18 to 0,
    20 to 0
)

private fun formatQuickAddTime(hour: Int, minute: Int, is24Hour: Boolean): String {
    val pattern = if (is24Hour) "HH:mm" else "h:mm a"
    return LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        .format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAddTimeSection(
    hour: Int,
    minute: Int,
    is24Hour: Boolean,
    onSelectPreset: (Int, Int) -> Unit,
    onOpenCustomPicker: () -> Unit
) {
    val formattedSelected = formatQuickAddTime(hour, minute, is24Hour)
    val isCustomSelected = QUICK_ADD_TIME_PRESETS.none { (h, m) -> h == hour && m == minute }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Time",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Selected: $formattedSelected",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            QUICK_ADD_TIME_PRESETS.forEach { (h, m) ->
                FilterChip(
                    selected = hour == h && minute == m,
                    onClick = { onSelectPreset(h, m) },
                    label = { Text(formatQuickAddTime(h, m, is24Hour)) }
                )
            }
            FilterChip(
                selected = isCustomSelected,
                onClick = onOpenCustomPicker,
                label = {
                    Text(if (isCustomSelected) "Custom: $formattedSelected" else "Custom Time")
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun QuickCaptureTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
