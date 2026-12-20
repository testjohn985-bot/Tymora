package com.cadence.tasks.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import android.app.TimePickerDialog
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.VoiceRecordingEntity
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.repository.VoiceRecordingUsage
import java.io.File
import java.io.FileOutputStream
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

private val RELATIONSHIP_PRESETS = listOf(
    "Friend", "Family", "Partner", "Colleague", "Mentor", "Other"
)

private val ADVANCE_OPTIONS = listOf(
    0 to "On day",
    1 to "1d before",
    3 to "3d before",
    7 to "7d before",
    14 to "14d before"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PersonEditorSheet(
    existingPerson: PersonEntity?,
    voiceRecordings: List<VoiceRecordingEntity> = emptyList(),
    onSaveVoiceRecording: ((VoiceRecordingEntity, (VoiceRecordingEntity) -> Unit) -> Unit)? = null,
    onRenameVoiceRecording: ((VoiceRecordingEntity, String) -> Unit)? = null,
    onCheckVoiceUsage: (suspend (VoiceRecordingEntity) -> VoiceRecordingUsage)? = null,
    onDeleteVoiceRecording: ((VoiceRecordingEntity) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (PersonEntity) -> Unit,
    onDelete: (Long) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(existingPerson?.name ?: "") }
    var relationship by remember { mutableStateOf(existingPerson?.relationship ?: "Friend") }
    var profilePicturePath by remember { mutableStateOf(existingPerson?.profilePictureUri) }
    var hasBirthday by remember { mutableStateOf(existingPerson?.hasBirthday ?: true) }
    var birthMonth by remember { mutableIntStateOf(existingPerson?.birthMonth ?: 1) }
    var birthDay by remember { mutableIntStateOf(existingPerson?.birthDay ?: 1) }
    var birthYearText by remember { mutableStateOf(existingPerson?.birthYear?.toString() ?: "") }
    var advanceDays by remember { mutableIntStateOf(existingPerson?.advanceReminderDays ?: 0) }
    var reminderHour by remember { mutableIntStateOf(existingPerson?.reminderTimeHour ?: 9) }
    var reminderMinute by remember { mutableIntStateOf(existingPerson?.reminderTimeMinute ?: 0) }
    var reminderMode by remember { mutableStateOf(existingPerson?.reminderMode ?: ReminderMode.NOTIFICATION) }
    var customSoundUri by remember { mutableStateOf(existingPerson?.customSoundUri) }
    var customSoundTitle by remember { mutableStateOf(existingPerson?.customSoundTitle ?: "") }
    var giftIdeas by remember { mutableStateOf(existingPerson?.giftIdeas ?: "") }
    var notes by remember { mutableStateOf(existingPerson?.notes ?: "") }

    var isError by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val decoded = BitmapFactory.decodeStream(input)
                    if (decoded != null) {
                        val dir = File(context.filesDir, "person_avatars").apply { mkdirs() }
                        val targetFile = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
                        FileOutputStream(targetFile).use { out ->
                            decoded.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, out)
                        }
                        decoded.recycle()
                        profilePicturePath = targetFile.absolutePath
                    }
                }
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
                    text = if (existingPerson == null) "New Person Profile" else "Edit Profile",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (existingPerson != null) {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true }
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // Optional Profile Picture & Name
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val avatarBitmap = remember(profilePicturePath) {
                    profilePicturePath?.takeIf { it.isNotBlank() }?.let { path ->
                        val file = File(path)
                        if (file.exists()) BitmapFactory.decodeFile(path) else null
                    }
                }
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable { avatarPickerLauncher.launch(arrayOf("image/*")) },
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarBitmap != null) {
                        Image(
                            bitmap = avatarBitmap.asImageBitmap(),
                            contentDescription = "Profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Person,
                            contentDescription = "Choose photo",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            if (it.isNotBlank()) isError = false
                        },
                        label = { Text("Full Name *") },
                        placeholder = { Text("e.g. Sarah Jenkins") },
                        isError = isError,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.TextButton(
                            onClick = { avatarPickerLauncher.launch(arrayOf("image/*")) }
                        ) {
                            Text(if (avatarBitmap != null) "Change Photo" else "Add Photo (Optional)")
                        }
                        if (avatarBitmap != null) {
                            androidx.compose.material3.TextButton(
                                onClick = { profilePicturePath = null }
                            ) {
                                Text("Remove", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // Relationship
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Relationship",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RELATIONSHIP_PRESETS.forEach { label ->
                        FilterChip(
                            selected = relationship.equals(label, ignoreCase = true),
                            onClick = { relationship = label },
                            label = { Text(label) }
                        )
                    }
                }
            }

            HorizontalDivider()

            // Birthday Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Cake,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Track Birthday & Reminders",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Switch(
                    checked = hasBirthday,
                    onCheckedChange = { hasBirthday = it }
                )
            }

            if (hasBirthday) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Month Dropdown / Stepper
                        Column(modifier = Modifier.weight(1.2f)) {
                            Text(
                                text = "Month",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        birthMonth = if (birthMonth <= 1) 12 else birthMonth - 1
                                    },
                                    modifier = Modifier.weight(0.4f)
                                ) {
                                    Text("◀")
                                }
                                Text(
                                    text = Month.of(birthMonth).getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                OutlinedButton(
                                    onClick = {
                                        birthMonth = if (birthMonth >= 12) 1 else birthMonth + 1
                                    },
                                    modifier = Modifier.weight(0.4f)
                                ) {
                                    Text("▶")
                                }
                            }
                        }

                        // Day Stepper
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Day",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val maxDay = Month.of(birthMonth).maxLength()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        birthDay = if (birthDay <= 1) maxDay else birthDay - 1
                                    },
                                    modifier = Modifier.weight(0.4f)
                                ) {
                                    Text("◀")
                                }
                                Text(
                                    text = birthDay.coerceIn(1, maxDay).toString(),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                OutlinedButton(
                                    onClick = {
                                        birthDay = if (birthDay >= maxDay) 1 else birthDay + 1
                                    },
                                    modifier = Modifier.weight(0.4f)
                                ) {
                                    Text("▶")
                                }
                            }
                        }

                        // Year (Optional)
                        Column(modifier = Modifier.weight(0.9f)) {
                            Text(
                                text = "Year (opt)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = birthYearText,
                                onValueChange = {
                                    if (it.length <= 4 && it.all { char -> char.isDigit() }) {
                                        birthYearText = it
                                    }
                                },
                                placeholder = { Text("1996") },
                                singleLine = true
                            )
                        }
                    }

                    // Advance reminders
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Advance Reminder Notice",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ADVANCE_OPTIONS.forEach { (days, label) ->
                                FilterChip(
                                    selected = advanceDays == days,
                                    onClick = { advanceDays = days },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    // Notification Time
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Reminder Time",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, h, m ->
                                            reminderHour = h
                                            reminderMinute = m
                                        },
                                        reminderHour,
                                        reminderMinute,
                                        false
                                    ).show()
                                }
                            ) {
                                val period = if (reminderHour >= 12) "PM" else "AM"
                                val h12 = if (reminderHour % 12 == 0) 12 else reminderHour % 12
                                val minStr = reminderMinute.toString().padStart(2, '0')
                                Text("$h12:$minStr $period")
                            }
                        }
                    }

                    // Reminder Alert Mode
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
                            Text("Silent")
                        }
                    }

                    if (reminderMode != ReminderMode.NONE) {
                        SoundPickerControl(
                            label = if (reminderMode == ReminderMode.ALARM) "Birthday Alarm Sound / Voice Note" else "Birthday Alert Voice Note",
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
                }
            }

            HorizontalDivider()

            // Gift Ideas
            OutlinedTextField(
                value = giftIdeas,
                onValueChange = { giftIdeas = it },
                label = { Text("Gift Ideas & Wishlist") },
                placeholder = { Text("e.g. Coffee beans, mechanical keyboard, leather journal") },
                leadingIcon = { Icon(Icons.Rounded.CardGiftcard, contentDescription = null) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            // Personal Notes
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Personal Notes & Interests") },
                placeholder = { Text("e.g. Loves hiking, allergic to peanuts, met in 2021") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            // Save Button
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isBlank()) {
                        isError = true
                        return@Button
                    }
                    val birthYearVal = birthYearText.toIntOrNull()
                    val toSave = PersonEntity(
                        id = existingPerson?.id ?: 0L,
                        name = trimmedName,
                        relationship = relationship.trim().ifBlank { "Friend" },
                        birthMonth = if (hasBirthday) birthMonth else null,
                        birthDay = if (hasBirthday) birthDay else null,
                        birthYear = if (hasBirthday) birthYearVal else null,
                        profilePictureUri = profilePicturePath,
                        advanceReminderDays = advanceDays,
                        reminderTimeHour = reminderHour,
                        reminderTimeMinute = reminderMinute,
                        reminderMode = reminderMode,
                        customSoundUri = customSoundUri,
                        customSoundTitle = customSoundTitle.ifBlank { null },
                        giftIdeas = giftIdeas.trim(),
                        notes = notes.trim()
                    )
                    onSave(toSave)
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save Profile", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDeleteConfirm && existingPerson != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete person?") },
            text = { Text("Remove \"${existingPerson.name}\" and their birthday reminder? Linked events will remain unlinked.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existingPerson.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
