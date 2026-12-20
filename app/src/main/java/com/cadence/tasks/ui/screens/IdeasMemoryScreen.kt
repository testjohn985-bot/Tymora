package com.cadence.tasks.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.cadence.tasks.data.local.AttachmentStageResult
import com.cadence.tasks.data.local.IdeaAttachmentEntity
import com.cadence.tasks.data.local.IdeaAttachmentHelper
import com.cadence.tasks.data.local.IdeaMemoryEntity
import com.cadence.tasks.data.model.AttachmentType
import com.cadence.tasks.data.model.IdeaCategory
import com.cadence.tasks.ui.components.CompactQuickInputField
import com.cadence.tasks.ui.components.ConfirmRemoveAttachmentDialog
import com.cadence.tasks.ui.components.DirectionAwareCollapsibleLayout
import com.cadence.tasks.ui.components.ExpandableCompactSearchBar
import com.cadence.tasks.ui.components.IdeaCardAttachmentsPreview
import com.cadence.tasks.ui.components.UnifiedAttachmentPreviewDialog
import com.cadence.tasks.ui.components.rememberDirectionAwareCollapsibleController
import com.cadence.tasks.ui.viewmodel.IdeasFilterState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdeasMemoryScreen(
    ideas: List<IdeaMemoryEntity>,
    allIdeas: List<IdeaMemoryEntity>,
    attachmentsByIdeaId: Map<Long, List<IdeaAttachmentEntity>> = emptyMap(),
    filterState: IdeasFilterState,
    onSearchChange: (String) -> Unit,
    onEntryTypeChange: (IdeaCategory?) -> Unit,
    onFolderChange: (String?) -> Unit,
    onTagChange: (String?) -> Unit,
    onTogglePinnedOnly: () -> Unit,
    onClearFilters: () -> Unit,
    onQuickSaveIdea: (title: String, content: String) -> Unit,
    onIdeaClick: (IdeaMemoryEntity) -> Unit,
    onTogglePin: (IdeaMemoryEntity) -> Unit,
    onDeleteIdea: (IdeaMemoryEntity) -> Unit,
    onRemoveAttachment: (IdeaAttachmentEntity) -> Unit = {},
    onReplaceAttachment: ((IdeaAttachmentEntity, IdeaAttachmentEntity) -> Unit)? = null,
    onScanAttachmentOcr: ((Uri) -> Unit)? = null,
    onAttachmentStatus: (String) -> Unit = {},
    onCopyToSaveAnything: (IdeaMemoryEntity) -> Unit,
    onMoveToSaveAnything: (IdeaMemoryEntity) -> Unit,
    onCreateTaskFromIdea: (IdeaMemoryEntity) -> Unit,
    onAddIdeaClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var quickCaptureText by remember { mutableStateOf("") }
    var isSearchExpanded by remember { mutableStateOf(filterState.searchQuery.isNotBlank()) }
    val collapseController = rememberDirectionAwareCollapsibleController()
    val listState = rememberLazyListState()
    var deleteCandidate by remember { mutableStateOf<IdeaMemoryEntity?>(null) }
    var removeAttachmentCandidate by remember { mutableStateOf<IdeaAttachmentEntity?>(null) }
    var previewingSet by remember { mutableStateOf<Pair<List<IdeaAttachmentEntity>, Int>?>(null) }
    var replaceTarget by remember { mutableStateOf<IdeaAttachmentEntity?>(null) }

    LaunchedEffect(filterState.searchQuery) {
        if (filterState.searchQuery.isNotBlank() && !isSearchExpanded) {
            isSearchExpanded = true
        }
    }

    val replacePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val oldTarget = replaceTarget
        replaceTarget = null
        if (uri != null && oldTarget != null && onReplaceAttachment != null) {
            scope.launch {
                val siblings = attachmentsByIdeaId[oldTarget.ideaId].orEmpty()
                val existingSigs = siblings
                    .filterNot { it.id == oldTarget.id }
                    .mapNotNull { it.contentSignature.takeIf { s -> s.isNotBlank() } }
                    .toSet()
                when (val result = IdeaAttachmentHelper.stageAttachment(
                    context = context,
                    uri = uri,
                    requestedType = oldTarget.attachmentType,
                    existingSignatures = existingSigs,
                    ideaId = oldTarget.ideaId
                )) {
                    is AttachmentStageResult.Success -> {
                        onReplaceAttachment(oldTarget, result.attachment)
                        onAttachmentStatus("Replaced with \"${result.attachment.fileName}\"")
                    }
                    is AttachmentStageResult.Duplicate -> {
                        onAttachmentStatus("That file is already attached to this idea.")
                    }
                    is AttachmentStageResult.InsufficientStorage -> {
                        onAttachmentStatus("Not enough storage for \"${result.fileName}\".")
                    }
                    is AttachmentStageResult.Error -> {
                        onAttachmentStatus(result.message)
                    }
                }
            }
        }
    }

    fun launchReplace(att: IdeaAttachmentEntity) {
        replaceTarget = att
        val mimeFilter = when (att.attachmentType) {
            AttachmentType.PHOTO -> arrayOf("image/*")
            AttachmentType.VIDEO -> arrayOf("video/*")
            AttachmentType.AUDIO -> arrayOf("audio/*")
            AttachmentType.DOCUMENT -> arrayOf("*/*")
        }
        replacePickerLauncher.launch(mimeFilter)
    }

    fun launchOcr(att: IdeaAttachmentEntity) {
        val uri = IdeaAttachmentHelper.resolveViewableUri(context, att)
        if (uri != null && onScanAttachmentOcr != null) {
            previewingSet = null
            onScanAttachmentOcr(uri)
        } else {
            onAttachmentStatus("Could not open image for OCR scanning.")
        }
    }

    val availableFolders = remember(allIdeas) {
        allIdeas.map { it.folderName.ifBlank { "General" } }.distinct().sorted()
    }
    val availableTags = remember(allIdeas) {
        allIdeas.flatMap { it.tagList() }.distinct().sorted()
    }
    val hasActiveFilter = filterState.searchQuery.isNotBlank() ||
        filterState.entryType != null ||
        filterState.folderName != null ||
        filterState.tag != null ||
        filterState.pinnedOnly

    fun submitQuickCapture() {
        val trimmed = quickCaptureText.trim()
        if (trimmed.isNotBlank()) {
            val lines = trimmed.lines()
            val first = lines.firstOrNull().orEmpty().take(90)
            val rest = lines.drop(1).joinToString("\n").trim()
            onQuickSaveIdea(first, rest)
            quickCaptureText = ""
        }
    }

    DirectionAwareCollapsibleLayout(
        controller = collapseController,
        listState = listState,
        modifier = Modifier.fillMaxSize(),
        header = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header with compact Search icon button + New Entry button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ideas & Memory",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Personal knowledge space · No alarms or reminders",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (isSearchExpanded) {
                                    onSearchChange("")
                                    isSearchExpanded = false
                                } else {
                                    collapseController.expand()
                                    isSearchExpanded = true
                                }
                            },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = if (isSearchExpanded) "Hide search" else "Search ideas",
                                tint = if (isSearchExpanded || filterState.searchQuery.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        FilledTonalButton(
                            onClick = onAddIdeaClick,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Entry")
                        }
                    }
                }

                // Compact Quick Add Input Box (above Search)
                CompactQuickInputField(
                    value = quickCaptureText,
                    onValueChange = { quickCaptureText = it },
                    placeholder = "Jot down an idea or note to remember...",
                    leadingIcon = Icons.Rounded.Lightbulb,
                    leadingIconTint = MaterialTheme.colorScheme.tertiary,
                    singleLine = false,
                    maxLines = 2,
                    onSubmit = ::submitQuickCapture,
                    trailingIcon = if (quickCaptureText.isNotBlank()) {
                        {
                            IconButton(
                                onClick = ::submitQuickCapture,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Send,
                                    contentDescription = "Save to Ideas & Memory",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else null,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                // Expandable compact search bar (revealed by tapping Search icon)
                ExpandableCompactSearchBar(
                    visible = isSearchExpanded,
                    query = filterState.searchQuery,
                    onQueryChange = onSearchChange,
                    placeholder = "Search ideas, folders, or tags...",
                    onClose = { isSearchExpanded = false },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp)
                )

                // Filter chips (Pinned + Entry Types)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = filterState.pinnedOnly,
                            onClick = onTogglePinnedOnly,
                            label = { Text("Pinned") },
                            leadingIcon = {
                                Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterState.entryType == null,
                            onClick = { onEntryTypeChange(null) },
                            label = { Text("All (${allIdeas.size})") }
                        )
                    }
                    items(IdeaCategory.entries) { cat ->
                        FilterChip(
                            selected = filterState.entryType == cat,
                            onClick = {
                                onEntryTypeChange(if (filterState.entryType == cat) null else cat)
                            },
                            label = { Text(cat.label) }
                        )
                    }
                }

                // Folder & tag filter strip when available
                if (availableFolders.size > 1 || availableTags.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(availableFolders) { folder ->
                            FilterChip(
                                selected = filterState.folderName?.equals(folder, ignoreCase = true) == true,
                                onClick = {
                                    onFolderChange(if (filterState.folderName?.equals(folder, ignoreCase = true) == true) null else folder)
                                },
                                label = { Text(folder) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                            )
                        }
                        items(availableTags) { tag ->
                            FilterChip(
                                selected = filterState.tag?.equals(tag, ignoreCase = true) == true,
                                onClick = {
                                    onTagChange(if (filterState.tag?.equals(tag, ignoreCase = true) == true) null else tag)
                                },
                                label = { Text("#$tag") }
                            )
                        }
                    }
                }
            }
        },
        content = {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (ideas.isEmpty()) {
                    item(key = "ideas_empty_state") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoStories,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(56.dp)
                                )
                                Text(
                                    text = if (hasActiveFilter) "No matching entries" else "Your Ideas & Memory notebook is empty",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (hasActiveFilter) {
                                        "Try clearing filters or searching with different keywords."
                                    } else {
                                        "Capture ideas, facts to remember, plans that aren't tasks yet, and random thoughts—stored offline with zero alerts."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (hasActiveFilter) {
                                    TextButton(onClick = onClearFilters) {
                                        Text("Clear all filters")
                                    }
                                } else {
                                    Button(onClick = onAddIdeaClick, shape = RoundedCornerShape(12.dp)) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Write First Idea")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(ideas, key = { it.id }) { idea ->
                        val entryAttachments = attachmentsByIdeaId[idea.id].orEmpty()
                        IdeaMemoryCard(
                            idea = idea,
                            attachments = entryAttachments,
                            onClick = { onIdeaClick(idea) },
                            onTogglePin = { onTogglePin(idea) },
                            onOpenAttachment = { att ->
                                val idx = entryAttachments.indexOfFirst { it.id == att.id }.coerceAtLeast(0)
                                previewingSet = entryAttachments to idx
                            },
                            onShareAttachment = { att ->
                                val res = IdeaAttachmentHelper.shareAttachment(context, att)
                                if (!res.success && !res.message.isNullOrBlank()) {
                                    onAttachmentStatus(res.message)
                                }
                            },
                            onReplaceAttachment = if (onReplaceAttachment != null) ::launchReplace else null,
                            onScanTextAttachment = if (onScanAttachmentOcr != null) ::launchOcr else null,
                            onRequestRemoveAttachment = { att ->
                                removeAttachmentCandidate = att
                            },
                            onCopyToSaveAnything = { onCopyToSaveAnything(idea) },
                            onMoveToSaveAnything = { onMoveToSaveAnything(idea) },
                            onCreateTaskFromIdea = { onCreateTaskFromIdea(idea) },
                            onDelete = { deleteCandidate = idea }
                        )
                    }
                }
            }
        }
    )

    deleteCandidate?.let { target ->
        val attachCount = attachmentsByIdeaId[target.id]?.size ?: 0
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete entry?") },
            text = {
                Text(
                    if (attachCount > 0) {
                        "\"${target.title}\" and its $attachCount attachment(s) will be deleted from Ideas & Memory."
                    } else {
                        "\"${target.title}\" will be deleted from Ideas & Memory."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteIdea(target)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    removeAttachmentCandidate?.let { target ->
        ConfirmRemoveAttachmentDialog(
            attachment = target,
            onDismiss = { removeAttachmentCandidate = null },
            onConfirm = {
                removeAttachmentCandidate = null
                onRemoveAttachment(target)
            }
        )
    }

    previewingSet?.let { (items, startIndex) ->
        UnifiedAttachmentPreviewDialog(
            attachments = items,
            initialIndex = startIndex,
            onDismiss = { previewingSet = null },
            onShare = { target ->
                val res = IdeaAttachmentHelper.shareAttachment(context, target)
                if (!res.success && !res.message.isNullOrBlank()) {
                    onAttachmentStatus(res.message)
                }
            },
            onOpenExternally = { target ->
                val res = IdeaAttachmentHelper.openAttachmentExternally(context, target)
                if (!res.success && !res.message.isNullOrBlank()) {
                    onAttachmentStatus(res.message)
                }
            },
            onReplace = if (onReplaceAttachment != null) ::launchReplace else null,
            onScanText = if (onScanAttachmentOcr != null) ::launchOcr else null,
            onRemove = { target ->
                onRemoveAttachment(target)
                val updated = items.filterNot { it.id == target.id }
                previewingSet = if (updated.isEmpty()) null else updated to startIndex.coerceAtMost(updated.lastIndex)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdeaMemoryCard(
    idea: IdeaMemoryEntity,
    attachments: List<IdeaAttachmentEntity>,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onOpenAttachment: (IdeaAttachmentEntity) -> Unit,
    onShareAttachment: (IdeaAttachmentEntity) -> Unit,
    onReplaceAttachment: ((IdeaAttachmentEntity) -> Unit)? = null,
    onScanTextAttachment: ((IdeaAttachmentEntity) -> Unit)? = null,
    onRequestRemoveAttachment: (IdeaAttachmentEntity) -> Unit,
    onCopyToSaveAnything: () -> Unit,
    onMoveToSaveAnything: () -> Unit,
    onCreateTaskFromIdea: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val formattedDate = remember(idea.updatedAtMillis) {
        val zone = ZoneId.systemDefault()
        val zdt = Instant.ofEpochMilli(idea.updatedAtMillis).atZone(zone)
        val today = LocalDate.now(zone)
        when (zdt.toLocalDate()) {
            today -> "Today · ${zdt.format(DateTimeFormatter.ofPattern("h:mm a"))}"
            today.minusDays(1) -> "Yesterday"
            else -> zdt.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
        }
    }

    val typeIcon = when (idea.entryType) {
        IdeaCategory.IDEA -> Icons.Rounded.Lightbulb
        IdeaCategory.NOTE -> Icons.Rounded.Description
        IdeaCategory.IMPORTANT_INFO -> Icons.Rounded.Info
        IdeaCategory.REMEMBER -> Icons.Rounded.AutoStories
        IdeaCategory.PLAN -> Icons.Rounded.Folder
        IdeaCategory.THOUGHT -> Icons.Rounded.Lightbulb
    }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = if (idea.isPinned) {
            CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            )
        } else {
            CardDefaults.elevatedCardColors()
        }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = typeIcon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = idea.entryType.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = idea.folderName.ifBlank { "General" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    if (attachments.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AttachFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "${attachments.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onTogglePin, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = if (idea.isPinned) "Unpin" else "Pin",
                            tint = if (idea.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More actions",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Copy to Save Anything") },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onCopyToSaveAnything()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Move to Save Anything") },
                                leadingIcon = { Icon(Icons.Rounded.Bookmarks, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onMoveToSaveAnything()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Create Task / Reminder") },
                                leadingIcon = { Icon(Icons.Rounded.TaskAlt, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onCreateTaskFromIdea()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }

            Text(
                text = idea.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (idea.content.isNotBlank()) {
                Text(
                    text = idea.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (attachments.isNotEmpty()) {
                IdeaCardAttachmentsPreview(
                    attachments = attachments,
                    onOpenAttachment = onOpenAttachment,
                    onShareAttachment = onShareAttachment,
                    onReplaceAttachment = onReplaceAttachment,
                    onScanTextAttachment = onScanTextAttachment,
                    onRequestRemoveAttachment = onRequestRemoveAttachment
                )
            }

            val tags = idea.tagList()
            if (tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tags.forEach { tag ->
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Text(
                text = "Updated $formattedDate",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}
