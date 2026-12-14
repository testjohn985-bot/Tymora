package com.cadence.tasks.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.cadence.tasks.MainActivity
import com.cadence.tasks.R
import com.cadence.tasks.alarm.ReminderReceiver
import com.cadence.tasks.data.local.CadenceDatabase
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.domain.OccasionCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object TymoraWidgetUpdater {

    const val EXTRA_OPEN_QUICK_ADD = "extra_open_quick_add"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val ACTION_REFRESH_WIDGETS = "com.cadence.tasks.ACTION_REFRESH_WIDGETS"

    fun updateAllWidgetsAsync(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAllWidgetsSync(appContext)
            } catch (_: Exception) {
                // Graceful fallback for widget rendering
            }
        }
    }

    suspend fun updateAllWidgetsSync(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context) ?: return
        val database = CadenceDatabase.getInstance(context)
        val dao = database.cadenceDao()

        val allTasks = dao.getAllTasksWithDetailsOnce()
        val allPeople = dao.getAllPeopleOnce()
        val allEvents = dao.getAllEventsOnce()

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val nowMillis = System.currentTimeMillis()

        // 1. Today's Tasks
        val todayTasks = allTasks.filter { item ->
            val due = item.task.dueAtMillis
            if (due != null) {
                val dueDate = Instant.ofEpochMilli(due).atZone(zone).toLocalDate()
                dueDate == today
            } else false
        }
        val pendingTodayTasks = todayTasks.filter { !it.task.isCompleted }
            .sortedBy { it.task.effectiveTriggerMillis() ?: Long.MAX_VALUE }
        val completedTodayCount = todayTasks.count { it.task.isCompleted }

        // 2. Next Scheduled Reminder
        val nextReminderTask = allTasks.asSequence()
            .map { it.task }
            .filter { !it.isCompleted && it.reminderMode != ReminderMode.NONE }
            .mapNotNull { task ->
                val trig = task.effectiveTriggerMillis()
                if (trig != null && trig > nowMillis) task to trig else null
            }
            .minByOrNull { it.second }
            ?.first

        // 3. Upcoming Birthdays (next 30 days)
        val nextBirthday = allPeople.asSequence()
            .filter { it.hasBirthday && it.birthMonth != null && it.birthDay != null }
            .map { person ->
                val days = OccasionCalculator.daysUntilBirthday(person.birthMonth!!, person.birthDay!!, today)
                person to days
            }
            .filter { it.second in 0..30 }
            .minByOrNull { it.second }

        // 4. Upcoming Events (next 30 days)
        val nextEvent = allEvents.asSequence()
            .map { event ->
                val origDate = Instant.ofEpochMilli(event.eventDateMillis).atZone(zone).toLocalDate()
                val nextDate = OccasionCalculator.nextEventDate(origDate, event.recurrenceType, today)
                val days = OccasionCalculator.daysUntilEvent(nextDate, today)
                event to days
            }
            .filter { it.second in 0..30 }
            .minByOrNull { it.second }

        // Update Small Widgets
        val smallComponent = ComponentName(context, TymoraSmallWidgetProvider::class.java)
        val smallIds = appWidgetManager.getAppWidgetIds(smallComponent)
        if (smallIds.isNotEmpty()) {
            val views = buildSmallWidget(context, pendingTodayTasks.size, completedTodayCount, nextReminderTask, nextBirthday)
            appWidgetManager.updateAppWidget(smallIds, views)
        }

        // Update Medium Widgets
        val mediumComponent = ComponentName(context, TymoraMediumWidgetProvider::class.java)
        val mediumIds = appWidgetManager.getAppWidgetIds(mediumComponent)
        if (mediumIds.isNotEmpty()) {
            val views = buildMediumWidget(context, pendingTodayTasks, nextReminderTask, nextBirthday, nextEvent, zone)
            appWidgetManager.updateAppWidget(mediumIds, views)
        }

        // Update Large Widgets
        val largeComponent = ComponentName(context, TymoraLargeWidgetProvider::class.java)
        val largeIds = appWidgetManager.getAppWidgetIds(largeComponent)
        if (largeIds.isNotEmpty()) {
            val views = buildLargeWidget(context, pendingTodayTasks, completedTodayCount, nextReminderTask, nextBirthday, nextEvent, zone)
            appWidgetManager.updateAppWidget(largeIds, views)
        }
    }

    private fun buildSmallWidget(
        context: Context,
        pendingCount: Int,
        completedCount: Int,
        nextReminder: TaskEntity?,
        nextBirthday: Pair<com.cadence.tasks.data.local.PersonEntity, Long>?
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_small)

        // Count header
        views.setTextViewText(R.id.tv_tasks_count, "$pendingCount Tasks Due")
        val subtext = if (pendingCount == 0 && completedCount > 0) {
            "All $completedCount completed today! 🎉"
        } else if (pendingCount == 0) {
            "No tasks scheduled today"
        } else {
            "$completedCount completed · ${pendingCount} remaining"
        }
        views.setTextViewText(R.id.tv_tasks_subtext, subtext)

        // Reminder line
        val reminderLine = when {
            nextReminder != null -> {
                val due = nextReminder.effectiveTriggerMillis()
                val timeStr = if (due != null) {
                    val localTime = Instant.ofEpochMilli(due).atZone(ZoneId.systemDefault()).toLocalTime()
                    DateTimeFormatter.ofPattern("h:mm a").format(localTime)
                } else ""
                "⏰ ${nextReminder.title} ($timeStr)"
            }
            nextBirthday != null -> {
                "🎂 ${nextBirthday.first.name} (${OccasionCalculator.formatBirthdayCountdown(nextBirthday.second)})"
            }
            else -> "No upcoming reminders"
        }
        views.setTextViewText(R.id.tv_next_reminder, reminderLine)

        // Intents
        views.setOnClickPendingIntent(R.id.widget_root, createOpenAppPendingIntent(context, 0L))
        views.setOnClickPendingIntent(R.id.btn_widget_add, createQuickAddPendingIntent(context, 1))
        views.setOnClickPendingIntent(R.id.btn_widget_refresh, createRefreshPendingIntent(context, 2))

        return views
    }

    private fun buildMediumWidget(
        context: Context,
        pendingTasks: List<com.cadence.tasks.data.local.TaskWithDetails>,
        nextReminder: TaskEntity?,
        nextBirthday: Pair<com.cadence.tasks.data.local.PersonEntity, Long>?,
        nextEvent: Pair<com.cadence.tasks.data.local.EventEntity, Long>?,
        zone: ZoneId
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_medium)

        val dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d"))
        views.setTextViewText(R.id.tv_medium_header, "Tymora · $dateStr")

        if (pendingTasks.isEmpty()) {
            views.setViewVisibility(R.id.tv_medium_empty, View.VISIBLE)
            views.setViewVisibility(R.id.layout_task_1, View.GONE)
            views.setViewVisibility(R.id.layout_task_2, View.GONE)
        } else {
            views.setViewVisibility(R.id.tv_medium_empty, View.GONE)

            // Task 1
            val t1 = pendingTasks.getOrNull(0)
            if (t1 != null) {
                views.setViewVisibility(R.id.layout_task_1, View.VISIBLE)
                views.setTextViewText(R.id.tv_task_1_title, t1.task.title)
                views.setTextViewText(R.id.tv_task_1_time, formatDueTime(t1.task.effectiveTriggerMillis(), zone))
                views.setOnClickPendingIntent(R.id.btn_task_1_check, createCompleteTaskPendingIntent(context, t1.task.id, 10))
                views.setOnClickPendingIntent(R.id.layout_task_1, createOpenAppPendingIntent(context, t1.task.id))
            } else {
                views.setViewVisibility(R.id.layout_task_1, View.GONE)
            }

            // Task 2
            val t2 = pendingTasks.getOrNull(1)
            if (t2 != null) {
                views.setViewVisibility(R.id.layout_task_2, View.VISIBLE)
                views.setTextViewText(R.id.tv_task_2_title, t2.task.title)
                views.setTextViewText(R.id.tv_task_2_time, formatDueTime(t2.task.effectiveTriggerMillis(), zone))
                views.setOnClickPendingIntent(R.id.btn_task_2_check, createCompleteTaskPendingIntent(context, t2.task.id, 11))
                views.setOnClickPendingIntent(R.id.layout_task_2, createOpenAppPendingIntent(context, t2.task.id))
            } else {
                views.setViewVisibility(R.id.layout_task_2, View.GONE)
            }
        }

        // Bottom upcoming preview
        val preview = when {
            nextReminder != null -> {
                val timeStr = formatDueTime(nextReminder.effectiveTriggerMillis(), zone)
                "⏰ ${nextReminder.title} ($timeStr)"
            }
            nextBirthday != null -> "🎂 ${nextBirthday.first.name}'s Birthday in ${nextBirthday.second}d"
            nextEvent != null -> "✨ ${nextEvent.first.title} in ${nextEvent.second}d"
            else -> "No upcoming reminders or events"
        }
        views.setTextViewText(R.id.tv_upcoming_preview, preview)
        if (nextReminder != null) {
            views.setOnClickPendingIntent(R.id.tv_upcoming_preview, createOpenAppPendingIntent(context, nextReminder.id))
        } else if (nextBirthday != null || nextEvent != null) {
            views.setOnClickPendingIntent(R.id.tv_upcoming_preview, createOpenPeoplePendingIntent(context, 14))
        }

        views.setOnClickPendingIntent(R.id.widget_root, createOpenAppPendingIntent(context, 0L))
        views.setOnClickPendingIntent(R.id.btn_widget_add, createQuickAddPendingIntent(context, 12))
        views.setOnClickPendingIntent(R.id.btn_widget_refresh, createRefreshPendingIntent(context, 13))

        return views
    }

    private fun buildLargeWidget(
        context: Context,
        pendingTasks: List<com.cadence.tasks.data.local.TaskWithDetails>,
        completedCount: Int,
        nextReminder: TaskEntity?,
        nextBirthday: Pair<com.cadence.tasks.data.local.PersonEntity, Long>?,
        nextEvent: Pair<com.cadence.tasks.data.local.EventEntity, Long>?,
        zone: ZoneId
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_large)

        val dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d"))
        views.setTextViewText(R.id.tv_widget_date, dateStr)
        views.setTextViewText(R.id.tv_large_tasks_header, "TODAY'S TASKS (${pendingTasks.size} PENDING · $completedCount DONE)")

        if (pendingTasks.isEmpty()) {
            views.setViewVisibility(R.id.tv_large_empty_tasks, View.VISIBLE)
            views.setViewVisibility(R.id.layout_large_task_1, View.GONE)
            views.setViewVisibility(R.id.layout_large_task_2, View.GONE)
            views.setViewVisibility(R.id.layout_large_task_3, View.GONE)
        } else {
            views.setViewVisibility(R.id.tv_large_empty_tasks, View.GONE)

            val t1 = pendingTasks.getOrNull(0)
            if (t1 != null) {
                views.setViewVisibility(R.id.layout_large_task_1, View.VISIBLE)
                views.setTextViewText(R.id.tv_large_task_1_title, t1.task.title)
                views.setTextViewText(R.id.tv_large_task_1_time, formatDueTime(t1.task.effectiveTriggerMillis(), zone))
                views.setOnClickPendingIntent(R.id.btn_large_task_1_check, createCompleteTaskPendingIntent(context, t1.task.id, 20))
                views.setOnClickPendingIntent(R.id.layout_large_task_1, createOpenAppPendingIntent(context, t1.task.id))
            } else views.setViewVisibility(R.id.layout_large_task_1, View.GONE)

            val t2 = pendingTasks.getOrNull(1)
            if (t2 != null) {
                views.setViewVisibility(R.id.layout_large_task_2, View.VISIBLE)
                views.setTextViewText(R.id.tv_large_task_2_title, t2.task.title)
                views.setTextViewText(R.id.tv_large_task_2_time, formatDueTime(t2.task.effectiveTriggerMillis(), zone))
                views.setOnClickPendingIntent(R.id.btn_large_task_2_check, createCompleteTaskPendingIntent(context, t2.task.id, 21))
                views.setOnClickPendingIntent(R.id.layout_large_task_2, createOpenAppPendingIntent(context, t2.task.id))
            } else views.setViewVisibility(R.id.layout_large_task_2, View.GONE)

            val t3 = pendingTasks.getOrNull(2)
            if (t3 != null) {
                views.setViewVisibility(R.id.layout_large_task_3, View.VISIBLE)
                views.setTextViewText(R.id.tv_large_task_3_title, t3.task.title)
                views.setTextViewText(R.id.tv_large_task_3_time, formatDueTime(t3.task.effectiveTriggerMillis(), zone))
                views.setOnClickPendingIntent(R.id.btn_large_task_3_check, createCompleteTaskPendingIntent(context, t3.task.id, 22))
                views.setOnClickPendingIntent(R.id.layout_large_task_3, createOpenAppPendingIntent(context, t3.task.id))
            } else views.setViewVisibility(R.id.layout_large_task_3, View.GONE)
        }

        // Reminders line
        val reminderLine = if (nextReminder != null) {
            val due = nextReminder.effectiveTriggerMillis()
            val time = formatDueTime(due, zone)
            "⏰ Next Reminder: ${nextReminder.title} ($time)"
        } else {
            "⏰ Next Reminder: None scheduled today"
        }
        views.setTextViewText(R.id.tv_large_next_reminder, reminderLine)
        if (nextReminder != null) {
            views.setOnClickPendingIntent(R.id.tv_large_next_reminder, createOpenAppPendingIntent(context, nextReminder.id))
        }

        // Occasions line
        val occasionLine = when {
            nextBirthday != null -> "🎂 Next Birthday: ${nextBirthday.first.name} (${OccasionCalculator.formatBirthdayCountdown(nextBirthday.second)})"
            nextEvent != null -> "✨ Next Event: ${nextEvent.first.title} (${OccasionCalculator.formatEventCountdown(nextEvent.second)})"
            else -> "🎂 Next Occasion: None in next 30 days"
        }
        views.setTextViewText(R.id.tv_large_next_occasion, occasionLine)
        views.setOnClickPendingIntent(R.id.tv_large_next_occasion, createOpenPeoplePendingIntent(context, 25))

        views.setOnClickPendingIntent(R.id.widget_root, createOpenAppPendingIntent(context, 0L))
        views.setOnClickPendingIntent(R.id.btn_widget_add, createQuickAddPendingIntent(context, 23))
        views.setOnClickPendingIntent(R.id.btn_widget_refresh, createRefreshPendingIntent(context, 24))

        return views
    }

    private fun formatDueTime(millis: Long?, zone: ZoneId): String {
        if (millis == null) return ""
        val time = Instant.ofEpochMilli(millis).atZone(zone).toLocalTime()
        return DateTimeFormatter.ofPattern("h:mm a").format(time)
    }

    private fun createOpenAppPendingIntent(context: Context, taskId: Long): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (taskId > 0L) putExtra(MainActivity.EXTRA_OPEN_TASK_ID, taskId)
        }
        return PendingIntent.getActivity(
            context,
            (400_000 + taskId).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createOpenPeoplePendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, "people")
        }
        return PendingIntent.getActivity(
            context,
            (450_000 + requestCode).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createQuickAddPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_QUICK_ADD, true)
        }
        return PendingIntent.getActivity(
            context,
            (500_000 + requestCode).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createCompleteTaskPendingIntent(context: Context, taskId: Long, requestCode: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_COMPLETE_TASK
            putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            (600_000 + requestCode).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createRefreshPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, TymoraSmallWidgetProvider::class.java).apply {
            action = ACTION_REFRESH_WIDGETS
        }
        return PendingIntent.getBroadcast(
            context,
            (700_000 + requestCode).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
