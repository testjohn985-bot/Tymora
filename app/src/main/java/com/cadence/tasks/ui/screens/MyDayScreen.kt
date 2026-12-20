package com.cadence.tasks.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.tasks.data.local.CompletionHistoryEntity
import com.cadence.tasks.data.local.EventWithPerson
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.SubtaskEntity
import com.cadence.tasks.data.local.TaskWithDetails
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.domain.OccasionCalculator
import com.cadence.tasks.ui.components.TaskCard
import com.cadence.tasks.ui.viewmodel.PermissionStatus
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private sealed class MyDayOccasion(
    open val daysRemaining: Long,
    open val date: LocalDate,
    open val title: String,
    open val subtitle: String,
    open val isBirthday: Boolean
) {
    data class Birthday(
        val person: PersonEntity,
        override val daysRemaining: Long,
        override val date: LocalDate,
        override val title: String,
        override val subtitle: String
    ) : MyDayOccasion(daysRemaining, date, title, subtitle, true)

    data class Event(
        val eventWithPerson: EventWithPerson,
        override val daysRemaining: Long,
        override val date: LocalDate,
        override val title: String,
        override val subtitle: String
    ) : MyDayOccasion(daysRemaining, date, title, subtitle, false)
}

@Composable
fun MyDayScreen(
    allTasks: List<TaskWithDetails>,
    history: List<CompletionHistoryEntity>,
    people: List<PersonEntity>,
    events: List<EventWithPerson>,
    permissionStatus: PermissionStatus,
    onRequestNotificationPermission: () -> Unit,
    onRequestExactAlarmPermission: () -> Unit,
    onToggleComplete: (Long) -> Unit,
    onReopenTask: (Long) -> Unit,
    onTaskClick: (TaskWithDetails) -> Unit,
    onToggleSubtask: (SubtaskEntity) -> Unit,
    onSnoozeClick: (TaskWithDetails) -> Unit,
    onRescheduleToToday: (TaskWithDetails) -> Unit,
    onPersonClick: (PersonEntity) -> Unit,
    onEventClick: (EventWithPerson) -> Unit,
    onAddTaskClick: () -> Unit,
    onSmartImportClick: (() -> Unit)? = null,
    onSettingsClick: (() -> Unit)? = null
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val tomorrow = remember(today) { today.plusDays(1) }
    val nowMillis = System.currentTimeMillis()
    val currentHour = remember { LocalTime.now(zone).hour }

    val greeting = when {
        currentHour < 12 -> "Good morning"
        currentHour < 17 -> "Good afternoon"
        else -> "Good evening"
    }
    val dateLabel = remember(today) {
        today.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))
    }

    var showCompletedSection by remember { mutableStateOf(true) }
    var showTomorrowSection by remember { mutableStateOf(true) }

    val overdueTasks = remember(allTasks, today, zone) {
        allTasks.filter { item ->
            val t = item.task
            val trig = t.effectiveTriggerMillis()
            !t.isCompleted && trig != null &&
                Instant.ofEpochMilli(trig).atZone(zone).toLocalDate().isBefore(today)
        }.sortedBy { it.task.effectiveTriggerMillis() ?: Long.MAX_VALUE }
    }

    val todayPendingAll = remember(allTasks, today, zone) {
        allTasks.filter { item ->
            val t = item.task
            val trig = t.effectiveTriggerMillis()
            !t.isCompleted && trig != null &&
                Instant.ofEpochMilli(trig).atZone(zone).toLocalDate() == today
        }.sortedBy { it.task.effectiveTriggerMillis() ?: Long.MAX_VALUE }
    }

    val todayReminders = remember(todayPendingAll) {
        todayPendingAll.filter { it.task.reminderMode != ReminderMode.NONE }
    }

    val todayPlainTasks = remember(todayPendingAll) {
        todayPendingAll.filter { it.task.reminderMode == ReminderMode.NONE }
    }

    val completedTodayTasks = remember(allTasks, today, zone) {
        allTasks.filter { item ->
            val t = item.task
            t.isCompleted && t.completedAtMillis != null &&
                Instant.ofEpochMilli(t.completedAtMillis).atZone(zone).toLocalDate() == today
        }.sortedByDescending { it.task.completedAtMillis ?: 0L }
    }

    // Count includes recurring tasks completed today logged in completion_history
    val completedTodayHistoryCount = remember(history, today, zone) {
        history.count {
            Instant.ofEpochMilli(it.completedAtMillis).atZone(zone).toLocalDate() == today
        }
    }
    val completedMetricCount = maxOf(completedTodayTasks.size, completedTodayHistoryCount)
    val remainingTodayCount = todayPendingAll.size
    val totalDailyItems = remainingTodayCount + completedMetricCount
    val progressTarget = if (totalDailyItems > 0) {
        (completedMetricCount.toFloat() / totalDailyItems.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animatedProgress by animateFloatAsState(targetValue = progressTarget, label = "my_day_progress")

    val overdueTimeCount = remember(allTasks, nowMillis) {
        allTasks.count {
            !it.task.isCompleted &&
                it.task.effectiveTriggerMillis() != null &&
                it.task.effectiveTriggerMillis()!! < nowMillis
        }
    }

    val tomorrowTasks = remember(allTasks, tomorrow, zone) {
        allTasks.filter { item ->
            val t = item.task
            val trig = t.effectiveTriggerMillis()
            !t.isCompleted && trig != null &&
                Instant.ofEpochMilli(trig).atZone(zone).toLocalDate() == tomorrow
        }.sortedBy { it.task.effectiveTriggerMillis() ?: Long.MAX_VALUE }
    }

    val upcomingOccasions = remember(people, events, today, zone) {
        val list = mutableListOf<MyDayOccasion>()
        people.forEach { p ->
            if (p.hasBirthday && p.birthMonth != null && p.birthDay != null) {
                val nextDate = OccasionCalculator.nextBirthdayDate(p.birthMonth, p.birthDay, today)
                val days = OccasionCalculator.daysUntilBirthday(p.birthMonth, p.birthDay, today)
                if (days in 0..30) {
                    val age = OccasionCalculator.turningAge(p.birthYear, nextDate)
                    val sub = buildString {
                        append(p.relationship)
                        if (age != null) append(" · Turning $age")
                        append(" · ${nextDate.format(DateTimeFormatter.ofPattern("MMM d"))}")
                    }
                    list.add(
                        MyDayOccasion.Birthday(
                            person = p,
                            daysRemaining = days,
                            date = nextDate,
                            title = "${p.name}'s Birthday",
                            subtitle = sub
                        )
                    )
                }
            }
        }
        events.forEach { ew ->
            val origDate = Instant.ofEpochMilli(ew.event.eventDateMillis).atZone(zone).toLocalDate()
            val nextDate = OccasionCalculator.nextEventDate(origDate, ew.event.recurrenceType, today)
            val days = OccasionCalculator.daysUntilEvent(nextDate, today)
            if (days in 0..30) {
                val timePart = if (ew.event.hasTime) {
                    " · " + Instant.ofEpochMilli(ew.event.eventDateMillis)
                        .atZone(zone)
                        .toLocalTime()
                        .format(DateTimeFormatter.ofPattern("h:mm a"))
                } else ""
                val sub = buildString {
                    append(ew.event.eventType.label)
                    ew.person?.let { append(" · With ${it.name}") }
                    append(" · ${nextDate.format(DateTimeFormatter.ofPattern("MMM d"))}$timePart")
                }
                list.add(
                    MyDayOccasion.Event(
                        eventWithPerson = ew,
                        daysRemaining = days,
                        date = nextDate,
                        title = ew.event.title,
                        subtitle = sub
                    )
                )
            }
        }
        list.sortedWith(compareBy({ it.daysRemaining }, { it.title.lowercase() }))
    }

    val tomorrowOccasions = remember(upcomingOccasions) {
        upcomingOccasions.filter { it.daysRemaining == 1L }
    }

    val isEverythingEmpty = overdueTasks.isEmpty() &&
        todayPendingAll.isEmpty() &&
        completedTodayTasks.isEmpty() &&
        upcomingOccasions.isEmpty() &&
        tomorrowTasks.isEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Greeting & Date Card
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onSmartImportClick != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onSmartImportClick)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DocumentScanner,
                                    contentDescription = "Smart Import",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Import",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                    if (onSettingsClick != null) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            IconButton(
                                onClick = onSettingsClick,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WbSunny,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "My Day",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Permission banner if notifications or exact alarms are disabled
        if (!permissionStatus.hasNotifications || !permissionStatus.canExactAlarms) {
            item {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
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
                                    "Notifications are off — enable them so My Day reminders can alert you."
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
        }

        // Daily Progress Summary Card
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Daily Progress",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (totalDailyItems > 0) {
                                    "$completedMetricCount of $totalDailyItems tasks completed today"
                                } else {
                                    "No tasks scheduled for today yet"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val pct = (progressTarget * 100).toInt()
                        Text(
                            text = if (totalDailyItems > 0) "$pct%" else "—",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DayStatPill(
                            label = "Remaining",
                            value = remainingTodayCount.toString(),
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        DayStatPill(
                            label = "Completed",
                            value = completedMetricCount.toString(),
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        DayStatPill(
                            label = "Overdue",
                            value = overdueTimeCount.toString(),
                            accent = if (overdueTimeCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (isEverythingEmpty) {
            item {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                            modifier = Modifier.size(52.dp)
                        )
                        Text(
                            text = "Your day is clear",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Add tasks, reminders, or events to plan today and track your progress.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(onClick = onAddTaskClick) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Plan Something for Today")
                        }
                    }
                }
            }
        } else {
            // 1. Overdue Tasks
            if (overdueTasks.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Overdue (${overdueTasks.size})",
                        icon = Icons.Rounded.Warning,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
                items(overdueTasks, key = { "overdue_${it.task.id}" }) { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TaskCard(
                            item = item,
                            onToggleComplete = { onToggleComplete(item.task.id) },
                            onClick = { onTaskClick(item) },
                            onToggleSubtask = onToggleSubtask,
                            onSnoozeClick = { onSnoozeClick(item) }
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { onRescheduleToToday(item) }) {
                                Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Move to Today")
                            }
                        }
                    }
                }
            }

            // 2. Today's Reminders
            if (todayReminders.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Today's Reminders (${todayReminders.size})",
                        icon = Icons.Rounded.NotificationsActive,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                items(todayReminders, key = { "rem_${it.task.id}" }) { item ->
                    TaskCard(
                        item = item,
                        onToggleComplete = { onToggleComplete(item.task.id) },
                        onClick = { onTaskClick(item) },
                        onToggleSubtask = onToggleSubtask,
                        onSnoozeClick = { onSnoozeClick(item) }
                    )
                }
            }

            // 3. Today's Tasks
            if (todayPlainTasks.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Today's Tasks (${todayPlainTasks.size})",
                        icon = Icons.Rounded.CalendarToday,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
                items(todayPlainTasks, key = { "task_${it.task.id}" }) { item ->
                    TaskCard(
                        item = item,
                        onToggleComplete = { onToggleComplete(item.task.id) },
                        onClick = { onTaskClick(item) },
                        onToggleSubtask = onToggleSubtask,
                        onSnoozeClick = { onSnoozeClick(item) }
                    )
                }
            } else if (todayReminders.isEmpty() && overdueTasks.isEmpty()) {
                item {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "All today's tasks complete!",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Tap + to add another task or reminder.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(onClick = onAddTaskClick) {
                                Text("Add")
                            }
                        }
                    }
                }
            }

            // 4. Upcoming Birthdays & Events (Chronological)
            if (upcomingOccasions.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Upcoming Birthdays & Events (${upcomingOccasions.size})",
                        icon = Icons.Rounded.Cake,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }
                items(
                    upcomingOccasions.take(6),
                    key = {
                        when (it) {
                            is MyDayOccasion.Birthday -> "bday_${it.person.id}"
                            is MyDayOccasion.Event -> "evt_${it.eventWithPerson.event.id}"
                        }
                    }
                ) { occasion ->
                    OccasionRowCard(
                        occasion = occasion,
                        onClick = {
                            when (occasion) {
                                is MyDayOccasion.Birthday -> onPersonClick(occasion.person)
                                is MyDayOccasion.Event -> onEventClick(occasion.eventWithPerson)
                            }
                        }
                    )
                }
            }

            // 5. Tomorrow's Preview
            if (tomorrowTasks.isNotEmpty() || tomorrowOccasions.isNotEmpty()) {
                item {
                    val count = tomorrowTasks.size + tomorrowOccasions.size
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showTomorrowSection = !showTomorrowSection },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Tomorrow's Preview ($count)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Icon(
                                    imageVector = if (showTomorrowSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Toggle tomorrow preview"
                                )
                            }

                            AnimatedVisibility(visible = showTomorrowSection) {
                                Column(
                                    modifier = Modifier.padding(top = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    tomorrowOccasions.forEach { occ ->
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    when (occ) {
                                                        is MyDayOccasion.Birthday -> onPersonClick(occ.person)
                                                        is MyDayOccasion.Event -> onEventClick(occ.eventWithPerson)
                                                    }
                                                }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (occ.isBirthday) Icons.Rounded.Cake else Icons.Rounded.Event,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = occ.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = occ.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    tomorrowTasks.forEach { item ->
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        val timeText = item.task.effectiveTriggerMillis()?.let {
                                            Instant.ofEpochMilli(it).atZone(zone).toLocalTime()
                                                .format(DateTimeFormatter.ofPattern("h:mm a"))
                                        } ?: ""
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onTaskClick(item) }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (item.task.reminderMode == ReminderMode.ALARM) {
                                                    Icons.Rounded.Alarm
                                                } else {
                                                    Icons.Rounded.Schedule
                                                },
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = item.task.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (timeText.isNotEmpty()) {
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = timeText,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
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

            // 6. Completed Today (Separate Section)
            if (completedTodayTasks.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showCompletedSection = !showCompletedSection }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader(
                            title = "Completed Today (${completedTodayTasks.size})",
                            icon = Icons.Rounded.CheckCircle,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Icon(
                            imageVector = if (showCompletedSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle completed today"
                        )
                    }
                }
                if (showCompletedSection) {
                    items(completedTodayTasks, key = { "done_${it.task.id}" }) { item ->
                        TaskCard(
                            item = item,
                            onToggleComplete = { onReopenTask(item.task.id) },
                            onClick = { onTaskClick(item) },
                            onToggleSubtask = onToggleSubtask,
                            onSnoozeClick = {}
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    icon: ImageVector,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun OccasionRowCard(
    occasion: MyDayOccasion,
    onClick: () -> Unit
) {
    val badgeText = when {
        occasion.daysRemaining == 0L -> if (occasion.isBirthday) "Today! 🎂" else "Today ✨"
        occasion.daysRemaining == 1L -> "Tomorrow"
        else -> "In ${occasion.daysRemaining}d"
    }
    val badgeBg = when {
        occasion.daysRemaining == 0L -> MaterialTheme.colorScheme.errorContainer
        occasion.daysRemaining == 1L -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeFg = when {
        occasion.daysRemaining == 0L -> MaterialTheme.colorScheme.onErrorContainer
        occasion.daysRemaining == 1L -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (occasion.isBirthday) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.secondaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (occasion.isBirthday) Icons.Rounded.Cake else Icons.Rounded.Event,
                    contentDescription = null,
                    tint = if (occasion.isBirthday) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = occasion.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = occasion.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(badgeBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg
                )
            }
        }
    }
}
