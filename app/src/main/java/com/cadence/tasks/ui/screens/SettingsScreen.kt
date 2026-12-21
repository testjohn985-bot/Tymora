package com.cadence.tasks.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.cadence.tasks.alarm.NotificationHelper
import com.cadence.tasks.data.local.CategoryEntity
import com.cadence.tasks.data.local.VoiceRecordingEntity
import com.cadence.tasks.data.model.AppColorTheme
import com.cadence.tasks.data.model.CompletedCleanupDuration
import com.cadence.tasks.data.model.PersistentNotificationBehavior
import com.cadence.tasks.data.model.PersistentNotificationScope
import com.cadence.tasks.data.model.ThemeMode
import com.cadence.tasks.data.preferences.UserSettings
import com.cadence.tasks.data.repository.VoiceRecordingUsage
import com.cadence.tasks.ui.components.NewCategoryDialog
import com.cadence.tasks.ui.components.SoundPickerControl
import com.cadence.tasks.ui.components.VoiceRecorderSheet
import com.cadence.tasks.ui.viewmodel.PermissionStatus
import com.cadence.tasks.widget.TymoraWidgetConfigActivity

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    categories: List<CategoryEntity>,
    voiceRecordings: List<VoiceRecordingEntity> = emptyList(),
    permissionStatus: PermissionStatus,
    onThemeModeChange: (ThemeMode) -> Unit,
    onColorThemeChange: (AppColorTheme) -> Unit = {},
    onDynamicColorChange: (Boolean) -> Unit,
    onAutoCleanupEnabledChange: (Boolean) -> Unit = {},
    onCompletedCleanupDurationChange: (CompletedCleanupDuration) -> Unit = {},
    onDefaultSnoozeChange: (Int) -> Unit,
    onDefaultSoundChange: (Boolean) -> Unit,
    onDefaultVibrationChange: (Boolean) -> Unit,
    onDefaultAlarmSoundChange: (String?, String) -> Unit,
    onPersistentNotificationsChange: (Boolean) -> Unit = {},
    onPersistentScopeChange: (PersistentNotificationScope) -> Unit = {},
    onPersistentBehaviorChange: (PersistentNotificationBehavior) -> Unit = {},
    onSaveVoiceRecording: (VoiceRecordingEntity, (VoiceRecordingEntity) -> Unit) -> Unit = { _, _ -> },
    onRenameVoiceRecording: (VoiceRecordingEntity, String) -> Unit = { _, _ -> },
    onCheckVoiceUsage: suspend (VoiceRecordingEntity) -> VoiceRecordingUsage = { VoiceRecordingUsage(0, emptyList()) },
    onDeleteVoiceRecording: (VoiceRecordingEntity) -> Unit = {},
    onRequestNotificationPermission: () -> Unit,
    onRequestExactAlarmPermission: () -> Unit,
    onSaveCategory: (String, Long, Long) -> Unit,
    onDeleteCategory: (Long) -> Unit,
    onCheckCategoryTaskCount: (suspend (Long) -> Int)? = null,
    onDeleteCategorySafe: ((Long, Boolean) -> Unit)? = null,
    onExportBackup: () -> Unit,
    onImportBackup: (replaceExisting: Boolean) -> Unit,
    onOpenSmartImport: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var categoryToDelete by remember { mutableStateOf<CategoryEntity?>(null) }
    var categoryDeleteTaskCount by remember { mutableIntStateOf(0) }
    var showNewCategory by remember { mutableStateOf(false) }
    var showRestoreModeDialog by remember { mutableStateOf(false) }
    var showVoiceManager by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onBackClick != null) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
                Text(
                    "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Appearance
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Wallpaper Dynamic Colors", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = settings.useDynamicColor,
                                onCheckedChange = onDynamicColorChange
                            )
                        }
                    }
                }
            }
        }

        // Colour Theme
        item {
            val isDark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text("Colour Theme", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = if (settings.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            "Wallpaper Dynamic Colors is currently active. Selecting a colour theme below switches to that palette."
                        } else {
                            "Choose a coordinated Light & Dark palette for the entire app."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppColorTheme.entries.forEach { theme ->
                            val isSelected = settings.colorTheme == theme &&
                                !(settings.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                            val primaryDot = Color(if (isDark) theme.darkPrimaryPreviewHex else theme.primaryPreviewHex)
                            val secondaryDot = Color(theme.secondaryPreviewHex)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onColorThemeChange(theme) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(modifier = Modifier.width(26.dp).height(18.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .align(Alignment.CenterStart)
                                                .clip(CircleShape)
                                                .background(primaryDot)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .align(Alignment.CenterEnd)
                                                .clip(CircleShape)
                                                .background(secondaryDot)
                                        )
                                    }
                                    Text(
                                        text = theme.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Completed Items Cleanup
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoDelete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text("Completed Items Cleanup", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Automatically delete completed tasks, reminders, and their checklists after a chosen period.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.autoCleanupEnabled,
                            onCheckedChange = onAutoCleanupEnabledChange
                        )
                    }

                    if (settings.autoCleanupEnabled) {
                        Text(
                            text = "Delete completed items:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            CompletedCleanupDuration.entries.forEach { option ->
                                FilterChip(
                                    selected = settings.completedCleanupDuration == option,
                                    onClick = { onCompletedCleanupDurationChange(option) },
                                    label = { Text(option.label) }
                                )
                            }
                        }
                        Text(
                            text = if (settings.completedCleanupDuration == CompletedCleanupDuration.NEVER) {
                                "Cleanup is set to Never automatically delete, so completed items will remain stored."
                            } else {
                                "Completed items and past completion history will be permanently deleted ${settings.completedCleanupDuration.label.lowercase()}. Active, upcoming, incomplete items, future recurring occurrences, ideas, saved items, people, and events are never deleted."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Disabled — all completed items remain stored on your device until you delete them manually.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Reminder & Snooze Defaults
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Reminder Defaults", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Quick Snooze Duration",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { mins ->
                            FilterChip(
                                selected = settings.defaultSnoozeMinutes == mins,
                                onClick = { onDefaultSnoozeChange(mins) },
                                label = { Text("${mins}m") }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Default Sound", style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = settings.defaultSoundEnabled,
                            onCheckedChange = onDefaultSoundChange
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Default Vibration", style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = settings.defaultVibrationEnabled,
                            onCheckedChange = onDefaultVibrationChange
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SoundPickerControl(
                        label = "Personalized Default Alarm Sound",
                        currentSoundTitle = settings.defaultAlarmSoundTitle,
                        currentSoundUri = settings.defaultAlarmSoundUri,
                        onSoundSelected = { uri, title ->
                            onDefaultAlarmSoundChange(uri, title ?: "System default alarm")
                        },
                        voiceRecordings = voiceRecordings,
                        onSaveVoiceRecording = onSaveVoiceRecording,
                        onRenameVoiceRecording = onRenameVoiceRecording,
                        onCheckVoiceUsage = onCheckVoiceUsage,
                        onDeleteVoiceRecording = onDeleteVoiceRecording
                    )
                    OutlinedButton(
                        onClick = { showVoiceManager = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Manage Personal Voice Recordings (${voiceRecordings.size})")
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                putExtra(Settings.EXTRA_CHANNEL_ID, NotificationHelper.CHANNEL_REMINDER_SOUND_VIB)
                            }
                            context.startActivity(intent)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Customize Notification Chime in Android")
                    }
                }
            }
        }

        // Persistent Notifications
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    "Keep Notifications Until Completed",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Task notifications stay in your shade when tapped until you mark them Complete or Snooze.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = settings.persistentNotificationsEnabled,
                            onCheckedChange = onPersistentNotificationsChange
                        )
                    }

                    if (settings.persistentNotificationsEnabled) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Apply to",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PersistentNotificationScope.entries.forEach { scopeOption ->
                                FilterChip(
                                    selected = settings.persistentNotificationScope == scopeOption,
                                    onClick = { onPersistentScopeChange(scopeOption) },
                                    label = { Text(scopeOption.label) }
                                )
                            }
                        }

                        Text(
                            text = "Persistence Style",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PersistentNotificationBehavior.entries.forEach { behavior ->
                                FilterChip(
                                    selected = settings.persistentNotificationBehavior == behavior,
                                    onClick = { onPersistentBehaviorChange(behavior) },
                                    label = { Text(behavior.label) }
                                )
                            }
                        }

                        Text(
                            text = "Note: On Android 14+, the system allows users to swipe away non-alarm notifications even when pinned; dismissing never marks a task completed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Home-Screen Widgets Customization
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Widgets,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text("Home-Screen Widgets", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Customize what each Tymora widget displays (Tasks, Reminders, Birthdays & Events), theme (Dark, Light, Transparent), and compact or detailed layout.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(context, TymoraWidgetConfigActivity::class.java))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Customize Widget Defaults & Placed Widgets")
                    }
                }
            }
        }

        // Android Permissions Health
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Android Permissions", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Notifications", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = if (permissionStatus.hasNotifications) "Granted" else "Permission needed",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (permissionStatus.hasNotifications) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                            )
                        }
                        if (!permissionStatus.hasNotifications) {
                            OutlinedButton(onClick = onRequestNotificationPermission) {
                                Text("Allow")
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Exact Alarms", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = if (permissionStatus.canExactAlarms) "Allowed" else "Needed for exact alarm timing",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (permissionStatus.canExactAlarms) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                            )
                        }
                        if (!permissionStatus.canExactAlarms) {
                            OutlinedButton(onClick = onRequestExactAlarmPermission) {
                                Text("Configure")
                            }
                        }
                    }
                }
            }
        }

        // Categories Manager
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Categories", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showNewCategory = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                    categories.forEach { cat ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color(cat.colorHex))
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { editingCategory = cat }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit category")
                            }
                            IconButton(
                                onClick = {
                                    if (onCheckCategoryTaskCount != null && onDeleteCategorySafe != null) {
                                        scope.launch {
                                            val count = onCheckCategoryTaskCount(cat.id)
                                            categoryDeleteTaskCount = count
                                            categoryToDelete = cat
                                        }
                                    } else {
                                        onDeleteCategory(cat.id)
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete category")
                            }
                        }
                    }
                }
            }
        }

        // Smart Import (On-device OCR)
        if (onOpenSmartImport != null) {
            item {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.DocumentScanner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Smart Import (Offline OCR)", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "Scan schedules, screenshots, notices, birthday lists, or to-do notes directly on your device using Google ML Kit.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onOpenSmartImport,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Scan Image / Smart Import")
                        }
                    }
                }
            }
        }

        // Offline Backup & Restore
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Offline Backup & Restore", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Export a complete offline .zip backup with all tasks, ideas, saved items, attachments, voice recordings, and widget settings. Restore supports both .zip and legacy .json files.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onExportBackup,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export ZIP")
                        }
                        OutlinedButton(
                            onClick = { showRestoreModeDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Tymora v2.4.0 · 100% Offline & Private",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showNewCategory) {
        NewCategoryDialog(
            onDismiss = { showNewCategory = false },
            onConfirm = { name, color ->
                onSaveCategory(name, color, 0L)
                showNewCategory = false
            }
        )
    }

    editingCategory?.let { cat ->
        NewCategoryDialog(
            initialName = cat.name,
            initialColor = cat.colorHex,
            onDismiss = { editingCategory = null },
            onConfirm = { name, color ->
                onSaveCategory(name, color, cat.id)
                editingCategory = null
            }
        )
    }

    categoryToDelete?.let { cat ->
        AlertDialog(
            onDismissRequest = { categoryToDelete = null },
            title = { Text("Delete \"${cat.name}\"?") },
            text = {
                Text(
                    if (categoryDeleteTaskCount > 0) {
                        "$categoryDeleteTaskCount task(s) use this category. Move them to Personal or leave them untagged?"
                    } else {
                        "No tasks currently use this category. Remove it from your list?"
                    }
                )
            },
            confirmButton = {
                if (categoryDeleteTaskCount > 0) {
                    Button(
                        onClick = {
                            onDeleteCategorySafe?.invoke(cat.id, true)
                            categoryToDelete = null
                        }
                    ) {
                        Text("Move to Personal")
                    }
                } else {
                    Button(
                        onClick = {
                            onDeleteCategorySafe?.invoke(cat.id, false) ?: onDeleteCategory(cat.id)
                            categoryToDelete = null
                        }
                    ) {
                        Text("Delete")
                    }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { categoryToDelete = null }) {
                        Text("Cancel")
                    }
                    if (categoryDeleteTaskCount > 0) {
                        TextButton(
                            onClick = {
                                onDeleteCategorySafe?.invoke(cat.id, false)
                                categoryToDelete = null
                            }
                        ) {
                            Text("Keep Untagged")
                        }
                    }
                }
            }
        )
    }

    if (showRestoreModeDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreModeDialog = false },
            title = { Text("Restore Backup") },
            text = {
                Text("Choose whether to merge the backup into your existing tasks or replace all current data.")
            },
            confirmButton = {
                Button(onClick = {
                    showRestoreModeDialog = false
                    onImportBackup(true)
                }) {
                    Text("Replace All")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showRestoreModeDialog = false }) {
                        Text("Cancel")
                    }
                    TextButton(onClick = {
                        showRestoreModeDialog = false
                        onImportBackup(false)
                    }) {
                        Text("Merge")
                    }
                }
            }
        )
    }

    if (showVoiceManager) {
        VoiceRecorderSheet(
            savedRecordings = voiceRecordings,
            selectedSoundUri = settings.defaultAlarmSoundUri,
            onDismiss = { showVoiceManager = false },
            onSelectRecording = { rec ->
                onDefaultAlarmSoundChange(rec.uriString(), rec.title)
                showVoiceManager = false
            },
            onSaveNewRecording = onSaveVoiceRecording,
            onRenameRecording = onRenameVoiceRecording,
            onCheckUsage = onCheckVoiceUsage,
            onDeleteRecording = onDeleteVoiceRecording
        )
    }
}
