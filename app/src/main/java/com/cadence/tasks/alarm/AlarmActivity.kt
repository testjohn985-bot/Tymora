package com.cadence.tasks.alarm

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cadence.tasks.CadenceApplication
import com.cadence.tasks.data.preferences.UserSettings
import com.cadence.tasks.ui.theme.CadenceTheme
import com.cadence.tasks.ui.theme.TymoraSpacing
import com.cadence.tasks.ui.theme.TymoraTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class AlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE) ?: "Scheduled Task"
        val isOccasion = intent.getBooleanExtra(EXTRA_IS_OCCASION, false)
        val app = application as CadenceApplication

        setContent {
            val settings by app.container.preferences.settingsFlow.collectAsState(initial = UserSettings())
            CadenceTheme(
                themeMode = settings.themeMode,
                colorTheme = settings.colorTheme,
                useDynamicColor = settings.useDynamicColor
            ) {
                AlarmScreen(
                    taskTitle = taskTitle,
                    isOccasion = isOccasion,
                    onDismiss = {
                        AlarmForegroundService.stop(this)
                        if (taskId > 0) NotificationHelper.cancelTaskNotification(this, taskId)
                        finish()
                    },
                    onComplete = {
                        AlarmForegroundService.stop(this)
                        if (taskId > 0 && !isOccasion) {
                            NotificationHelper.cancelTaskNotification(this, taskId)
                            CoroutineScope(Dispatchers.IO).launch {
                                app.container.repository.completeTask(taskId)
                            }
                        }
                        finish()
                    },
                    onSnooze = { minutes ->
                        AlarmForegroundService.stop(this)
                        if (taskId > 0 && !isOccasion) {
                            NotificationHelper.cancelTaskNotification(this, taskId)
                            CoroutineScope(Dispatchers.IO).launch {
                                app.container.repository.snoozeTask(taskId, minutes)
                            }
                        }
                        finish()
                    }
                )
            }
        }
    }

    companion object {
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_IS_OCCASION = "extra_is_occasion"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlarmScreen(
    taskTitle: String,
    isOccasion: Boolean,
    onDismiss: () -> Unit,
    onComplete: () -> Unit,
    onSnooze: (Int) -> Unit
) {
    var showCustomSnooze by remember { mutableStateOf(false) }
    var customMinutesText by remember { mutableStateOf("20") }
    val timeLabel = remember {
        LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = TymoraSpacing.Xl, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Alarm,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Text(
                    text = if (isOccasion) "Tymora Occasion Alarm" else "Tymora Alarm",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = timeLabel,
                    style = TymoraTheme.monoSmall.copy(
                        fontSize = MaterialTheme.typography.displayMedium.fontSize,
                        lineHeight = MaterialTheme.typography.displayMedium.lineHeight,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = taskTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
                    )
                }
            }

            // Snooze presets
            if (!isOccasion) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Snooze for",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(5, 10, 15, 30).forEach { mins ->
                                FilledTonalButton(
                                    onClick = { onSnooze(mins) },
                                    shape = CircleShape
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Snooze,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("${mins}m")
                                }
                            }
                            OutlinedButton(
                                onClick = { showCustomSnooze = true },
                                shape = CircleShape
                            ) {
                                Text("Custom")
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Primary actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Dismiss")
                }
                if (!isOccasion) {
                    Button(
                        onClick = onComplete,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Complete")
                    }
                }
            }
        }
    }

    if (showCustomSnooze) {
        AlertDialog(
            onDismissRequest = { showCustomSnooze = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Custom Snooze") },
            text = {
                OutlinedTextField(
                    value = customMinutesText,
                    onValueChange = { input ->
                        customMinutesText = input.filter { it.isDigit() }.take(3)
                    },
                    label = { Text("Minutes (1–240)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    shape = CircleShape,
                    onClick = {
                        val mins = customMinutesText.toIntOrNull()?.coerceIn(1, 240) ?: 10
                        showCustomSnooze = false
                        onSnooze(mins)
                    }
                ) {
                    Text("Snooze")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomSnooze = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
