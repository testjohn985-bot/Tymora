package com.cadence.tasks.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.cadence.tasks.data.local.CategoryEntity
import com.cadence.tasks.data.local.SubtaskEntity
import com.cadence.tasks.data.local.TaskWithDetails
import com.cadence.tasks.data.model.Priority
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.ui.components.TaskCard
import com.cadence.tasks.ui.viewmodel.PermissionStatus
import com.cadence.tasks.ui.viewmodel.TaskFilter
import com.cadence.tasks.ui.viewmodel.TaskFilterState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TasksScreen(
    tasks: List<TaskWithDetails>,
    allTasks: List<TaskWithDetails>,
    categories: List<CategoryEntity>,
    filterState: TaskFilterState,
    permissionStatus: PermissionStatus,
    onRequestNotificationPermission: () -> Unit,
    onRequestExactAlarmPermission: () -> Unit,
    onSearchChange: (String) -> Unit,
    onQuickFilterChange: (TaskFilter) -> Unit,
    onCategoryFilterChange: (Long?) -> Unit,
    onPriorityFilterChange: (Priority?) -> Unit,
    onReminderModeFilterChange: (ReminderMode?) -> Unit,
    onTagFilterChange: (String?) -> Unit,
    onClearExtraFilters: () -> Unit,
    onToggleComplete: (Long) -> Unit,
    onReopenTask: (Long) -> Unit,
    onTaskClick: (TaskWithDetails) -> Unit,
    onToggleSubtask: (SubtaskEntity) -> Unit,
    onSnoozeClick: (TaskWithDetails) -> Unit,
    onAddTaskClick: () -> Unit,
    onSmartImportClick: (() -> Unit)? = null,
    onProgressClick: (() -> Unit)? = null
) {
    var showFilterSheet by remember { mutableStateOf(false) }

    val availableTags = remember(allTasks) {
        allTasks.flatMap { it.task.tagList() }.distinct().sorted()
    }
    val hasExtraFilters = filterState.categoryId != null ||
        filterState.priority != null ||
        filterState.reminderMode != null ||
        filterState.tag != null

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Tasks",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "All active items, checklists & reminders",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onProgressClick != null) {
                    IconButton(onClick = onProgressClick) {
                        Icon(
                            imageVector = Icons.Outlined.Insights,
                            contentDescription = "Progress & history",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (onSmartImportClick != null) {
                    IconButton(onClick = onSmartImportClick) {
                        Icon(
                            imageVector = Icons.Outlined.DocumentScanner,
                            contentDescription = "Smart Import",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Permission banner if notifications or exact alarms are disabled
        if (!permissionStatus.hasNotifications || !permissionStatus.canExactAlarms) {
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (!permissionStatus.hasNotifications) {
                                "Notifications are off — enable them so reminders can alert you."
                            } else {
                                "Exact alarms need permission for on-time alarm ringing."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!permissionStatus.hasNotifications) {
                            Button(onClick = onRequestNotificationPermission) {
                                Text("Enable Notifications")
                            }
                        }
                        if (!permissionStatus.canExactAlarms) {
                            Button(onClick = onRequestExactAlarmPermission) {
                                Text("Allow Exact Alarms")
                            }
                        }
                    }
                }
            }
        }

        // Search + filter button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = filterState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search tasks, tags, notes...") },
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
                modifier = Modifier.weight(1f)
            )

            FilterChip(
                selected = hasExtraFilters,
                onClick = { showFilterSheet = true },
                label = { Text("Filters") },
                leadingIcon = {
                    Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            )
        }

        // Quick Filter Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(TaskFilter.entries) { filter ->
                FilterChip(
                    selected = filterState.quickFilter == filter,
                    onClick = { onQuickFilterChange(filter) },
                    label = { Text(filter.label) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (tasks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (filterState.searchQuery.isNotBlank() || hasExtraFilters) {
                        "No tasks match your filters"
                    } else {
                        "No tasks here yet"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Add a task with a checklist, notification, or continuous alarm.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                if (hasExtraFilters) {
                    TextButton(onClick = onClearExtraFilters) {
                        Text("Clear Filters")
                    }
                } else {
                    Button(onClick = onAddTaskClick) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Create Task")
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp, top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(tasks, key = { it.task.id }) { item ->
                    TaskCard(
                        item = item,
                        onToggleComplete = {
                            if (item.task.isCompleted) onReopenTask(item.task.id)
                            else onToggleComplete(item.task.id)
                        },
                        onClick = { onTaskClick(item) },
                        onToggleSubtask = onToggleSubtask,
                        onSnoozeClick = { onSnoozeClick(item) }
                    )
                }
            }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Filter Tasks", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = {
                        onClearExtraFilters()
                        showFilterSheet = false
                    }) {
                        Text("Reset")
                    }
                }

                Text("Category", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filterState.categoryId == null,
                        onClick = { onCategoryFilterChange(null) },
                        label = { Text("All") }
                    )
                    categories.forEach { cat ->
                        FilterChip(
                            selected = filterState.categoryId == cat.id,
                            onClick = { onCategoryFilterChange(cat.id) },
                            label = { Text(cat.name) }
                        )
                    }
                }

                Text("Priority", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filterState.priority == null,
                        onClick = { onPriorityFilterChange(null) },
                        label = { Text("Any") }
                    )
                    Priority.entries.forEach { p ->
                        FilterChip(
                            selected = filterState.priority == p,
                            onClick = { onPriorityFilterChange(p) },
                            label = { Text(p.label) }
                        )
                    }
                }

                Text("Reminder Mode", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filterState.reminderMode == null,
                        onClick = { onReminderModeFilterChange(null) },
                        label = { Text("Any") }
                    )
                    listOf(
                        ReminderMode.NONE to "Task Only",
                        ReminderMode.NOTIFICATION to "Notification",
                        ReminderMode.ALARM to "Alarm"
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = filterState.reminderMode == mode,
                            onClick = { onReminderModeFilterChange(mode) },
                            label = { Text(label) }
                        )
                    }
                }

                if (availableTags.isNotEmpty()) {
                    Text("Tag", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = filterState.tag == null,
                            onClick = { onTagFilterChange(null) },
                            label = { Text("Any") }
                        )
                        availableTags.forEach { tag ->
                            FilterChip(
                                selected = filterState.tag == tag,
                                onClick = { onTagFilterChange(tag) },
                                label = { Text("#$tag") }
                            )
                        }
                    }
                }
            }
        }
    }
}
