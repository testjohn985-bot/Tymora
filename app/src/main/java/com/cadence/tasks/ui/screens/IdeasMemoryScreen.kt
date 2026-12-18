package com.cadence.tasks.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.tasks.data.local.IdeaMemoryEntity
import com.cadence.tasks.data.model.IdeaCategory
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
    onCopyToSaveAnything: (IdeaMemoryEntity) -> Unit,
    onMoveToSaveAnything: (IdeaMemoryEntity) -> Unit,
    onCreateTaskFromIdea: (IdeaMemoryEntity) -> Unit,
    onAddIdeaClick: () -> Unit
) {
    var quickCaptureText by remember { mutableStateOf("") }
    var deleteCandidate by remember { mutableStateOf<IdeaMemoryEntity?>(null) }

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

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ideas & Memory",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Personal knowledge space · No alarms or reminders",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = onAddIdeaClick,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("New Entry")
            }
        }

        // Fast Capture Bar
        OutlinedTextField(
            value = quickCaptureText,
            onValueChange = { quickCaptureText = it },
            placeholder = { Text("Jot down an idea, thought, or info to remember...") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary
                )
            },
            trailingIcon = {
                if (quickCaptureText.isNotBlank()) {
                    IconButton(
                        onClick = {
                            val lines = quickCaptureText.trim().lines()
                            val first = lines.firstOrNull().orEmpty().take(90)
                            val rest = lines.drop(1).joinToString("\n").trim()
                            onQuickSaveIdea(first, rest)
                            quickCaptureText = ""
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Send,
                            contentDescription = "Save to Ideas & Memory",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            maxLines = 3,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(8.dp))

        // Search field
        OutlinedTextField(
            value = filterState.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search ideas, folders, or tags...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (filterState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        // Filter chips (Pinned + Entry Types)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 6.dp),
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

        if (ideas.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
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
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(ideas, key = { it.id }) { idea ->
                    IdeaMemoryCard(
                        idea = idea,
                        onClick = { onIdeaClick(idea) },
                        onTogglePin = { onTogglePin(idea) },
                        onCopyToSaveAnything = { onCopyToSaveAnything(idea) },
                        onMoveToSaveAnything = { onMoveToSaveAnything(idea) },
                        onCreateTaskFromIdea = { onCreateTaskFromIdea(idea) },
                        onDelete = { deleteCandidate = idea }
                    )
                }
            }
        }
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete entry?") },
            text = { Text("\"${target.title}\" will be deleted from Ideas & Memory.") },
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdeaMemoryCard(
    idea: IdeaMemoryEntity,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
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
