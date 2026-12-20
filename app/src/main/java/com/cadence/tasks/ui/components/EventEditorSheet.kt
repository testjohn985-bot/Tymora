package com.cadence.tasks.ui.components

import android.app.TimePickerDialog
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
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
import com.cadence.tasks.data.local.EventEntity
import com.cadence.tasks.data.local.EventWithPerson
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.VoiceRecordingEntity
import com.cadence.tasks.data.model.EventType
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.repository.VoiceRecordingUsage
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ADVANCE_OPTIONS = listOf(
    0 to "On day",
    1 to "1d before",
    3 to "3d before",
    7 to "7d before"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventEditorSheet(
    existingEvent: EventWithPerson?,
    people: List<PersonEntity>,
    voiceRecordings: List<VoiceRecordingEntity> = emptyList(),
    onSaveVoiceRecording: ((VoiceRecordingEntity, (VoiceRecordingEntity) -> Unit) -> Unit)? = null,
    onRenameVoiceRecording: ((VoiceRecordingEntity, String) -> Unit)? = null,
    onCheckVoiceUsage: (suspend (VoiceRecordingEntity) -> VoiceRecordingUsage)? = null,
    onDeleteVoiceRecording: ((VoiceRecordingEntity) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (EventEntity) -> Unit,
    onDelete: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()

    val initialDate = existingEvent?.event?.let {
        Instant.ofEpochMilli(it.eventDateMillis).atZone(zone).toLocalDate()
    } ?: LocalDate.now(zone)

    val initialTime = existingEvent?.event?.let {
        if (it.hasTime) Instant.ofEpochMilli(it.eventDateMillis).atZone(zone).toLocalTime()
        else LocalTime.of(9, 0)
    } ?: LocalTime.of(9, 0)

    var title by remember { mutableStateOf(existingEvent?.event?.title ?: "") }
    var eventType by remember { mutableStateOf(existingEvent?.event?.eventType ?: EventType.SPECIAL_OCCASION) }
    var selectedPersonId by remember { mutableStateOf(existingEvent?.event?.personId) }
    var eventYear by remember { mutableIntStateOf(initialDate.year) }
    var eventMonth by remember { mutableIntStateOf(initialDate.monthValue) }
    var eventDay by remember { mutableIntStateOf(initialDate.dayOfMonth) }
    var hasTime by remember { mutableStateOf(existingEvent?.event?.hasTime ?: false) }
    var eventHour by remember { mutableIntStateOf(initialTime.hour) }
    var eventMinute by remember { mutableIntStateOf(initialTime.minute) }
    var recurrenceType by remember { mutableStateOf(existingEvent?.event?.recurrenceType ?: RecurrenceType.NONE) }
    var advanceDays by remember { mutableIntStateOf(existingEvent?.event?.advanceReminderDays ?: 0) }
    var reminderMode by remember { mutableStateOf(existingEvent?.event?.reminderMode ?: ReminderMode.NOTIFICATION) }
    var soundEnabled by remember { mutableStateOf(existingEvent?.event?.soundEnabled ?: true) }
    var vibrationEnabled by remember { mutableStateOf(existingEvent?.event?.vibrationEnabled ?: true) }
    var customSoundUri by remember { mutableStateOf(existingEvent?.event?.customSoundUri) }
    var customSoundTitle by remember { mutableStateOf(existingEvent?.event?.customSoundTitle ?: "") }
    var description by remember { mutableStateOf(existingEvent?.event?.description ?: "") }

    var isError by remember { mutableStateOf(false) }
    var personDropdownExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingEvent == null) "New Important Event" else "Edit Event",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (existingEvent != null) {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true }
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // Title
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (it.isNotBlank()) isError = false
                },
                label = { Text("Event Title *") },
                placeholder = { Text("e.g. 5th Wedding Anniversary, Board Meeting") },
                isError = isError,
                leadingIcon = { Icon(Icons.Rounded.Event, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Event Type Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Event Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EventType.entries.forEach { type ->
                        FilterChip(
                            selected = eventType == type,
                            onClick = { eventType = type },
                            label = { Text(type.label) }
                        )
                    }
                }
            }

            // Optional Person association
            if (people.isNotEmpty()) {
                ExposedDropdownMenuBox(
                    expanded = personDropdownExpanded,
                    onExpandedChange = { personDropdownExpanded = it }
                ) {
                    val currentPersonName = people.firstOrNull { it.id == selectedPersonId }?.name ?: "None (General Event)"
                    OutlinedTextField(
                        value = currentPersonName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Associated Person (Optional)") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = personDropdownExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = personDropdownExpanded,
                        onDismissRequest = { personDropdownExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("None (General Event)") },
                            onClick = {
                                selectedPersonId = null
                                personDropdownExpanded = false
                            }
                        )
                        people.forEach { person ->
                            DropdownMenuItem(
                                text = { Text("${person.name} (${person.relationship})") },
                                onClick = {
                                    selectedPersonId = person.id
                                    personDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // Date Controls
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Event Date", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Month
                    Column(modifier = Modifier.weight(1.2f)) {
                        Text("Month", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { eventMonth = if (eventMonth <= 1) 12 else eventMonth - 1 },
                                modifier = Modifier.weight(0.4f)
                            ) { Text("◀") }
                            Text(
                                text = Month.of(eventMonth).getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            OutlinedButton(
                                onClick = { eventMonth = if (eventMonth >= 12) 1 else eventMonth + 1 },
                                modifier = Modifier.weight(0.4f)
                            ) { Text("▶") }
                        }
                    }

                    // Day
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Day", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val maxDay = Month.of(eventMonth).maxLength()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { eventDay = if (eventDay <= 1) maxDay else eventDay - 1 },
                                modifier = Modifier.weight(0.4f)
                            ) { Text("◀") }
                            Text(
                                text = eventDay.coerceIn(1, maxDay).toString(),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            OutlinedButton(
                                onClick = { eventDay = if (eventDay >= maxDay) 1 else eventDay + 1 },
                                modifier = Modifier.weight(0.4f)
                            ) { Text("▶") }
                        }
                    }

                    // Year
                    Column(modifier = Modifier.weight(0.9f)) {
                        Text("Year", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { eventYear -= 1 },
                                modifier = Modifier.weight(0.4f)
                            ) { Text("◀") }
                            Text(
                                text = eventYear.toString(),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            OutlinedButton(
                                onClick = { eventYear += 1 },
                                modifier = Modifier.weight(0.4f)
                            ) { Text("▶") }
                        }
                    }
                }
            }

            // Time Toggle & Time Picker
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Has Specific Time", style = MaterialTheme.typography.bodyMedium)
                }
                Switch(
                    checked = hasTime,
                    onCheckedChange = { hasTime = it }
                )
            }

            if (hasTime) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Scheduled Time", style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, hourOfDay, minute ->
                                    eventHour = hourOfDay
                                    eventMinute = minute
                                },
                                eventHour,
                                eventMinute,
                                false
                            ).show()
                        }
                    ) {
                        val period = if (eventHour >= 12) "PM" else "AM"
                        val h12 = if (eventHour % 12 == 0) 12 else eventHour % 12
                        val minStr = eventMinute.toString().padStart(2, '0')
                        Text("$h12:$minStr $period")
                    }
                }
            }

            // Recurrence
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Repeats", style = MaterialTheme.typography.labelMedium)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        RecurrenceType.NONE to "Does not repeat",
                        RecurrenceType.YEARLY to "Yearly",
                        RecurrenceType.MONTHLY to "Monthly",
                        RecurrenceType.WEEKLY to "Weekly"
                    ).forEach { (type, label) ->
                        FilterChip(
                            selected = recurrenceType == type,
                            onClick = { recurrenceType = type },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Advance Notice
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Advance Reminder Notice",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ADVANCE_OPTIONS.forEach { (days, label) ->
                        FilterChip(
                            selected = advanceDays == days,
                            onClick = { advanceDays = days },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Reminder Mode
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = reminderMode == ReminderMode.NOTIFICATION,
                    onClick = { reminderMode = ReminderMode.NOTIFICATION },
                    shape = SegmentedButtonDefaults.itemShape(0, 3)
                ) {
                    Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Notify")
                }
                SegmentedButton(
                    selected = reminderMode == ReminderMode.ALARM,
                    onClick = { reminderMode = ReminderMode.ALARM },
                    shape = SegmentedButtonDefaults.itemShape(1, 3)
                ) {
                    Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Alarm")
                }
                SegmentedButton(
                    selected = reminderMode == ReminderMode.NONE,
                    onClick = { reminderMode = ReminderMode.NONE },
                    shape = SegmentedButtonDefaults.itemShape(2, 3)
                ) {
                    Icon(Icons.Rounded.NotificationsOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("None")
                }
            }

            if (reminderMode != ReminderMode.NONE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Alert sound", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = soundEnabled,
                        onCheckedChange = { soundEnabled = it }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Vibration", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = vibrationEnabled,
                        onCheckedChange = { vibrationEnabled = it }
                    )
                }
                SoundPickerControl(
                    label = if (reminderMode == ReminderMode.ALARM) "Event Alarm Sound / Voice Note" else "Event Alert Voice Note",
                    currentSoundTitle = customSoundTitle,
                    currentSoundUri = customSoundUri,
                    fallbackDefaultTitle = if (reminderMode == ReminderMode.ALARM) "System default alarm" else "Default notification sound",
                    onSoundSelected = { uri, title ->
                        customSoundUri = uri
                        customSoundTitle = title ?: ""
                    },
                    voiceRecordings = voiceRecordings,
                    onSaveVoiceRecording = onSaveVoiceRecording,
                    onRenameVoiceRecording = onRenameVoiceRecording,
                    onCheckVoiceUsage = onCheckVoiceUsage,
                    onDeleteVoiceRecording = onDeleteVoiceRecording
                )
            }

            // Description
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description & Notes") },
                placeholder = { Text("e.g. Book restaurant reservation, prepare slides") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            // Save Button
            Button(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isBlank()) {
                        isError = true
                        return@Button
                    }

                    val date = LocalDate.of(eventYear, eventMonth, eventDay.coerceIn(1, Month.of(eventMonth).maxLength()))
                    val time = if (hasTime) LocalTime.of(eventHour, eventMinute) else LocalTime.of(9, 0)
                    val dateMillis = date.atTime(time).atZone(zone).toInstant().toEpochMilli()

                    val toSave = EventEntity(
                        id = existingEvent?.event?.id ?: 0L,
                        title = trimmed,
                        eventType = eventType,
                        personId = selectedPersonId,
                        eventDateMillis = dateMillis,
                        hasTime = hasTime,
                        description = description.trim(),
                        recurrenceType = recurrenceType,
                        reminderMode = reminderMode,
                        advanceReminderDays = advanceDays,
                        soundEnabled = soundEnabled,
                        vibrationEnabled = vibrationEnabled,
                        customSoundUri = customSoundUri,
                        customSoundTitle = customSoundTitle.ifBlank { null }
                    )
                    onSave(toSave)
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save Event", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDeleteConfirm && existingEvent != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete event?") },
            text = { Text("Remove \"${existingEvent.event.title}\" and cancel its scheduled reminder?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existingEvent.event.id)
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
