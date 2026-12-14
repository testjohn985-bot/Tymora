package com.cadence.tasks.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.tasks.data.local.VoiceRecordingEntity
import com.cadence.tasks.data.repository.VoiceRecordingUsage

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundPickerControl(
    label: String,
    currentSoundTitle: String,
    currentSoundUri: String?,
    fallbackDefaultTitle: String = "System default alarm",
    onSoundSelected: (uri: String?, title: String?) -> Unit,
    voiceRecordings: List<VoiceRecordingEntity> = emptyList(),
    onSaveVoiceRecording: ((VoiceRecordingEntity, (VoiceRecordingEntity) -> Unit) -> Unit)? = null,
    onRenameVoiceRecording: ((VoiceRecordingEntity, String) -> Unit)? = null,
    onCheckVoiceUsage: (suspend (VoiceRecordingEntity) -> VoiceRecordingUsage)? = null,
    onDeleteVoiceRecording: ((VoiceRecordingEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var previewPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var showVoiceSheet by remember { mutableStateOf(false) }

    fun stopPreview() {
        runCatching {
            previewPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        previewPlayer = null
        isPreviewPlaying = false
    }

    DisposableEffect(Unit) {
        onDispose { stopPreview() }
    }

    val audioFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = resolveAudioTitle(context, uri) ?: "Custom audio"
            onSoundSelected(uri.toString(), displayName)
        }
    }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }

            if (pickedUri != null) {
                val title = runCatching {
                    RingtoneManager.getRingtone(context, pickedUri)?.getTitle(context)
                }.getOrNull() ?: "Selected tone"
                onSoundSelected(pickedUri.toString(), title)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = currentSoundTitle.ifBlank { fallbackDefaultTitle },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = {
                    if (isPreviewPlaying) {
                        stopPreview()
                    } else {
                        stopPreview()
                        val fallbackUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                        val targetUri = currentSoundUri
                            ?.takeIf { it.isNotBlank() }
                            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
                            ?: fallbackUri

                        if (targetUri != null) {
                            val started = runCatching {
                                val player = MediaPlayer().apply {
                                    setAudioAttributes(
                                        AudioAttributes.Builder()
                                            .setUsage(AudioAttributes.USAGE_ALARM)
                                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                            .build()
                                    )
                                    setDataSource(context, targetUri)
                                    setOnCompletionListener {
                                        isPreviewPlaying = false
                                    }
                                    prepare()
                                    start()
                                }
                                previewPlayer = player
                                isPreviewPlaying = true
                                true
                            }.getOrElse { false }

                            // Fallback to default alarm if custom file is missing/corrupted
                            if (!started && fallbackUri != null && targetUri != fallbackUri) {
                                runCatching {
                                    val player = MediaPlayer().apply {
                                        setAudioAttributes(
                                            AudioAttributes.Builder()
                                                .setUsage(AudioAttributes.USAGE_ALARM)
                                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                                .build()
                                        )
                                        setDataSource(context, fallbackUri)
                                        setOnCompletionListener {
                                            isPreviewPlaying = false
                                        }
                                        prepare()
                                        start()
                                    }
                                    previewPlayer = player
                                    isPreviewPlaying = true
                                }
                            }
                        }
                    }
                }
            ) {
                Icon(
                    imageVector = if (isPreviewPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPreviewPlaying) "Stop preview" else "Test sound"
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (onSaveVoiceRecording != null) {
                OutlinedButton(
                    onClick = {
                        stopPreview()
                        showVoiceSheet = true
                    }
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (voiceRecordings.isNotEmpty()) "Voice (${voiceRecordings.size})" else "Record Voice")
                }
            }

            OutlinedButton(
                onClick = {
                    stopPreview()
                    val existing = currentSoundUri
                        ?.takeIf { it.isNotBlank() }
                        ?.let { runCatching { Uri.parse(it) }.getOrNull() }
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)

                    val pickerIntent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Choose Alarm Tone")
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing)
                    }
                    ringtoneLauncher.launch(pickerIntent)
                }
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("System Tones")
            }

            OutlinedButton(
                onClick = {
                    stopPreview()
                    audioFileLauncher.launch(arrayOf("audio/*"))
                }
            ) {
                Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Audio File")
            }

            if (!currentSoundUri.isNullOrBlank()) {
                TextButton(
                    onClick = {
                        stopPreview()
                        onSoundSelected(null, null)
                    }
                ) {
                    Text("Reset")
                }
            }
        }
    }

    if (showVoiceSheet && onSaveVoiceRecording != null) {
        VoiceRecorderSheet(
            savedRecordings = voiceRecordings,
            selectedSoundUri = currentSoundUri,
            onDismiss = { showVoiceSheet = false },
            onSelectRecording = { rec ->
                onSoundSelected(rec.uriString(), rec.title)
                showVoiceSheet = false
            },
            onSaveNewRecording = onSaveVoiceRecording,
            onRenameRecording = { rec, title -> onRenameVoiceRecording?.invoke(rec, title) },
            onCheckUsage = { rec ->
                onCheckVoiceUsage?.invoke(rec) ?: VoiceRecordingUsage(0, emptyList())
            },
            onDeleteRecording = { rec -> onDeleteVoiceRecording?.invoke(rec) }
        )
    }
}

private fun resolveAudioTitle(context: Context, uri: Uri): String? {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
    }
    return uri.lastPathSegment
}
