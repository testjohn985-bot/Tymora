package com.cadence.tasks.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cadence.tasks.data.local.SubtaskEntity
import com.cadence.tasks.data.local.TaskWithDetails
import com.cadence.tasks.ui.components.TaskCard
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class CalendarViewMode(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month")
}

@Composable
fun CalendarScreen(
    tasks: List<TaskWithDetails>,
    people: List<com.cadence.tasks.data.local.PersonEntity> = emptyList(),
    events: List<com.cadence.tasks.data.local.EventWithPerson> = emptyList(),
    onToggleComplete: (Long) -> Unit,
    onReopenTask: (Long) -> Unit,
    onTaskClick: (TaskWithDetails) -> Unit,
    onToggleSubtask: (SubtaskEntity) -> Unit,
    onSnoozeClick: (TaskWithDetails) -> Unit,
    onAddTaskForDate: (LocalDate) -> Unit,
    onPersonClick: (com.cadence.tasks.data.local.PersonEntity) -> Unit = {},
    onEventClick: (com.cadence.tasks.data.local.EventWithPerson) -> Unit = {},
    onManageEventsClick: (() -> Unit)? = null
) {
    val zone = ZoneId.systemDefault()
    var viewMode by remember { mutableStateOf(CalendarViewMode.MONTH) }
    var selectedDate by remember { mutableStateOf(LocalDate.now(zone)) }

    val tasksByDate = remember(tasks) {
        tasks.filter { it.task.dueAtMillis != null }
            .groupBy { item ->
                Instant.ofEpochMilli(item.task.dueAtMillis!!)
                    .atZone(zone)
                    .toLocalDate()
            }
    }

    val dayTasks = remember(tasksByDate, selectedDate) {
        (tasksByDate[selectedDate] ?: emptyList()).sortedBy { it.task.dueAtMillis ?: Long.MAX_VALUE }
    }

    val dayBirthdays = remember(people, selectedDate) {
        people.filter { person ->
            person.hasBirthday && person.birthMonth == selectedDate.monthValue && person.birthDay == selectedDate.dayOfMonth
        }
    }

    val dayEvents = remember(events, selectedDate, zone) {
        events.filter { item ->
            val eventInstant = Instant.ofEpochMilli(item.event.eventDateMillis)
            val origDate = eventInstant.atZone(zone).toLocalDate()
            val nextDate = com.cadence.tasks.domain.OccasionCalculator.nextEventDate(origDate, item.event.recurrenceType, selectedDate)
            nextDate == selectedDate
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Calendar",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (onManageEventsClick != null) {
                TextButton(onClick = onManageEventsClick) {
                    Text("Important Events")
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            CalendarViewMode.entries.forEachIndexed { idx, mode ->
                SegmentedButton(
                    selected = viewMode == mode,
                    onClick = { viewMode = mode },
                    shape = SegmentedButtonDefaults.itemShape(idx, CalendarViewMode.entries.size)
                ) {
                    Text(mode.label)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Navigation Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = {
                selectedDate = when (viewMode) {
                    CalendarViewMode.DAY -> selectedDate.minusDays(1)
                    CalendarViewMode.WEEK -> selectedDate.minusWeeks(1)
                    CalendarViewMode.MONTH -> selectedDate.minusMonths(1)
                }
            }) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous")
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = when (viewMode) {
                        CalendarViewMode.DAY -> selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy"))
                        CalendarViewMode.WEEK -> {
                            val start = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                            val end = start.plusDays(6)
                            "${start.format(DateTimeFormatter.ofPattern("MMM d"))} – ${end.format(DateTimeFormatter.ofPattern("MMM d"))}"
                        }
                        CalendarViewMode.MONTH -> selectedDate.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selectedDate = LocalDate.now(zone) }) {
                    Text("Today")
                }
                IconButton(onClick = {
                    selectedDate = when (viewMode) {
                        CalendarViewMode.DAY -> selectedDate.plusDays(1)
                        CalendarViewMode.WEEK -> selectedDate.plusWeeks(1)
                        CalendarViewMode.MONTH -> selectedDate.plusMonths(1)
                    }
                }) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next")
                }
            }
        }

        when (viewMode) {
            CalendarViewMode.MONTH -> {
                MonthGrid(
                    selectedDate = selectedDate,
                    tasksByDate = tasksByDate,
                    onSelectDate = { selectedDate = it }
                )
            }
            CalendarViewMode.WEEK -> {
                WeekStrip(
                    selectedDate = selectedDate,
                    tasksByDate = tasksByDate,
                    onSelectDate = { selectedDate = it }
                )
            }
            CalendarViewMode.DAY -> Unit
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))} (${dayTasks.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = { onAddTaskForDate(selectedDate) }) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text("Add")
            }
        }

        Spacer(Modifier.height(8.dp))

        val hasAnyItems = dayTasks.isNotEmpty() || dayBirthdays.isNotEmpty() || dayEvents.isNotEmpty()

        if (!hasAnyItems) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No scheduled tasks or events for this day",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Birthdays on this date
                items(dayBirthdays, key = { "bday_${it.id}" }) { person ->
                    androidx.compose.material3.Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPersonClick(person) },
                        colors = androidx.compose.material3.CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🎂", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${person.name}'s Birthday!",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${person.relationship}${if (person.birthYear != null) " · Turning ${selectedDate.year - person.birthYear}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Important Events on this date
                items(dayEvents, key = { "event_${it.event.id}" }) { item ->
                    androidx.compose.material3.Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEventClick(item) },
                        colors = androidx.compose.material3.CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("✨", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.event.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${item.event.eventType.label}${if (item.person != null) " · With ${item.person.name}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Day tasks
                items(dayTasks, key = { it.task.id }) { item ->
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
}

@Composable
private fun WeekStrip(
    selectedDate: LocalDate,
    tasksByDate: Map<LocalDate, List<TaskWithDetails>>,
    onSelectDate: (LocalDate) -> Unit
) {
    val startOfWeek = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val today = LocalDate.now()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (i in 0 until 7) {
            val day = startOfWeek.plusDays(i.toLong())
            val isSelected = day == selectedDate
            val isToday = day == today
            val count = tasksByDate[day]?.count { !it.task.isCompleted } ?: 0

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                            isToday -> MaterialTheme.colorScheme.surfaceVariant
                            else -> MaterialTheme.colorScheme.surface
                        }
                    )
                    .clickable { onSelectDate(day) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = day.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                if (count > 0) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                } else {
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun MonthGrid(
    selectedDate: LocalDate,
    tasksByDate: Map<LocalDate, List<TaskWithDetails>>,
    onSelectDate: (LocalDate) -> Unit
) {
    val yearMonth = YearMonth.from(selectedDate)
    val firstOfMonth = yearMonth.atDay(1)
    val leadingBlanks = (firstOfMonth.dayOfWeek.value - 1) // Monday = 0
    val daysInMonth = yearMonth.lengthOfMonth()
    val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7
    val today = LocalDate.now()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            DayOfWeek.entries.forEach { day ->
                Text(
                    text = day.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        for (rowStart in 0 until totalCells step 7) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (offset in 0 until 7) {
                    val cellIndex = rowStart + offset
                    val dayNum = cellIndex - leadingBlanks + 1
                    if (dayNum < 1 || dayNum > daysInMonth) {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                        )
                    } else {
                        val date = yearMonth.atDay(dayNum)
                        val isSelected = date == selectedDate
                        val isToday = date == today
                        val activeCount = tasksByDate[date]?.count { !it.task.isCompleted } ?: 0

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                                        isToday -> MaterialTheme.colorScheme.surfaceVariant
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                )
                                .clickable { onSelectDate(date) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = dayNum.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            if (activeCount > 0) {
                                Spacer(Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
