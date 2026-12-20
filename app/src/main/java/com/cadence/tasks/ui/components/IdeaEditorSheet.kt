package com.cadence.tasks.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cadence.tasks.data.local.AttachmentStageResult
import com.cadence.tasks.data.local.IdeaAttachmentEntity
import com.cadence.tasks.data.local.IdeaAttachmentHelper
import com.cadence.tasks.data.local.IdeaMemoryEntity
import com.cadence.tasks.data.model.AttachmentType
import com.cadence.tasks.data.model.IdeaCategory
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IdeaEditorSheet(
    existingIdea: IdeaMemoryEntity?,
    existingAttachments: List<IdeaAttachmentEntity> = emptyList(),
    availableFolders: List<String>,
    onDismiss: () -> Unit,
    onSave: (IdeaMemoryEntity, List<IdeaAttachmentEntity>, List<Long>) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
    onScanAttachmentOcr: ((Uri) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf(existingIdea?.title ?: "") }
    var content by remember { mutableStateOf(existingIdea?.content ?: "") }
    var entryType by remember { mutableStateOf(existingIdea?.entryType ?: IdeaCategory.IDEA) }
    var folderName by remember { mutableStateOf(existingIdea?.folderName?.ifBlank { "General" } ?: "General") }
    var isPinned by remember { mutableStateOf(existingIdea?.isPinned ?: false) }

    val tags = remember {
        mutableStateListOf<String>().apply {
            existingIdea?.tagList()?.let { addAll(it) }
        }
    }
    var newTagInput by remember { mutableStateOf("") }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf(false) }

    // Attachment state
    val pendingAttachments = remember { mutableStateListOf<IdeaAttachmentEntity>() }
    val removedAttachmentIds = remember { mutableStateListOf<Long>() }
    var didSave by remember { mutableStateOf(false) }
    var isProcessingAttachments by remember { mutableStateOf(false) }
    var attachmentStatusMessage by remember { mutableStateOf<String?>(null) }

    var previewingIndex by remember { mutableStateOf<Int?>(null) }
    var replaceTarget by remember { mutableStateOf<IdeaAttachmentEntity?>(null) }
    var removeCandidate by remember { mutableStateOf<IdeaAttachmentEntity?>(null) }

    val visibleAttachments = remember(existingAttachments, removedAttachmentIds.size, pendingAttachments.size) {
        existingAttachments.filterNot { it.id in removedAttachmentIds } + pendingAttachments
    }

    // Clean up newly staged local files if user closes/cancels without saving
    DisposableEffect(Unit) {
        onDispose {
            if (!didSave) {
                pendingAttachments.forEach { IdeaAttachmentHelper.deleteAttachmentFiles(context, it) }
            }
        }
    }

    fun stageUris(uris: List<Uri>, type: AttachmentType) {
        if (uris.isEmpty()) return
        scope.launch {
            isProcessingAttachments = true
            attachmentStatusMessage = null
            val existingSigs = visibleAttachments.mapNotNull { it.contentSignature.takeIf { s -> s.isNotBlank() } }.toMutableSet()
            var addedCount = 0
            var duplicateCount = 0
            val errors = mutableListOf<String>()

            for (uri in uris) {
                when (val result = IdeaAttachmentHelper.stageAttachment(
                    context = context,
                    uri = uri,
                    requestedType = type,
                    existingSignatures = existingSigs,
                    ideaId = existingIdea?.id ?: 0L
                )) {
                    is AttachmentStageResult.Success -> {
                        pendingAttachments.add(result.attachment)
                        if (result.attachment.contentSignature.isNotBlank()) {
                            existingSigs.add(result.attachment.contentSignature)
                        }
                        addedCount++
                        titleError = false
                    }
                    is AttachmentStageResult.Duplicate -> duplicateCount++
                    is AttachmentStageResult.InsufficientStorage -> {
                        errors.add("Not enough storage for \"${result.fileName}\" (need ~${result.requiredMb} MB, ${result.availableMb} MB free).")
                    }
                    is AttachmentStageResult.Error -> errors.add(result.message)
                }
            }

            isProcessingAttachments = false
            attachmentStatusMessage = when {
                errors.isNotEmpty() -> errors.first()
                duplicateCount > 0 && addedCount == 0 -> "Skipped $duplicateCount duplicate file(s) already attached."
                duplicateCount > 0 -> "Added $addedCount file(s). Skipped $duplicateCount duplicate(s)."
                else -> null
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris -> stageUris(uris, AttachmentType.PHOTO) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris -> stageUris(uris, AttachmentType.VIDEO) }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> stageUris(uris, AttachmentType.AUDIO) }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> stageUris(uris, AttachmentType.DOCUMENT) }

    val replacePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val oldTarget = replaceTarget
        replaceTarget = null
        if (uri != null && oldTarget != null) {
            scope.launch {
                isProcessingAttachments = true
                attachmentStatusMessage = null
                val existingSigs = visibleAttachments
                    .filterNot { it === oldTarget || (it.id != 0L && it.id == oldTarget.id) }
                    .mapNotNull { it.contentSignature.takeIf { s -> s.isNotBlank() } }
                    .toSet()
                when (val result = IdeaAttachmentHelper.stageAttachment(
                    context = context,
                    uri = uri,
                    requestedType = oldTarget.attachmentType,
                    existingSignatures = existingSigs,
                    ideaId = existingIdea?.id ?: 0L
                )) {
                    is AttachmentStageResult.Success -> {
                        if (oldTarget.id == 0L) {
                            val idx = pendingAttachments.indexOf(oldTarget)
                            if (idx >= 0) pendingAttachments[idx] = result.attachment
                            else pendingAttachments.add(result.attachment)
                            IdeaAttachmentHelper.deleteAttachmentFiles(context, oldTarget)
                        } else {
                            if (oldTarget.id !in removedAttachmentIds) removedAttachmentIds.add(oldTarget.id)
                            pendingAttachments.add(result.attachment)
                        }
                        attachmentStatusMessage = "Replaced with \"${result.attachment.fileName}\"."
                    }
                    is AttachmentStageResult.Duplicate -> {
                        attachmentStatusMessage = "That file is already attached to this entry."
                    }
                    is AttachmentStageResult.InsufficientStorage -> {
                        attachmentStatusMessage = "Not enough storage for \"${result.fileName}\"."
                    }
                    is AttachmentStageResult.Error -> {
                        attachmentStatusMessage = result.message
                    }
                }
                isProcessingAttachments = false
            }
        }
    }

    fun handleRemoveAttachmentConfirmed(target: IdeaAttachmentEntity) {
        if (target.id == 0L) {
            pendingAttachments.remove(target)
            IdeaAttachmentHelper.deleteAttachmentFiles(context, target)
        } else {
            if (target.id !in removedAttachmentIds) {
                removedAttachmentIds.add(target.id)
            }
        }
    }

    fun handleOpenAttachment(item: IdeaAttachmentEntity) {
        val idx = visibleAttachments.indexOfFirst {
            it === item || (it.id != 0L && it.id == item.id) || (it.localPath != null && it.localPath == item.localPath)
        }.coerceAtLeast(0)
        previewingIndex = idx
    }

    fun handleScanOcr(item: IdeaAttachmentEntity) {
        val uri = IdeaAttachmentHelper.resolveViewableUri(context, item)
        if (uri != null && onScanAttachmentOcr != null) {
            previewingIndex = null
            onScanAttachmentOcr(uri)
        } else {
            attachmentStatusMessage = "Could not open image for OCR scanning."
        }
    }

    val mergedFolders = remember(availableFolders, folderName) {
        (listOf("General", "Ideas", "Personal", "Projects", "Reference") + availableFolders + listOf(folderName))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingIdea == null) "New Idea / Memory" else "Edit Idea / Memory",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (existingIdea != null && onDelete != null) {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete entry",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (it.isNotBlank()) titleError = false
                },
                label = { Text("Title *") },
                placeholder = { Text("e.g. App design concept, Locker code, Book takeaway...") },
                isError = titleError,
                supportingText = if (titleError) {
                    { Text("Please enter a title or thought") }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("Details / Content") },
                placeholder = { Text("Write freely—ideas, facts to remember, plans, or notes...") },
                minLines = 4,
                maxLines = 10,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            IdeaEditorAttachmentsSection(
                attachments = visibleAttachments,
                isProcessing = isProcessingAttachments,
                statusMessage = attachmentStatusMessage,
                onDismissStatus = { attachmentStatusMessage = null },
                onAddPhotosClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onAddVideosClick = {
                    videoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                },
                onAddAudioClick = {
                    audioPickerLauncher.launch(arrayOf("audio/*"))
                },
                onAddDocumentsClick = {
                    documentPickerLauncher.launch(arrayOf("*/*"))
                },
                onOpenAttachment = ::handleOpenAttachment,
                onShareAttachment = { item ->
                    val res = IdeaAttachmentHelper.shareAttachment(context, item)
                    if (!res.success && !res.message.isNullOrBlank()) {
                        attachmentStatusMessage = res.message
                    }
                },
                onReplaceAttachment = { item ->
                    replaceTarget = item
                    val mimeFilter = when (item.attachmentType) {
                        AttachmentType.PHOTO -> arrayOf("image/*")
                        AttachmentType.VIDEO -> arrayOf("video/*")
                        AttachmentType.AUDIO -> arrayOf("audio/*")
                        AttachmentType.DOCUMENT -> arrayOf("*/*")
                    }
                    replacePickerLauncher.launch(mimeFilter)
                },
                onScanTextAttachment = if (onScanAttachmentOcr != null) ::handleScanOcr else null,
                onRequestRemoveAttachment = { item -> removeCandidate = item }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Entry Type",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IdeaCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = entryType == cat,
                            onClick = { entryType = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Folder",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { showNewFolderDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Folder")
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    mergedFolders.forEach { folder ->
                        FilterChip(
                            selected = folderName.equals(folder, ignoreCase = true),
                            onClick = { folderName = folder },
                            label = { Text(folder) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tags",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newTagInput,
                        onValueChange = { newTagInput = it },
                        placeholder = { Text("Add a tag (e.g. career, quotes)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val clean = newTagInput.trim().replace(",", "")
                            if (clean.isNotEmpty() && tags.none { it.equals(clean, ignoreCase = true) }) {
                                tags.add(clean)
                                newTagInput = ""
                            }
                        }
                    ) {
                        Text("Add")
                    }
                }
                if (tags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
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
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text("Pin to top", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "Keep this entry easy to find at the top",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(checked = isPinned, onCheckedChange = { isPinned = it })
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Saved locally in Ideas & Memory only. Never creates tasks, alarms, or notifications.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                        val trimmedContent = content.trim()
                        val resolvedTitle = trimmedTitle.ifBlank {
                            trimmedContent.lineSequence().firstOrNull { it.isNotBlank() }?.take(80)
                                ?: visibleAttachments.firstOrNull()?.fileName?.substringBeforeLast('.')?.take(80)
                                ?: if (visibleAttachments.isNotEmpty()) "Attached Media" else ""
                        }
                        if (resolvedTitle.isBlank()) {
                            titleError = true
                            return@Button
                        }
                        didSave = true
                        onSave(
                            IdeaMemoryEntity(
                                id = existingIdea?.id ?: 0L,
                                title = resolvedTitle,
                                content = trimmedContent,
                                entryType = entryType,
                                folderName = folderName.trim().ifBlank { "General" },
                                tagsCsv = tags.joinToString(","),
                                isPinned = isPinned,
                                sourceSavedItemId = existingIdea?.sourceSavedItemId,
                                createdAtMillis = existingIdea?.createdAtMillis ?: System.currentTimeMillis(),
                                updatedAtMillis = System.currentTimeMillis()
                            ),
                            pendingAttachments.toList(),
                            removedAttachmentIds.toList()
                        )
                    },
                    enabled = !isProcessingAttachments,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (existingIdea == null) "Save to Memory" else "Update Entry", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showNewFolderDialog) {
        var customFolder by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create Folder") },
            text = {
                OutlinedTextField(
                    value = customFolder,
                    onValueChange = { customFolder = it },
                    label = { Text("Folder name") },
                    placeholder = { Text("e.g. Recipes, Finance, Reading") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = customFolder.trim()
                        if (clean.isNotEmpty()) {
                            folderName = clean
                        }
                        showNewFolderDialog = false
                    }
                ) {
                    Text("Use Folder")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteConfirm && existingIdea != null && onDelete != null) {
        val attachCount = visibleAttachments.size
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this entry?") },
            text = {
                Text(
                    if (attachCount > 0) {
                        "\"${existingIdea.title}\" and its $attachCount attachment(s) will be permanently removed from Ideas & Memory."
                    } else {
                        "\"${existingIdea.title}\" will be permanently removed from Ideas & Memory."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existingIdea.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    removeCandidate?.let { target ->
        ConfirmRemoveAttachmentDialog(
            attachment = target,
            onDismiss = { removeCandidate = null },
            onConfirm = {
                removeCandidate = null
                handleRemoveAttachmentConfirmed(target)
            }
        )
    }

    previewingIndex?.let { startIndex ->
        UnifiedAttachmentPreviewDialog(
            attachments = visibleAttachments,
            initialIndex = startIndex,
            onDismiss = { previewingIndex = null },
            onShare = { target ->
                val res = IdeaAttachmentHelper.shareAttachment(context, target)
                if (!res.success && !res.message.isNullOrBlank()) {
                    attachmentStatusMessage = res.message
                }
            },
            onOpenExternally = { target ->
                val res = IdeaAttachmentHelper.openAttachmentExternally(context, target)
                if (!res.success && !res.message.isNullOrBlank()) {
                    attachmentStatusMessage = res.message
                }
            },
            onReplace = { target ->
                replaceTarget = target
                val mimeFilter = when (target.attachmentType) {
                    AttachmentType.PHOTO -> arrayOf("image/*")
                    AttachmentType.VIDEO -> arrayOf("video/*")
                    AttachmentType.AUDIO -> arrayOf("audio/*")
                    AttachmentType.DOCUMENT -> arrayOf("*/*")
                }
                replacePickerLauncher.launch(mimeFilter)
            },
            onScanText = if (onScanAttachmentOcr != null) ::handleScanOcr else null,
            onRemove = { target -> handleRemoveAttachmentConfirmed(target) }
        )
    }
}

