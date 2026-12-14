package com.cadence.tasks.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.cadence.tasks.data.local.VoiceRecordingEntity
import com.cadence.tasks.data.repository.VoiceRecordingUsage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceRecorderSheet(
    savedRecordings: List<VoiceRecordingEntity>,
    selectedSoundUri: String?,
    onDismiss: () -> Unit,
    onSelectRecording: (VoiceRecordingEntity) -> Unit,
    onSaveNewRecording: (VoiceRecordingEntity, onSaved: (VoiceRecordingEntity) -> Unit) -> Unit,
    onRenameRecording: (VoiceRecordingEntity, String) -> Unit,
    onCheckUsage: suspend (VoiceRecordingEntity) -> VoiceRecordingUsage,
    onDeleteRecording: (VoiceRecordingEntity) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isRecording by remember { mutableStateOf(false) }
    var elapsedMillis by remember { mutableLongStateOf(0L) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var draftFile by remember { mutableStateOf<File?>(null) }
    var draftDurationMillis by remember { mutableLongStateOf(0L) }
    var draftTitle by remember { mutableStateOf("") }
    var permissionDeniedMsg by remember { mutableStateOf<String?>(null) }
    var playbackErrorMsg by remember { mutableStateOf<String?>(null) }

    var playingPath by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    var renamingTarget by remember { mutableStateOf<VoiceRecordingEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    var deleteTarget by remember { mutableStateOf<VoiceRecordingEntity?>(null) }
    var deleteUsage by remember { mutableStateOf<VoiceRecordingUsage?>(null) }

    fun stopPlayback() {
        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        mediaPlayer = null
        playingPath = null
    }

    fun playFile(path: String, restartFromStart: Boolean = false) {
        playbackErrorMsg = null
        if (playingPath == path && !restartFromStart) {
            stopPlayback()
            return
        }
        stopPlayback()
        val file = File(path)
        if (!file.exists() || file.length() == 0L) {
            playbackErrorMsg = "Audio file is missing or empty."
            return
        }
        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(path)
                setOnCompletionListener {
                    playingPath = null
                }
                prepare()
                start()
            }
            mediaPlayer = player
            playingPath = path
        }.onFailure {
            stopPlayback()
            playbackErrorMsg = "Unable to play this recording (corrupted or unsupported)."
        }
    }

    fun stopRecordingInternal(discard: Boolean = false) {
        val activeRecorder = recorder
        recorder = null
        isRecording = false
        if (activeRecorder != null) {
            runCatching { activeRecorder.stop() }
            runCatching { activeRecorder.release() }
        }
        if (discard) {
            draftFile?.delete()
            draftFile = null
            draftDurationMillis = 0L
        } else {
            draftDurationMillis = elapsedMillis.coerceAtLeast(1000L)
            if (draftTitle.isBlank()) {
                draftTitle = "Voice Note ${savedRecordings.size + 1}"
            }
        }
    }

    fun startRecordingInternal() {
        stopPlayback()
        permissionDeniedMsg = null
        playbackErrorMsg = null
        draftFile?.delete()

        val dir = File(context.filesDir, "voice_recordings").apply { mkdirs() }
        val targetFile = File(dir, "tymora_voice_${System.currentTimeMillis()}.m4a")

        val newRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        val started = runCatching {
            newRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64_000)
                setAudioSamplingRate(44_100)
                setMaxDuration(60_000)
                setOutputFile(targetFile.absolutePath)
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                        stopRecordingInternal(discard = false)
                    }
                }
                prepare()
                start()
            }
            true
        }.getOrElse {
            runCatching { newRecorder.release() }
            targetFile.delete()
            playbackErrorMsg = "Microphone unavailable or busy."
            false
        }

        if (started) {
            recorder = newRecorder
            draftFile = targetFile
            elapsedMillis = 0L
            draftDurationMillis = 0L
            draftTitle = "Voice Note ${savedRecordings.size + 1}"
            isRecording = true
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startRecordingInternal()
        } else {
            permissionDeniedMsg = "Microphone permission is needed to record your own voice alert."
        }
    }

    fun handleRecordClick() {
        if (isRecording) {
            stopRecordingInternal(discard = false)
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                startRecordingInternal()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            val start = System.currentTimeMillis()
            while (isRecording) {
                elapsedMillis = System.currentTimeMillis() - start
                delay(150L)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPlayback()
            if (isRecording) {
                stopRecordingInternal(discard = true)
            } else {
                // Clean up unsaved draft if dismissed before saving
                val path = draftFile?.absolutePath
                if (path != null && savedRecordings.none { it.filePath == path }) {
                    draftFile?.delete()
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
            Text(
                text = "Personal Voice Alerts",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Record your own reminder message (up to 60s). Assign any recording to individual tasks, birthdays, or events.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Recording Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isRecording) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "Recording... ${formatDuration(elapsedMillis)} / 01:00",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Button(
                            onClick = ::handleRecordClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Stop Recording")
                        }
                    } else if (draftFile != null && draftFile!!.exists()) {
                        val file = draftFile!!
                        Text(
                            text = "Recording Ready (${formatDuration(draftDurationMillis)})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        OutlinedTextField(
                            value = draftTitle,
                            onValueChange = { draftTitle = it },
                            label = { Text("Recording Name") },
                            placeholder = { Text("e.g. Assignment Reminder") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isPlayingDraft = playingPath == file.absolutePath
                            OutlinedButton(
                                onClick = { playFile(file.absolutePath) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    if (isPlayingDraft) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (isPlayingDraft) "Stop" else "Listen")
                            }

                            OutlinedButton(
                                onClick = { playFile(file.absolutePath, restartFromStart = true) },
                                modifier = Modifier.weight(0.9f)
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Replay")
                            }

                            OutlinedButton(
                                onClick = {
                                    stopPlayback()
                                    file.delete()
                                    draftFile = null
                                    handleRecordClick()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Replace")
                            }
                        }

                        Button(
                            onClick = {
                                stopPlayback()
                                val finalTitle = draftTitle.trim().ifBlank { "Voice Note ${savedRecordings.size + 1}" }
                                val entity = VoiceRecordingEntity(
                                    title = finalTitle,
                                    filePath = file.absolutePath,
                                    durationMillis = draftDurationMillis
                                )
                                draftFile = null
                                onSaveNewRecording(entity) { saved ->
                                    onSelectRecording(saved)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save & Use Recording", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = ::handleRecordClick,
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Start Voice Recording", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    permissionDeniedMsg?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    playbackErrorMsg?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            HorizontalDivider()

            // Saved Recordings List
            Text(
                text = "Saved Voice Recordings (${savedRecordings.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            if (savedRecordings.isEmpty()) {
                Text(
                    text = "No saved voice recordings yet. Record a personal message above!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                savedRecordings.forEach { rec ->
                    val recUri = rec.uriString()
                    val isSelected = selectedSoundUri == recUri
                    val isPlaying = playingPath == rec.filePath
                    val fileExists = remember(rec.filePath) { File(rec.filePath).exists() }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = fileExists) {
                                stopPlayback()
                                onSelectRecording(rec)
                            },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { playFile(rec.filePath) },
                                enabled = fileExists
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Stop" else "Play",
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }

                            Spacer(Modifier.width(8.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val dateStr = remember(rec.createdAtMillis) {
                                    Instant.ofEpochMilli(rec.createdAtMillis)
                                        .atZone(ZoneId.systemDefault())
                                        .format(DateTimeFormatter.ofPattern("MMM d"))
                                }
                                Text(
                                    text = if (fileExists) {
                                        "${formatDuration(rec.durationMillis)} · $dateStr${if (isSelected) " · Selected" else ""}"
                                    } else {
                                        "File missing on storage"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (fileExists) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                                )
                            }

                            IconButton(
                                onClick = {
                                    renamingTarget = rec
                                    renameText = rec.title
                                }
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Rename", modifier = Modifier.size(18.dp))
                            }

                            IconButton(
                                onClick = {
                                    scope.launch {
                                        val usage = onCheckUsage(rec)
                                        deleteUsage = usage
                                        deleteTarget = rec
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    // Rename Dialog
    renamingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingTarget = null },
            title = { Text("Rename Recording") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameText.isNotBlank()) {
                            onRenameRecording(target, renameText)
                        }
                        renamingTarget = null
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Safe Delete Warning Dialog
    deleteTarget?.let { target ->
        val usage = deleteUsage
        val inUse = usage != null && usage.count > 0
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = {
                Text(if (inUse) "Recording In Use!" else "Delete Voice Recording?")
            },
            text = {
                if (inUse && usage != null) {
                    val previewList = usage.titles.take(4).joinToString("\n• ", prefix = "• ")
                    val more = if (usage.titles.size > 4) "\n...and ${usage.titles.size - 4} more" else ""
                    Text(
                        "\"${target.title}\" is currently assigned to ${usage.count} reminder(s):\n\n$previewList$more\n\nDeleting it will revert those reminders to the default alarm sound."
                    )
                } else {
                    Text("Delete \"${target.title}\" permanently from your device?")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (playingPath == target.filePath) stopPlayback()
                        onDeleteRecording(target)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (inUse) "Delete & Revert" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

fun formatDuration(millis: Long): String {
    val totalSecs = (millis / 1000L).coerceAtLeast(0L)
    val mins = totalSecs / 60L
    val secs = totalSecs % 60L
    return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
}
