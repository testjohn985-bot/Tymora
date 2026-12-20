package com.cadence.tasks.ui.components

import android.graphics.Bitmap
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cadence.tasks.data.local.IdeaAttachmentEntity
import com.cadence.tasks.data.local.IdeaAttachmentHelper
import com.cadence.tasks.data.model.AttachmentType
import com.cadence.tasks.ui.theme.TymoraTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale

private data class AttachmentVisualStyle(
    val icon: ImageVector,
    val badgeBg: Color,
    val badgeFg: Color,
    val shortLabel: String
)

@Composable
private fun attachmentVisualStyle(attachment: IdeaAttachmentEntity): AttachmentVisualStyle {
    val extColors = TymoraTheme.colors
    val ext = attachment.fileExtension.uppercase(Locale.ROOT)
    return when (attachment.attachmentType) {
        AttachmentType.PHOTO -> AttachmentVisualStyle(
            icon = Icons.Outlined.PhotoLibrary,
            badgeBg = extColors.catSky,
            badgeFg = extColors.onCatSky,
            shortLabel = ext.ifBlank { "IMG" }.take(5)
        )
        AttachmentType.VIDEO -> AttachmentVisualStyle(
            icon = Icons.Outlined.Videocam,
            badgeBg = extColors.catPeach,
            badgeFg = extColors.onCatPeach,
            shortLabel = ext.ifBlank { "VIDEO" }.take(5)
        )
        AttachmentType.AUDIO -> AttachmentVisualStyle(
            icon = Icons.Outlined.GraphicEq,
            badgeBg = extColors.catSage,
            badgeFg = extColors.onCatSage,
            shortLabel = ext.ifBlank { "AUDIO" }.take(5)
        )
        AttachmentType.DOCUMENT -> when (ext) {
            "PDF" -> AttachmentVisualStyle(
                icon = Icons.Outlined.PictureAsPdf,
                badgeBg = MaterialTheme.colorScheme.errorContainer,
                badgeFg = MaterialTheme.colorScheme.onErrorContainer,
                shortLabel = "PDF"
            )
            "DOC", "DOCX", "ODT", "RTF" -> AttachmentVisualStyle(
                icon = Icons.Outlined.Description,
                badgeBg = extColors.catSky,
                badgeFg = extColors.onCatSky,
                shortLabel = ext
            )
            "XLS", "XLSX", "CSV", "ODS" -> AttachmentVisualStyle(
                icon = Icons.Outlined.TableChart,
                badgeBg = extColors.catSage,
                badgeFg = extColors.onCatSage,
                shortLabel = ext
            )
            "PPT", "PPTX", "ODP" -> AttachmentVisualStyle(
                icon = Icons.Outlined.Slideshow,
                badgeBg = extColors.catAmber,
                badgeFg = extColors.onCatAmber,
                shortLabel = ext
            )
            "TXT", "MD", "LOG", "JSON", "XML" -> AttachmentVisualStyle(
                icon = Icons.Outlined.Description,
                badgeBg = MaterialTheme.colorScheme.surfaceContainerHigh,
                badgeFg = MaterialTheme.colorScheme.onSurfaceVariant,
                shortLabel = ext
            )
            else -> AttachmentVisualStyle(
                icon = Icons.Outlined.InsertDriveFile,
                badgeBg = MaterialTheme.colorScheme.surfaceContainerHigh,
                badgeFg = MaterialTheme.colorScheme.onSurfaceVariant,
                shortLabel = ext.ifBlank { "FILE" }.take(5)
            )
        }
    }
}

@Composable
fun IdeaEditorAttachmentsSection(
    attachments: List<IdeaAttachmentEntity>,
    isProcessing: Boolean,
    statusMessage: String?,
    onDismissStatus: () -> Unit,
    onAddPhotosClick: () -> Unit,
    onAddVideosClick: () -> Unit,
    onAddAudioClick: () -> Unit,
    onAddDocumentsClick: () -> Unit,
    onOpenAttachment: (IdeaAttachmentEntity) -> Unit,
    onShareAttachment: (IdeaAttachmentEntity) -> Unit,
    onReplaceAttachment: ((IdeaAttachmentEntity) -> Unit)? = null,
    onScanTextAttachment: ((IdeaAttachmentEntity) -> Unit)? = null,
    onRequestRemoveAttachment: (IdeaAttachmentEntity) -> Unit
) {
    var addMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AttachFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Attachments",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (attachments.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${attachments.size}",
                            style = TymoraTheme.monoSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Box {
                FilledTonalButton(
                    onClick = { addMenuExpanded = true },
                    enabled = !isProcessing,
                    shape = RoundedCornerShape(100.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Attach", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }

                DropdownMenu(
                    expanded = addMenuExpanded,
                    onDismissRequest = { addMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Add Photos") },
                        leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
                        onClick = {
                            addMenuExpanded = false
                            onAddPhotosClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add Videos") },
                        leadingIcon = { Icon(Icons.Outlined.VideoLibrary, contentDescription = null) },
                        onClick = {
                            addMenuExpanded = false
                            onAddVideosClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add Audio") },
                        leadingIcon = { Icon(Icons.Outlined.AudioFile, contentDescription = null) },
                        onClick = {
                            addMenuExpanded = false
                            onAddAudioClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add Documents / Files") },
                        leadingIcon = { Icon(Icons.Outlined.AttachFile, contentDescription = null) },
                        onClick = {
                            addMenuExpanded = false
                            onAddDocumentsClick()
                        }
                    )
                }
            }
        }

        if (isProcessing) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                )
                Text(
                    text = "Saving attachment offline...",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    IconButton(onClick = onDismissStatus, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Dismiss message",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (attachments.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AttachFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "No attachments yet",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Attach photos, videos, audio, or files — stored privately offline.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Stitch compact attachment rows inside one grouped card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            ) {
                Column {
                    attachments.forEachIndexed { idx, item ->
                        CompactAttachmentRow(
                            attachment = item,
                            compact = false,
                            onOpen = { onOpenAttachment(item) },
                            onShare = { onShareAttachment(item) },
                            onReplace = onReplaceAttachment?.let { fn -> { fn(item) } },
                            onScanText = if (item.attachmentType == AttachmentType.PHOTO && onScanTextAttachment != null) {
                                { onScanTextAttachment(item) }
                            } else null,
                            onRemove = { onRequestRemoveAttachment(item) }
                        )
                        if (idx < attachments.lastIndex) {
                            HorizontalDivider(
                                color = TymoraTheme.colors.softDivider,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IdeaCardAttachmentsPreview(
    attachments: List<IdeaAttachmentEntity>,
    onOpenAttachment: (IdeaAttachmentEntity) -> Unit,
    onShareAttachment: (IdeaAttachmentEntity) -> Unit,
    onReplaceAttachment: ((IdeaAttachmentEntity) -> Unit)? = null,
    onScanTextAttachment: ((IdeaAttachmentEntity) -> Unit)? = null,
    onRequestRemoveAttachment: (IdeaAttachmentEntity) -> Unit
) {
    if (attachments.isEmpty()) return

    val visibleSlice = remember(attachments) { attachments.take(3) }
    val hiddenCount = (attachments.size - visibleSlice.size).coerceAtLeast(0)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, TymoraTheme.colors.softDivider, RoundedCornerShape(12.dp))
    ) {
        Column {
            visibleSlice.forEachIndexed { idx, att ->
                CompactAttachmentRow(
                    attachment = att,
                    compact = true,
                    onOpen = { onOpenAttachment(att) },
                    onShare = { onShareAttachment(att) },
                    onReplace = onReplaceAttachment?.let { fn -> { fn(att) } },
                    onScanText = if (att.attachmentType == AttachmentType.PHOTO && onScanTextAttachment != null) {
                        { onScanTextAttachment(att) }
                    } else null,
                    onRemove = { onRequestRemoveAttachment(att) }
                )
                if (idx < visibleSlice.lastIndex || hiddenCount > 0) {
                    HorizontalDivider(
                        color = TymoraTheme.colors.softDivider,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                }
            }
            if (hiddenCount > 0) {
                Text(
                    text = "+$hiddenCount more attachment(s) — tap to view all",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAttachment(attachments[visibleSlice.size]) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
fun CompactAttachmentRow(
    attachment: IdeaAttachmentEntity,
    compact: Boolean = false,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onReplace: (() -> Unit)? = null,
    onScanText: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    val isAvailable by produceState(
        initialValue = true,
        key1 = attachment.id,
        key2 = attachment.localPath,
        key3 = attachment.sourceUri
    ) {
        value = withContext(Dispatchers.IO) {
            IdeaAttachmentHelper.isAttachmentAvailable(context, attachment)
        }
    }

    val isVisualMedia = attachment.attachmentType == AttachmentType.PHOTO ||
        attachment.attachmentType == AttachmentType.VIDEO
    val thumbBitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = attachment.thumbnailPath,
        key2 = attachment.localPath,
        key3 = isVisualMedia
    ) {
        value = if (isVisualMedia) IdeaAttachmentHelper.loadThumbnailBitmap(attachment) else null
    }

    val style = attachmentVisualStyle(attachment)
    val sizeText = remember(attachment.fileSizeBytes) {
        IdeaAttachmentHelper.formatFileSize(attachment.fileSizeBytes)
    }
    val durationText = remember(attachment.durationMillis) {
        IdeaAttachmentHelper.formatDuration(attachment.durationMillis)
    }
    val thumbSize = if (compact) 42.dp else 48.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(
                horizontal = if (compact) 10.dp else 12.dp,
                vertical = if (compact) 8.dp else 10.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(thumbSize)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isAvailable) style.badgeBg else MaterialTheme.colorScheme.errorContainer),
            contentAlignment = Alignment.Center
        ) {
            if (isVisualMedia && thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap!!.asImageBitmap(),
                    contentDescription = attachment.fileName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (attachment.attachmentType == AttachmentType.VIDEO && isAvailable) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play video",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            } else {
                Icon(
                    imageVector = when {
                        !isAvailable -> Icons.Outlined.BrokenImage
                        else -> style.icon
                    },
                    contentDescription = null,
                    tint = if (isAvailable) style.badgeFg else MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = attachment.fileName,
                style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
            val metaText = if (isAvailable) {
                listOf(style.shortLabel, sizeText, durationText)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
            } else {
                "File unavailable or moved"
            }
            Text(
                text = metaText,
                style = TymoraTheme.monoSmall,
                color = if (isAvailable) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = "Attachment options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Preview / Open") },
                    leadingIcon = { Icon(Icons.Outlined.OpenInNew, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onOpen()
                    }
                )
                if (onScanText != null) {
                    DropdownMenuItem(
                        text = { Text("Scan Text (OCR)") },
                        leadingIcon = { Icon(Icons.Outlined.DocumentScanner, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onScanText()
                        }
                    )
                }
                if (onReplace != null) {
                    DropdownMenuItem(
                        text = { Text("Replace File") },
                        leadingIcon = { Icon(Icons.Outlined.SwapHoriz, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onReplace()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Share") },
                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onShare()
                    }
                )
                if (onRemove != null) {
                    DropdownMenuItem(
                        text = { Text("Remove", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRemove()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ConfirmRemoveAttachmentDialog(
    attachment: IdeaAttachmentEntity,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove attachment?") },
        text = {
            Text("\"${attachment.fileName}\" will be removed from this entry. The rest of your entry will remain untouched.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Remove")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Stitch Unified Attachment Preview Dialog:
 * Handles all 4 attachment types (PHOTO, VIDEO, AUDIO, DOCUMENT) inside one preview shell,
 * with Replace File, Scan Text (OCR) for photos, in-app audio/video playback, Share, Remove,
 * and a sibling switcher strip for jumping between other attachments in the same idea.
 */
@Composable
fun UnifiedAttachmentPreviewDialog(
    attachments: List<IdeaAttachmentEntity>,
    initialIndex: Int,
    onDismiss: () -> Unit,
    onShare: (IdeaAttachmentEntity) -> Unit,
    onOpenExternally: (IdeaAttachmentEntity) -> Unit,
    onReplace: ((IdeaAttachmentEntity) -> Unit)? = null,
    onScanText: ((IdeaAttachmentEntity) -> Unit)? = null,
    onRemove: ((IdeaAttachmentEntity) -> Unit)? = null
) {
    if (attachments.isEmpty()) {
        onDismiss()
        return
    }
    var currentIndex by remember(attachments.size, initialIndex) {
        mutableIntStateOf(initialIndex.coerceIn(0, attachments.lastIndex))
    }
    val safeIndex = currentIndex.coerceIn(0, attachments.lastIndex)
    val current = attachments[safeIndex]
    val itemKey = remember(current) {
        "${current.id}|${current.localPath}|${current.sourceUri}|${current.contentSignature}"
    }
    val context = LocalContext.current
    var showRemoveConfirm by remember { mutableStateOf(false) }
    val scrim = TymoraTheme.colors.previewScrim
    val isDarkCanvas = current.attachmentType == AttachmentType.PHOTO || current.attachmentType == AttachmentType.VIDEO

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isDarkCanvas) scrim else MaterialTheme.colorScheme.background)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isDarkCanvas) Color.Black.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val fg = if (isDarkCanvas) Color.White else MaterialTheme.colorScheme.onSurface
                val subFg = if (isDarkCanvas) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close preview", tint = fg)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = current.fileName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        if (attachments.size > 1) append("${safeIndex + 1} / ${attachments.size} · ")
                        append(current.attachmentType.label)
                        append(" · ")
                        append(IdeaAttachmentHelper.formatFileSize(current.fileSizeBytes))
                    }
                    Text(
                        text = meta,
                        style = TymoraTheme.monoSmall,
                        color = subFg,
                        maxLines = 1
                    )
                }
                if (current.attachmentType == AttachmentType.PHOTO && onScanText != null) {
                    IconButton(onClick = { onScanText(current) }) {
                        Icon(Icons.Outlined.DocumentScanner, contentDescription = "Scan text (OCR)", tint = fg)
                    }
                }
                if (onReplace != null) {
                    IconButton(onClick = { onReplace(current) }) {
                        Icon(Icons.Outlined.SwapHoriz, contentDescription = "Replace file", tint = fg)
                    }
                }
                IconButton(onClick = { onShare(current) }) {
                    Icon(Icons.Outlined.Share, contentDescription = "Share attachment", tint = fg)
                }
                if (onRemove != null) {
                    IconButton(onClick = { showRemoveConfirm = true }) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Remove attachment",
                            tint = if (isDarkCanvas) Color(0xFFFCA5A5) else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Main preview body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (current.attachmentType) {
                    AttachmentType.PHOTO -> PhotoPreviewBody(
                        photo = current,
                        photoKey = itemKey,
                        onScanText = onScanText?.let { fn -> { fn(current) } }
                    )
                    AttachmentType.VIDEO -> VideoPreviewBody(
                        video = current,
                        videoKey = itemKey,
                        onOpenExternally = { onOpenExternally(current) }
                    )
                    AttachmentType.AUDIO -> AudioPreviewBody(
                        audio = current,
                        audioKey = itemKey,
                        onOpenExternally = { onOpenExternally(current) },
                        onReplace = onReplace?.let { fn -> { fn(current) } }
                    )
                    AttachmentType.DOCUMENT -> DocumentPreviewBody(
                        doc = current,
                        onOpenExternally = { onOpenExternally(current) },
                        onShare = { onShare(current) },
                        onReplace = onReplace?.let { fn -> { fn(current) } }
                    )
                }
            }

            // Sibling switcher bar for other attachments in the same idea
            if (attachments.size > 1) {
                Surface(
                    color = if (isDarkCanvas) Color.Black.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "In this idea (${attachments.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDarkCanvas) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                            Row {
                                IconButton(
                                    onClick = { if (safeIndex > 0) currentIndex = safeIndex - 1 },
                                    enabled = safeIndex > 0,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.ChevronLeft,
                                        contentDescription = "Previous",
                                        tint = if (isDarkCanvas) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = { if (safeIndex < attachments.lastIndex) currentIndex = safeIndex + 1 },
                                    enabled = safeIndex < attachments.lastIndex,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.ChevronRight,
                                        contentDescription = "Next",
                                        tint = if (isDarkCanvas) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(attachments) { idx, sibling ->
                                val selected = idx == safeIndex
                                val sibStyle = attachmentVisualStyle(sibling)
                                val isVisual = sibling.attachmentType == AttachmentType.PHOTO ||
                                    sibling.attachmentType == AttachmentType.VIDEO
                                val thumb by produceState<Bitmap?>(
                                    initialValue = null,
                                    key1 = sibling.thumbnailPath,
                                    key2 = sibling.localPath
                                ) {
                                    value = if (isVisual) IdeaAttachmentHelper.loadThumbnailBitmap(sibling) else null
                                }

                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isDarkCanvas) Color.White.copy(alpha = 0.14f) else sibStyle.badgeBg)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { currentIndex = idx },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb!!.asImageBitmap(),
                                            contentDescription = sibling.fileName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = sibStyle.icon,
                                            contentDescription = sibling.fileName,
                                            tint = if (isDarkCanvas) Color.White else sibStyle.badgeFg,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRemoveConfirm && onRemove != null) {
        ConfirmRemoveAttachmentDialog(
            attachment = current,
            onDismiss = { showRemoveConfirm = false },
            onConfirm = {
                showRemoveConfirm = false
                onRemove(current)
                if (attachments.size <= 1) {
                    onDismiss()
                } else {
                    currentIndex = safeIndex.coerceAtMost(attachments.lastIndex - 1)
                }
            }
        )
    }
}

@Composable
private fun PhotoPreviewBody(
    photo: IdeaAttachmentEntity,
    photoKey: String,
    onScanText: (() -> Unit)?
) {
    val context = LocalContext.current
    var scale by remember(photoKey) { mutableFloatStateOf(1f) }
    var offset by remember(photoKey) { mutableStateOf(Offset.Zero) }
    val fullBitmap by produceState<Bitmap?>(initialValue = null, key1 = photoKey) {
        value = IdeaAttachmentHelper.loadFullPhotoBitmap(context, photo)
    }
    var finishedLoading by remember(photoKey) { mutableStateOf(false) }

    LaunchedEffect(fullBitmap, photoKey) {
        if (fullBitmap != null) {
            finishedLoading = true
        } else {
            val available = withContext(Dispatchers.IO) {
                IdeaAttachmentHelper.isAttachmentAvailable(context, photo)
            }
            if (!available) finishedLoading = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(photoKey) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    }
                )
            }
            .pointerInput(photoKey) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                    scale = newScale
                    offset = if (newScale > 1f) {
                        Offset(
                            x = (offset.x + pan.x).coerceIn(-1200f, 1200f),
                            y = (offset.y + pan.y).coerceIn(-1200f, 1200f)
                        )
                    } else {
                        Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        when {
            fullBitmap != null -> {
                Image(
                    bitmap = fullBitmap!!.asImageBitmap(),
                    contentDescription = photo.fileName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
                if (onScanText != null) {
                    FilledTonalButton(
                        onClick = onScanText,
                        shape = RoundedCornerShape(100.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 18.dp)
                    ) {
                        Icon(Icons.Outlined.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Scan Text (OCR)")
                    }
                }
            }
            !finishedLoading -> CircularProgressIndicator(color = Color.White)
            else -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BrokenImage,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(56.dp)
                    )
                    Text("Photo is no longer available", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(
                        "The source file may have been deleted or moved.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoPreviewBody(
    video: IdeaAttachmentEntity,
    videoKey: String,
    onOpenExternally: () -> Unit
) {
    val context = LocalContext.current
    val videoUri = remember(videoKey) { IdeaAttachmentHelper.resolveViewableUri(context, video) }
    val isAvailable = remember(videoKey) { IdeaAttachmentHelper.isAttachmentAvailable(context, video) }

    var videoViewRef by remember(videoKey) { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember(videoKey) { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember(videoKey) { mutableStateOf(false) }
    var isPlaying by remember(videoKey) { mutableStateOf(false) }
    var isMuted by remember(videoKey) { mutableStateOf(false) }
    var playbackError by remember(videoKey) { mutableStateOf<String?>(null) }
    var positionMs by remember(videoKey) { mutableLongStateOf(0L) }
    var durationMs by remember(videoKey) { mutableLongStateOf(video.durationMillis.coerceAtLeast(0L)) }
    var isSeeking by remember(videoKey) { mutableStateOf(false) }

    LaunchedEffect(isPlaying, isPrepared, isSeeking, videoKey) {
        while (isPlaying && isPrepared && !isSeeking) {
            videoViewRef?.let { vv ->
                runCatching {
                    positionMs = vv.currentPosition.toLong().coerceAtLeast(0L)
                    if (vv.duration > 0) durationMs = vv.duration.toLong()
                    isPlaying = vv.isPlaying
                }
            }
            delay(250L)
        }
    }

    DisposableEffect(videoKey) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!isAvailable || videoUri == null || playbackError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(56.dp)
                )
                Text(
                    text = playbackError ?: "Video is no longer available",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                if (isAvailable) {
                    Button(onClick = onOpenExternally, shape = RoundedCornerShape(100.dp)) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Externally")
                    }
                }
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setOnPreparedListener { mp ->
                            mediaPlayerRef = mp
                            isPrepared = true
                            durationMs = mp.duration.toLong().coerceAtLeast(durationMs)
                            val vol = if (isMuted) 0f else 1f
                            mp.setVolume(vol, vol)
                            start()
                            isPlaying = true
                        }
                        setOnCompletionListener {
                            isPlaying = false
                            positionMs = durationMs
                        }
                        setOnErrorListener { _, _, _ ->
                            playbackError = "Unsupported video format"
                            isPlaying = false
                            true
                        }
                        setVideoURI(videoUri)
                        videoViewRef = this
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .clickable {
                        videoViewRef?.let { vv ->
                            if (isPrepared) {
                                if (vv.isPlaying) {
                                    vv.pause()
                                    isPlaying = false
                                } else {
                                    vv.start()
                                    isPlaying = true
                                }
                            }
                        }
                    }
            )
            if (!isPrepared) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                val sliderMax = durationMs.coerceAtLeast(1L).toFloat()
                Slider(
                    value = positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat(),
                    onValueChange = {
                        isSeeking = true
                        positionMs = it.toLong()
                    },
                    onValueChangeFinished = {
                        videoViewRef?.seekTo(positionMs.toInt())
                        isSeeking = false
                    },
                    valueRange = 0f..sliderMax,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(IdeaAttachmentHelper.formatDuration(positionMs).ifBlank { "0:00" }, style = TymoraTheme.monoSmall, color = Color.White)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = {
                            isMuted = !isMuted
                            val vol = if (isMuted) 0f else 1f
                            runCatching { mediaPlayerRef?.setVolume(vol, vol) }
                        }) {
                            Icon(if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, contentDescription = null, tint = Color.White)
                        }
                        IconButton(
                            onClick = {
                                videoViewRef?.let { vv ->
                                    if (isPrepared) {
                                        if (vv.isPlaying) {
                                            vv.pause()
                                            isPlaying = false
                                        } else {
                                            if (positionMs >= durationMs && durationMs > 0L) {
                                                vv.seekTo(0)
                                                positionMs = 0L
                                            }
                                            vv.start()
                                            isPlaying = true
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f))
                        ) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White
                            )
                        }
                    }
                    Text(IdeaAttachmentHelper.formatDuration(durationMs).ifBlank { "0:00" }, style = TymoraTheme.monoSmall, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun AudioPreviewBody(
    audio: IdeaAttachmentEntity,
    audioKey: String,
    onOpenExternally: () -> Unit,
    onReplace: (() -> Unit)?
) {
    val context = LocalContext.current
    val uri: Uri? = remember(audioKey) { IdeaAttachmentHelper.resolveViewableUri(context, audio) }
    val isAvailable = remember(audioKey) { IdeaAttachmentHelper.isAttachmentAvailable(context, audio) }
    val extColors = TymoraTheme.colors

    var player by remember(audioKey) { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember(audioKey) { mutableStateOf(false) }
    var isPlaying by remember(audioKey) { mutableStateOf(false) }
    var errorMessage by remember(audioKey) { mutableStateOf<String?>(null) }
    var positionMs by remember(audioKey) { mutableLongStateOf(0L) }
    var durationMs by remember(audioKey) { mutableLongStateOf(audio.durationMillis.coerceAtLeast(0L)) }
    var isSeeking by remember(audioKey) { mutableStateOf(false) }

    DisposableEffect(audioKey) {
        if (isAvailable && uri != null) {
            val mp = MediaPlayer()
            runCatching {
                mp.setDataSource(context, uri)
                mp.setOnPreparedListener { readyMp ->
                    isPrepared = true
                    durationMs = readyMp.duration.toLong().coerceAtLeast(durationMs)
                }
                mp.setOnCompletionListener {
                    isPlaying = false
                    positionMs = 0L
                }
                mp.setOnErrorListener { _, _, _ ->
                    errorMessage = "Could not play this audio format inside Tymora."
                    isPlaying = false
                    true
                }
                mp.prepareAsync()
                player = mp
            }.onFailure {
                runCatching { mp.release() }
                errorMessage = "Could not open this audio file."
            }
        }
        onDispose {
            runCatching {
                player?.stop()
                player?.release()
            }
            player = null
        }
    }

    LaunchedEffect(isPlaying, isPrepared, isSeeking, audioKey) {
        while (isPlaying && isPrepared && !isSeeking) {
            player?.let { mp ->
                runCatching {
                    positionMs = mp.currentPosition.toLong().coerceAtLeast(0L)
                    isPlaying = mp.isPlaying
                }
            }
            delay(200L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(extColors.catSage),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = null,
                        tint = extColors.onCatSage,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = audio.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOf(audio.fileExtension.ifBlank { "AUDIO" }, IdeaAttachmentHelper.formatFileSize(audio.fileSizeBytes))
                            .joinToString(" · "),
                        style = TymoraTheme.monoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!isAvailable || errorMessage != null) {
                    Text(
                        text = errorMessage ?: "Audio file is no longer available on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    val maxDur = durationMs.coerceAtLeast(1L).toFloat()
                    Slider(
                        value = positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat(),
                        onValueChange = {
                            isSeeking = true
                            positionMs = it.toLong()
                        },
                        onValueChangeFinished = {
                            runCatching { player?.seekTo(positionMs.toInt()) }
                            isSeeking = false
                        },
                        valueRange = 0f..maxDur,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(IdeaAttachmentHelper.formatDuration(positionMs).ifBlank { "0:00" }, style = TymoraTheme.monoSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(IdeaAttachmentHelper.formatDuration(durationMs).ifBlank { "0:00" }, style = TymoraTheme.monoSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = {
                            player?.let { mp ->
                                if (isPrepared) {
                                    if (mp.isPlaying) {
                                        mp.pause()
                                        isPlaying = false
                                    } else {
                                        if (positionMs >= durationMs && durationMs > 0L) {
                                            mp.seekTo(0)
                                            positionMs = 0L
                                        }
                                        mp.start()
                                        isPlaying = true
                                    }
                                }
                            }
                        },
                        enabled = isPrepared,
                        shape = RoundedCornerShape(100.dp),
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp)
                    ) {
                        Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isPlaying) "Pause" else "Play Audio")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onOpenExternally, shape = RoundedCornerShape(100.dp)) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open With")
                    }
                    if (onReplace != null) {
                        OutlinedButton(onClick = onReplace, shape = RoundedCornerShape(100.dp)) {
                            Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Replace")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentPreviewBody(
    doc: IdeaAttachmentEntity,
    onOpenExternally: () -> Unit,
    onShare: () -> Unit,
    onReplace: (() -> Unit)?
) {
    val context = LocalContext.current
    val isAvailable = remember(doc.id, doc.localPath, doc.sourceUri) {
        IdeaAttachmentHelper.isAttachmentAvailable(context, doc)
    }
    val style = attachmentVisualStyle(doc)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isAvailable) style.badgeBg else MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isAvailable) style.icon else Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (isAvailable) style.badgeFg else MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = doc.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isAvailable) {
                            "${style.shortLabel} · ${IdeaAttachmentHelper.formatFileSize(doc.fileSizeBytes)}"
                        } else {
                            "Source file is unavailable or moved"
                        },
                        style = TymoraTheme.monoSmall,
                        color = if (isAvailable) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onOpenExternally,
                        enabled = isAvailable,
                        shape = RoundedCornerShape(100.dp)
                    ) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open File")
                    }
                    OutlinedButton(
                        onClick = onShare,
                        enabled = isAvailable,
                        shape = RoundedCornerShape(100.dp)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                }
                if (onReplace != null) {
                    TextButton(onClick = onReplace) {
                        Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Replace File")
                    }
                }
            }
        }
    }
}
