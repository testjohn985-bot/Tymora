package com.cadence.tasks.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.tasks.data.local.SavedItemEntity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.local.TaskWithDetails
import com.cadence.tasks.data.model.SavedContentType
import com.cadence.tasks.domain.SaveAnythingParser
import com.cadence.tasks.ui.components.CompactQuickInputField
import com.cadence.tasks.ui.components.DirectionAwareCollapsibleLayout
import com.cadence.tasks.ui.components.ExpandableCompactSearchBar
import com.cadence.tasks.ui.components.rememberDirectionAwareCollapsibleController
import com.cadence.tasks.ui.theme.TymoraTheme
import com.cadence.tasks.ui.viewmodel.SavedFilterState
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SaveAnythingScreen(
    items: List<SavedItemEntity>,
    allItems: List<SavedItemEntity>,
    allTasks: List<TaskWithDetails>,
    filterState: SavedFilterState,
    onSearchChange: (String) -> Unit,
    onContentTypeChange: (SavedContentType?) -> Unit,
    onCategoryChange: (String?) -> Unit,
    onTagChange: (String?) -> Unit,
    onTogglePinnedOnly: () -> Unit,
    onToggleUnviewedOnly: () -> Unit,
    onClearFilters: () -> Unit,
    onQuickSaveInput: (rawInput: String) -> Unit,
    onItemClick: (SavedItemEntity) -> Unit,
    onOpenUrl: (String) -> Unit,
    onTogglePin: (SavedItemEntity) -> Unit,
    onToggleViewed: (SavedItemEntity) -> Unit,
    onCancelReminder: (SavedItemEntity) -> Unit,
    onDeleteItem: (SavedItemEntity, deleteLinkedReminder: Boolean) -> Unit,
    onCopyToIdeas: (SavedItemEntity) -> Unit,
    onMoveToIdeas: (SavedItemEntity, deleteLinkedReminder: Boolean) -> Unit,
    onConvertToTask: (SavedItemEntity) -> Unit,
    onAddClick: () -> Unit
) {
    var quickUrlInput by remember { mutableStateOf("") }
    var isSearchExpanded by remember { mutableStateOf(filterState.searchQuery.isNotBlank()) }
    val collapseController = rememberDirectionAwareCollapsibleController()
    val listState = rememberLazyListState()
    var deleteCandidate by remember { mutableStateOf<SavedItemEntity?>(null) }
    var moveCandidate by remember { mutableStateOf<SavedItemEntity?>(null) }

    LaunchedEffect(filterState.searchQuery) {
        if (filterState.searchQuery.isNotBlank() && !isSearchExpanded) {
            isSearchExpanded = true
        }
    }

    val tasksById = remember(allTasks) {
        allTasks.associate { it.task.id to it.task }
    }
    val availableCategories = remember(allItems) {
        allItems.map { it.categoryName.ifBlank { "General" } }.distinct().sorted()
    }
    val availableTags = remember(allItems) {
        allItems.flatMap { it.tagList() }.distinct().sorted()
    }
    val hasActiveFilter = filterState.searchQuery.isNotBlank() ||
        filterState.contentType != null ||
        filterState.categoryName != null ||
        filterState.tag != null ||
        filterState.pinnedOnly ||
        filterState.unviewedOnly

    fun submitQuickUrl() {
        val trimmed = quickUrlInput.trim()
        if (trimmed.isNotBlank()) {
            onQuickSaveInput(trimmed)
            quickUrlInput = ""
        }
    }

    DirectionAwareCollapsibleLayout(
        controller = collapseController,
        listState = listState,
        modifier = Modifier.fillMaxSize(),
        header = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header with compact Search icon button + Save button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Save Anything",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Videos, reels, articles, quotes & images · Offline library",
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
                                contentDescription = if (isSearchExpanded) "Hide search" else "Search saved items",
                                tint = if (isSearchExpanded || filterState.searchQuery.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        FilledTonalButton(
                            onClick = onAddClick,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save")
                        }
                    }
                }

                // Compact Quick Add Input Box (above Search)
                CompactQuickInputField(
                    value = quickUrlInput,
                    onValueChange = { quickUrlInput = it },
                    placeholder = "Paste a link or quote...",
                    leadingIcon = Icons.Rounded.Link,
                    leadingIconTint = MaterialTheme.colorScheme.primary,
                    singleLine = true,
                    onSubmit = ::submitQuickUrl,
                    trailingIcon = if (quickUrlInput.isNotBlank()) {
                        {
                            IconButton(
                                onClick = ::submitQuickUrl,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Send,
                                    contentDescription = "Save only (no reminder)",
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
                    placeholder = "Search title, URL, note, or tags...",
                    onClose = { isSearchExpanded = false },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp)
                )

                // Content type & status filters
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = filterState.pinnedOnly,
                            onClick = onTogglePinnedOnly,
                            label = { Text("Pinned") },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterState.unviewedOnly,
                            onClick = onToggleUnviewedOnly,
                            label = { Text("Unviewed") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterState.contentType == null,
                            onClick = { onContentTypeChange(null) },
                            label = { Text("All (${allItems.size})") }
                        )
                    }
                    items(SavedContentType.entries) { type ->
                        FilterChip(
                            selected = filterState.contentType == type,
                            onClick = {
                                onContentTypeChange(if (filterState.contentType == type) null else type)
                            },
                            label = { Text(type.label) }
                        )
                    }
                }

                if (availableCategories.size > 1 || availableTags.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(availableCategories) { cat ->
                            FilterChip(
                                selected = filterState.categoryName?.equals(cat, ignoreCase = true) == true,
                                onClick = {
                                    onCategoryChange(if (filterState.categoryName?.equals(cat, ignoreCase = true) == true) null else cat)
                                },
                                label = { Text(cat) },
                                leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(14.dp)) }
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
                if (items.isEmpty()) {
                    item(key = "saved_empty_state") {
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
                                    imageVector = Icons.Rounded.Bookmarks,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(56.dp)
                                )
                                Text(
                                    text = if (hasActiveFilter) "No matching saved items" else "Your Save Anything library is empty",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (hasActiveFilter) {
                                        "Try clearing filters or searching with different keywords."
                                    } else {
                                        "Share links or images directly from YouTube, Instagram, Chrome, or other apps—or paste links and quotes above with optional reminders."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (hasActiveFilter) {
                                    TextButton(onClick = onClearFilters) { Text("Clear all filters") }
                                } else {
                                    Button(onClick = onAddClick, shape = RoundedCornerShape(12.dp)) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Save First Item")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(items, key = { it.id }) { item ->
                        SavedItemCard(
                            item = item,
                            linkedTask = item.linkedTaskId?.let { tasksById[it] },
                            onClick = { onItemClick(item) },
                            onOpenUrl = {
                                if (item.url.isNotBlank()) onOpenUrl(item.url)
                            },
                            onTogglePin = { onTogglePin(item) },
                            onToggleViewed = { onToggleViewed(item) },
                            onCancelReminder = { onCancelReminder(item) },
                            onCopyToIdeas = { onCopyToIdeas(item) },
                            onMoveToIdeas = {
                                if (item.linkedTaskId != null) {
                                    moveCandidate = item
                                } else {
                                    onMoveToIdeas(item, false)
                                }
                            },
                            onConvertToTask = { onConvertToTask(item) },
                            onDelete = { deleteCandidate = item }
                        )
                    }
                }
            }
        }
    )

    deleteCandidate?.let { target ->
        val hasLinked = target.linkedTaskId != null && tasksById[target.linkedTaskId] != null
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete saved item?") },
            text = {
                Text(
                    if (hasLinked) {
                        "\"${target.title}\" has a linked reminder. Delete both the saved item and its reminder, or keep the reminder?"
                    } else {
                        "\"${target.title}\" will be permanently deleted from Save Anything."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteItem(target, true)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (hasLinked) "Delete Both" else "Delete")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
                    if (hasLinked) {
                        TextButton(
                            onClick = {
                                onDeleteItem(target, false)
                                deleteCandidate = null
                            }
                        ) {
                            Text("Keep Reminder")
                        }
                    }
                }
            }
        )
    }

    moveCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { moveCandidate = null },
            title = { Text("Move to Ideas & Memory?") },
            text = {
                Text("\"${target.title}\" has a linked reminder. Cancel that reminder when moving, or keep the reminder active?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMoveToIdeas(target, true)
                        moveCandidate = null
                    }
                ) {
                    Text("Move & Cancel Reminder")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { moveCandidate = null }) { Text("Cancel") }
                    TextButton(
                        onClick = {
                            onMoveToIdeas(target, false)
                            moveCandidate = null
                        }
                    ) {
                        Text("Move & Keep Reminder")
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedItemCard(
    item: SavedItemEntity,
    linkedTask: TaskEntity?,
    onClick: () -> Unit,
    onOpenUrl: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleViewed: () -> Unit,
    onCancelReminder: () -> Unit,
    onCopyToIdeas: () -> Unit,
    onMoveToIdeas: () -> Unit,
    onConvertToTask: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val thumbnailBitmap = remember(item.thumbnailPath) {
        item.thumbnailPath?.let { path ->
            val file = File(path)
            if (file.exists()) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
            } else null
        }
    }

    val platformDetail = remember(item.url, item.contentType) {
        SaveAnythingParser.extractPlatformDetail(item.url, item.contentType)
    }

    val savedDateLabel = remember(item.createdAtMillis) {
        val zone = ZoneId.systemDefault()
        val zdt = Instant.ofEpochMilli(item.createdAtMillis).atZone(zone)
        val today = LocalDate.now(zone)
        when (zdt.toLocalDate()) {
            today -> "Saved today"
            today.minusDays(1) -> "Saved yesterday"
            else -> "Saved ${zdt.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))}"
        }
    }

    val reminderSummary = remember(linkedTask) {
        linkedTask?.let { task ->
            val zone = ZoneId.systemDefault()
            val trig = task.effectiveTriggerMillis()
            when {
                task.isCompleted -> "Reminder done"
                trig != null -> {
                    val zdt = Instant.ofEpochMilli(trig).atZone(zone)
                    "Reminder · ${zdt.format(DateTimeFormatter.ofPattern("MMM d, h:mm a"))}"
                }
                else -> null
            }
        }
    }

    val extendedColors = TymoraTheme.colors
    val (badgeContainer, badgeText, typeIcon) = when (item.contentType) {
        SavedContentType.YOUTUBE -> Triple(
            extendedColors.catPeach, extendedColors.onCatPeach, Icons.Rounded.PlayCircle
        )
        SavedContentType.INSTAGRAM -> Triple(
            MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Icons.Rounded.PlayCircle
        )
        SavedContentType.WEBSITE -> Triple(
            extendedColors.catSky, extendedColors.onCatSky, Icons.Rounded.Public
        )
        SavedContentType.IMAGE -> Triple(
            extendedColors.catSage, extendedColors.onCatSage, Icons.Rounded.Image
        )
        SavedContentType.QUOTE -> Triple(
            extendedColors.catAmber, extendedColors.onCatAmber, Icons.Rounded.FormatQuote
        )
        else -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.Description
        )
    }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.isViewed) 0.72f else 1f)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = if (item.isPinned) {
            CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
            )
        } else {
            CardDefaults.elevatedCardColors()
        }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top badge + actions row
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
                    Surface(color = badgeContainer, shape = RoundedCornerShape(8.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(typeIcon, contentDescription = null, tint = badgeText, modifier = Modifier.size(13.dp))
                            Text(
                                text = platformDetail.ifBlank { item.contentType.label },
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeText,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (item.categoryName.isNotBlank() && !item.categoryName.equals("General", ignoreCase = true)) {
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = item.categoryName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (SaveAnythingParser.isValidWebUrl(item.url)) {
                        IconButton(onClick = onOpenUrl, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = "Open link",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = onToggleViewed, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = if (item.isViewed) "Mark unviewed" else "Mark viewed",
                            tint = if (item.isViewed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onTogglePin, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = if (item.isPinned) "Unpin" else "Pin",
                            tint = if (item.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More actions", modifier = Modifier.size(18.dp))
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Edit / Reminder") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onClick()
                                }
                            )
                            if (SaveAnythingParser.isValidWebUrl(item.url)) {
                                DropdownMenuItem(
                                    text = { Text("Open Link") },
                                    leadingIcon = { Icon(Icons.Rounded.OpenInNew, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenUrl()
                                    }
                                )
                            }
                            if (linkedTask != null && !linkedTask.isCompleted) {
                                DropdownMenuItem(
                                    text = { Text("Cancel Reminder") },
                                    leadingIcon = { Icon(Icons.Rounded.NotificationsOff, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onCancelReminder()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Copy to Ideas & Memory") },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onCopyToIdeas()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Move to Ideas & Memory") },
                                leadingIcon = { Icon(Icons.Rounded.Lightbulb, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onMoveToIdeas()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Convert to Task / Reminder") },
                                leadingIcon = { Icon(Icons.Rounded.TaskAlt, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onConvertToTask()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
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

            if (thumbnailBitmap != null) {
                Image(
                    bitmap = thumbnailBitmap,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textDecoration = if (item.isViewed) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (item.url.isNotBlank()) {
                Text(
                    text = item.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val displayNote = item.note.ifBlank { item.sharedText }
            if (displayNote.isNotBlank()) {
                Text(
                    text = displayNote,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (reminderSummary != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = reminderSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            val tags = item.tagList()
            if (tags.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                text = savedDateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}
