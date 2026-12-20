package com.cadence.tasks.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.cadence.tasks.MainActivity
import com.cadence.tasks.R
import com.cadence.tasks.alarm.ReminderReceiver
import com.cadence.tasks.data.local.CadenceDatabase
import com.cadence.tasks.data.local.EventEntity
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.local.TaskWithDetails
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.model.WidgetContentMode
import com.cadence.tasks.data.model.WidgetLayoutDensity
import com.cadence.tasks.data.model.WidgetThemeMode
import com.cadence.tasks.data.model.WidgetTimeScope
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

    private data class WidgetItem(
        val title: String,
        val timeText: String,
        val taskId: Long?,
        val openTab: String?
    )

    private data class WidgetPalette(
        val bgRes: Int,
        val cardRes: Int,
        val primaryText: Int,
        val secondaryText: Int,
        val accentText: Int,
        val secondaryAccent: Int,
        val iconTint: Int
    )

    private data class WidgetDataSnapshot(
        val allTasks: List<TaskWithDetails>,
        val todayCompletedCount: Int,
        val todayTotalCount: Int,
        val nextReminder: TaskEntity?,
        val upcomingBirthdays: List<Pair<PersonEntity, Long>>,
        val upcomingEvents: List<Pair<EventEntity, Long>>,
        val ideasCount: Int,
        val savedItemsCount: Int,
        val zone: ZoneId,
        val today: LocalDate,
        val nowMillis: Long
    )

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
        val ideasCount = dao.countIdeas()
        val savedItemsCount = dao.countSavedItems()

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val nowMillis = System.currentTimeMillis()

        val todayTasks = allTasks.filter { item ->
            val trig = item.task.effectiveTriggerMillis()
            trig != null && Instant.ofEpochMilli(trig).atZone(zone).toLocalDate() == today
        }
        val todayCompleted = todayTasks.count { it.task.isCompleted }
        val todayPending = todayTasks.count { !it.task.isCompleted }

        val nextReminderTask = allTasks.asSequence()
            .map { it.task }
            .filter { !it.isCompleted && it.reminderMode != ReminderMode.NONE }
            .mapNotNull { task ->
                val trig = task.effectiveTriggerMillis()
                if (trig != null && trig > nowMillis) task to trig else null
            }
            .minByOrNull { it.second }
            ?.first

        val upcomingBirthdays = allPeople.asSequence()
            .filter { it.hasBirthday && it.birthMonth != null && it.birthDay != null }
            .map { person ->
                val days = OccasionCalculator.daysUntilBirthday(person.birthMonth!!, person.birthDay!!, today)
                person to days
            }
            .filter { it.second in 0..30 }
            .sortedBy { it.second }
            .toList()

        val upcomingEvents = allEvents.asSequence()
            .map { event ->
                val origDate = Instant.ofEpochMilli(event.eventDateMillis).atZone(zone).toLocalDate()
                val nextDate = OccasionCalculator.nextEventDate(origDate, event.recurrenceType, today)
                val days = OccasionCalculator.daysUntilEvent(nextDate, today)
                event to days
            }
            .filter { it.second in 0..30 }
            .sortedBy { it.second }
            .toList()

        val snapshot = WidgetDataSnapshot(
            allTasks = allTasks,
            todayCompletedCount = todayCompleted,
            todayTotalCount = todayCompleted + todayPending,
            nextReminder = nextReminderTask,
            upcomingBirthdays = upcomingBirthdays,
            upcomingEvents = upcomingEvents,
            ideasCount = ideasCount,
            savedItemsCount = savedItemsCount,
            zone = zone,
            today = today,
            nowMillis = nowMillis
        )

        val smallIds = appWidgetManager.getAppWidgetIds(ComponentName(context, TymoraSmallWidgetProvider::class.java))
        smallIds.forEach { appWidgetId ->
            val config = WidgetPreferences.getConfig(context, appWidgetId)
            val views = buildSmallWidget(context, appWidgetId, config, snapshot)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        val mediumIds = appWidgetManager.getAppWidgetIds(ComponentName(context, TymoraMediumWidgetProvider::class.java))
        mediumIds.forEach { appWidgetId ->
            val config = WidgetPreferences.getConfig(context, appWidgetId)
            val views = buildMediumWidget(context, appWidgetId, config, snapshot)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        val largeIds = appWidgetManager.getAppWidgetIds(ComponentName(context, TymoraLargeWidgetProvider::class.java))
        largeIds.forEach { appWidgetId ->
            val config = WidgetPreferences.getConfig(context, appWidgetId)
            val views = buildLargeWidget(context, appWidgetId, config, snapshot)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    private fun paletteFor(theme: WidgetThemeMode): WidgetPalette {
        return when (theme) {
            WidgetThemeMode.DARK -> WidgetPalette(
                bgRes = R.drawable.widget_bg_dark,
                cardRes = R.drawable.widget_card_dark,
                primaryText = Color.parseColor("#EAE3EF"),
                secondaryText = Color.parseColor("#AFA9B4"),
                accentText = Color.parseColor("#D0BFEB"),
                secondaryAccent = Color.parseColor("#D9B8DC"),
                iconTint = Color.parseColor("#AFA9B4")
            )
            WidgetThemeMode.LIGHT -> WidgetPalette(
                bgRes = R.drawable.widget_bg_light,
                cardRes = R.drawable.widget_card_light,
                primaryText = Color.parseColor("#35313A"),
                secondaryText = Color.parseColor("#625D67"),
                accentText = Color.parseColor("#685688"),
                secondaryAccent = Color.parseColor("#735377"),
                iconTint = Color.parseColor("#625D67")
            )
            WidgetThemeMode.TRANSPARENT -> WidgetPalette(
                bgRes = R.drawable.widget_bg_transparent,
                cardRes = R.drawable.widget_card_transparent,
                primaryText = Color.parseColor("#FFFFFF"),
                secondaryText = Color.parseColor("#E8E1EF"),
                accentText = Color.parseColor("#D0BFEB"),
                secondaryAccent = Color.parseColor("#D9B8DC"),
                iconTint = Color.parseColor("#E8E1EF")
            )
        }
    }

    private fun buildItemsForConfig(
        config: WidgetConfig,
        snapshot: WidgetDataSnapshot
    ): List<WidgetItem> {
        val zone = snapshot.zone
        val today = snapshot.today

        val scopedTasks = snapshot.allTasks.filter { item ->
            val t = item.task
            if (t.isCompleted) return@filter false
            val trig = t.effectiveTriggerMillis()
            val matchesScope = when (config.timeScope) {
                WidgetTimeScope.TODAY -> {
                    if (trig == null) false
                    else {
                        val date = Instant.ofEpochMilli(trig).atZone(zone).toLocalDate()
                        !date.isAfter(today)
                    }
                }
                WidgetTimeScope.UPCOMING -> {
                    trig == null || !Instant.ofEpochMilli(trig).atZone(zone).toLocalDate().isAfter(today.plusDays(7))
                }
            }
            if (!matchesScope) return@filter false

            val isGeneralReminder = t.tagList().any { it.equals("Reminder", ignoreCase = true) }
            when (config.contentMode) {
                WidgetContentMode.ALL, WidgetContentMode.TASKS_AND_REMINDERS -> true
                WidgetContentMode.TASKS_ONLY -> !isGeneralReminder
                WidgetContentMode.REMINDERS_ONLY -> t.reminderMode != ReminderMode.NONE
                WidgetContentMode.BIRTHDAYS_EVENTS, WidgetContentMode.MEMORY -> false
            }
        }.sortedBy { it.task.effectiveTriggerMillis() ?: Long.MAX_VALUE }

        if (config.contentMode == WidgetContentMode.MEMORY) {
            return listOf(
                WidgetItem(
                    title = "Ideas & Memory",
                    timeText = "${snapshot.ideasCount} saved",
                    taskId = null,
                    openTab = "ideas"
                ),
                WidgetItem(
                    title = "Saved Items",
                    timeText = "${snapshot.savedItemsCount} saved",
                    taskId = null,
                    openTab = "saved"
                )
            )
        }

        if (config.contentMode == WidgetContentMode.BIRTHDAYS_EVENTS) {
            val occasions = mutableListOf<Triple<Long, WidgetItem, String>>()
            val maxDays = if (config.timeScope == WidgetTimeScope.TODAY) 0L else 30L
            snapshot.upcomingBirthdays.filter { it.second in 0..maxDays }.forEach { (p, days) ->
                occasions.add(
                    Triple(
                        days,
                        WidgetItem(
                            title = "🎂 ${p.name}'s Birthday",
                            timeText = OccasionCalculator.formatBirthdayCountdown(days),
                            taskId = null,
                            openTab = "people"
                        ),
                        p.name
                    )
                )
            }
            snapshot.upcomingEvents.filter { it.second in 0..maxDays }.forEach { (e, days) ->
                occasions.add(
                    Triple(
                        days,
                        WidgetItem(
                            title = "✨ ${e.title}",
                            timeText = OccasionCalculator.formatEventCountdown(days),
                            taskId = null,
                            openTab = "people"
                        ),
                        e.title
                    )
                )
            }
            return occasions.sortedWith(compareBy({ it.first }, { it.third.lowercase() })).map { it.second }
        }

        val items = scopedTasks.map { item ->
            WidgetItem(
                title = item.task.title,
                timeText = formatDueLabel(item.task.effectiveTriggerMillis(), zone, today),
                taskId = item.task.id,
                openTab = "my_day"
            )
        }.toMutableList()

        if (config.contentMode == WidgetContentMode.ALL && items.size < 3) {
            val maxDays = if (config.timeScope == WidgetTimeScope.TODAY) 0L else 7L
            snapshot.upcomingBirthdays.filter { it.second in 0..maxDays }.forEach { (p, days) ->
                items.add(
                    WidgetItem(
                        title = "🎂 ${p.name}'s Birthday",
                        timeText = OccasionCalculator.formatBirthdayCountdown(days),
                        taskId = null,
                        openTab = "people"
                    )
                )
            }
            snapshot.upcomingEvents.filter { it.second in 0..maxDays }.forEach { (e, days) ->
                items.add(
                    WidgetItem(
                        title = "✨ ${e.title}",
                        timeText = OccasionCalculator.formatEventCountdown(days),
                        taskId = null,
                        openTab = "people"
                    )
                )
            }
        }
        return items
    }

    private fun buildSmallWidget(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfig,
        snapshot: WidgetDataSnapshot
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_small)
        val palette = paletteFor(config.themeMode)
        val items = buildItemsForConfig(config, snapshot)

        views.setInt(R.id.widget_root, "setBackgroundResource", palette.bgRes)
        views.setInt(R.id.card_small_preview, "setBackgroundResource", palette.cardRes)
        views.setTextColor(R.id.tv_widget_title, palette.primaryText)
        views.setTextColor(R.id.tv_tasks_count, palette.accentText)
        views.setTextColor(R.id.tv_tasks_subtext, palette.secondaryText)
        views.setTextColor(R.id.tv_next_reminder, palette.primaryText)
        views.setInt(R.id.btn_widget_config, "setColorFilter", palette.iconTint)
        views.setInt(R.id.btn_widget_refresh, "setColorFilter", palette.iconTint)
        views.setInt(R.id.btn_widget_add, "setColorFilter", palette.accentText)

        val countLabel = when (config.contentMode) {
            WidgetContentMode.MEMORY -> "${snapshot.ideasCount + snapshot.savedItemsCount} Memories"
            WidgetContentMode.BIRTHDAYS_EVENTS -> "${items.size} Occasions"
            WidgetContentMode.REMINDERS_ONLY -> "${items.size} Reminders"
            else -> "${items.size} Tasks Due"
        }
        views.setTextViewText(R.id.tv_tasks_count, countLabel)

        val subtext = when {
            config.contentMode == WidgetContentMode.MEMORY ->
                "${snapshot.ideasCount} ideas · ${snapshot.savedItemsCount} saved"
            config.contentMode == WidgetContentMode.BIRTHDAYS_EVENTS ->
                if (config.timeScope == WidgetTimeScope.TODAY) "Celebrations today" else "Next 30 days"
            items.isEmpty() && snapshot.todayCompletedCount > 0 ->
                "All ${snapshot.todayCompletedCount} completed today!"
            items.isEmpty() ->
                if (config.timeScope == WidgetTimeScope.TODAY) "Clear schedule today" else "Nothing upcoming"
            else -> "${snapshot.todayCompletedCount} done · ${items.size} remaining"
        }
        views.setTextViewText(R.id.tv_tasks_subtext, subtext)

        if (config.layoutDensity == WidgetLayoutDensity.COMPACT) {
            views.setViewVisibility(R.id.card_small_preview, View.GONE)
        } else {
            views.setViewVisibility(R.id.card_small_preview, View.VISIBLE)
            val nextBirthday = snapshot.upcomingBirthdays.firstOrNull()
            val nextEvent = snapshot.upcomingEvents.firstOrNull()
            val previewText = when {
                config.contentMode == WidgetContentMode.MEMORY ->
                    "Tap to open Ideas & Saved"
                config.contentMode == WidgetContentMode.BIRTHDAYS_EVENTS && items.isNotEmpty() ->
                    "${items.first().title} (${items.first().timeText})"
                config.contentMode != WidgetContentMode.TASKS_ONLY && snapshot.nextReminder != null -> {
                    val timeStr = formatDueLabel(snapshot.nextReminder.effectiveTriggerMillis(), snapshot.zone, snapshot.today)
                    "⏰ ${snapshot.nextReminder.title} ($timeStr)"
                }
                items.isNotEmpty() -> "• ${items.first().title}"
                nextBirthday != null -> "🎂 ${nextBirthday.first.name} (${OccasionCalculator.formatBirthdayCountdown(nextBirthday.second)})"
                nextEvent != null -> "✨ ${nextEvent.first.title} (${OccasionCalculator.formatEventCountdown(nextEvent.second)})"
                else -> "No upcoming items"
            }
            views.setTextViewText(R.id.tv_next_reminder, previewText)
        }

        val defaultTab = when (config.contentMode) {
            WidgetContentMode.MEMORY -> "ideas"
            WidgetContentMode.BIRTHDAYS_EVENTS -> "people"
            else -> "my_day"
        }
        views.setOnClickPendingIntent(R.id.widget_root, createOpenTabPendingIntent(context, defaultTab, appWidgetId * 20 + 1))
        views.setOnClickPendingIntent(R.id.btn_widget_config, createConfigureWidgetPendingIntent(context, appWidgetId))
        views.setOnClickPendingIntent(R.id.btn_widget_add, createQuickAddPendingIntent(context, appWidgetId * 20 + 2))
        views.setOnClickPendingIntent(R.id.btn_widget_refresh, createRefreshPendingIntent(context, appWidgetId * 20 + 3))

        return views
    }

    private fun buildMediumWidget(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfig,
        snapshot: WidgetDataSnapshot
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_medium)
        val palette = paletteFor(config.themeMode)
        val items = buildItemsForConfig(config, snapshot)

        views.setInt(R.id.widget_root, "setBackgroundResource", palette.bgRes)
        views.setInt(R.id.layout_task_1, "setBackgroundResource", palette.cardRes)
        views.setInt(R.id.layout_task_2, "setBackgroundResource", palette.cardRes)
        views.setTextColor(R.id.tv_medium_header, palette.primaryText)
        views.setTextColor(R.id.tv_task_1_title, palette.primaryText)
        views.setTextColor(R.id.tv_task_2_title, palette.primaryText)
        views.setTextColor(R.id.tv_task_1_time, palette.accentText)
        views.setTextColor(R.id.tv_task_2_time, palette.accentText)
        views.setTextColor(R.id.tv_medium_empty, palette.secondaryText)
        views.setTextColor(R.id.tv_upcoming_preview, palette.secondaryText)
        views.setInt(R.id.btn_widget_config, "setColorFilter", palette.iconTint)
        views.setInt(R.id.btn_widget_refresh, "setColorFilter", palette.iconTint)
        views.setInt(R.id.btn_widget_add, "setColorFilter", palette.accentText)
        views.setInt(R.id.btn_task_1_check, "setColorFilter", palette.accentText)
        views.setInt(R.id.btn_task_2_check, "setColorFilter", palette.accentText)

        val dateStr = snapshot.today.format(DateTimeFormatter.ofPattern("EEE, MMM d"))
        val scopeLabel = if (config.timeScope == WidgetTimeScope.TODAY) dateStr else "Upcoming"
        val headerTitle = when (config.contentMode) {
            WidgetContentMode.MEMORY -> "Remember · Ideas & Saved"
            WidgetContentMode.BIRTHDAYS_EVENTS -> "Birthdays & Events · $scopeLabel"
            WidgetContentMode.REMINDERS_ONLY -> "Reminders · $scopeLabel"
            WidgetContentMode.TASKS_ONLY -> "Tasks · $scopeLabel"
            else -> "Tymora · $scopeLabel"
        }
        views.setTextViewText(R.id.tv_medium_header, headerTitle)

        if (items.isEmpty()) {
            views.setViewVisibility(R.id.tv_medium_empty, View.VISIBLE)
            views.setTextViewText(
                R.id.tv_medium_empty,
                if (config.contentMode == WidgetContentMode.BIRTHDAYS_EVENTS) {
                    "No upcoming birthdays or events"
                } else {
                    "All caught up! 🎉"
                }
            )
            views.setViewVisibility(R.id.layout_task_1, View.GONE)
            views.setViewVisibility(R.id.layout_task_2, View.GONE)
        } else {
            views.setViewVisibility(R.id.tv_medium_empty, View.GONE)
            bindMediumRow(
                context = context,
                views = views,
                rowId = R.id.layout_task_1,
                checkBtnId = R.id.btn_task_1_check,
                titleId = R.id.tv_task_1_title,
                timeId = R.id.tv_task_1_time,
                item = items.getOrNull(0),
                reqSeed = appWidgetId * 30 + 1
            )
            bindMediumRow(
                context = context,
                views = views,
                rowId = R.id.layout_task_2,
                checkBtnId = R.id.btn_task_2_check,
                titleId = R.id.tv_task_2_title,
                timeId = R.id.tv_task_2_time,
                item = items.getOrNull(1),
                reqSeed = appWidgetId * 30 + 2
            )
        }

        if (config.layoutDensity == WidgetLayoutDensity.COMPACT) {
            views.setViewVisibility(R.id.tv_upcoming_preview, View.GONE)
        } else {
            views.setViewVisibility(R.id.tv_upcoming_preview, View.VISIBLE)
            val nextBirthday = snapshot.upcomingBirthdays.firstOrNull()
            val nextEvent = snapshot.upcomingEvents.firstOrNull()
            val preview = when {
                config.contentMode == WidgetContentMode.MEMORY ->
                    "${snapshot.ideasCount} ideas · ${snapshot.savedItemsCount} saved items"
                snapshot.nextReminder != null && config.contentMode != WidgetContentMode.BIRTHDAYS_EVENTS && config.contentMode != WidgetContentMode.TASKS_ONLY -> {
                    val timeStr = formatDueLabel(snapshot.nextReminder.effectiveTriggerMillis(), snapshot.zone, snapshot.today)
                    "⏰ ${snapshot.nextReminder.title} ($timeStr)"
                }
                nextBirthday != null -> "🎂 ${nextBirthday.first.name}'s Birthday (${OccasionCalculator.formatBirthdayCountdown(nextBirthday.second)})"
                nextEvent != null -> "✨ ${nextEvent.first.title} (${OccasionCalculator.formatEventCountdown(nextEvent.second)})"
                else -> "My Day · ${snapshot.todayCompletedCount} completed today"
            }
            views.setTextViewText(R.id.tv_upcoming_preview, preview)
            if (config.contentMode == WidgetContentMode.MEMORY) {
                views.setOnClickPendingIntent(R.id.tv_upcoming_preview, createOpenTabPendingIntent(context, "ideas", appWidgetId * 30 + 10))
            } else if (nextBirthday != null || nextEvent != null) {
                views.setOnClickPendingIntent(R.id.tv_upcoming_preview, createOpenTabPendingIntent(context, "people", appWidgetId * 30 + 10))
            }
        }

        val defaultTab = when (config.contentMode) {
            WidgetContentMode.MEMORY -> "ideas"
            WidgetContentMode.BIRTHDAYS_EVENTS -> "people"
            else -> "my_day"
        }
        views.setOnClickPendingIntent(R.id.widget_root, createOpenTabPendingIntent(context, defaultTab, appWidgetId * 30 + 11))
        views.setOnClickPendingIntent(R.id.btn_widget_config, createConfigureWidgetPendingIntent(context, appWidgetId))
        views.setOnClickPendingIntent(R.id.btn_widget_add, createQuickAddPendingIntent(context, appWidgetId * 30 + 12))
        views.setOnClickPendingIntent(R.id.btn_widget_refresh, createRefreshPendingIntent(context, appWidgetId * 30 + 13))

        return views
    }

    private fun buildLargeWidget(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfig,
        snapshot: WidgetDataSnapshot
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_large)
        val palette = paletteFor(config.themeMode)
        val items = buildItemsForConfig(config, snapshot)

        views.setInt(R.id.widget_root, "setBackgroundResource", palette.bgRes)
        views.setInt(R.id.layout_large_task_1, "setBackgroundResource", palette.cardRes)
        views.setInt(R.id.layout_large_task_2, "setBackgroundResource", palette.cardRes)
        views.setInt(R.id.layout_large_task_3, "setBackgroundResource", palette.cardRes)
        views.setInt(R.id.card_large_occasions, "setBackgroundResource", palette.cardRes)

        views.setTextColor(R.id.tv_widget_title, palette.primaryText)
        views.setTextColor(R.id.tv_widget_date, palette.secondaryText)
        views.setTextColor(R.id.tv_large_progress_pct, palette.accentText)
        views.setTextColor(R.id.tv_large_tasks_header, palette.accentText)
        views.setTextColor(R.id.tv_large_occasions_header, palette.secondaryAccent)
        views.setTextColor(R.id.tv_large_task_1_title, palette.primaryText)
        views.setTextColor(R.id.tv_large_task_2_title, palette.primaryText)
        views.setTextColor(R.id.tv_large_task_3_title, palette.primaryText)
        views.setTextColor(R.id.tv_large_task_1_time, palette.accentText)
        views.setTextColor(R.id.tv_large_task_2_time, palette.accentText)
        views.setTextColor(R.id.tv_large_task_3_time, palette.accentText)
        views.setTextColor(R.id.tv_large_empty_tasks, palette.secondaryText)
        views.setTextColor(R.id.tv_large_next_reminder, palette.primaryText)
        views.setTextColor(R.id.tv_large_next_occasion, palette.primaryText)

        views.setInt(R.id.btn_widget_config, "setColorFilter", palette.iconTint)
        views.setInt(R.id.btn_widget_refresh, "setColorFilter", palette.iconTint)
        views.setInt(R.id.btn_widget_add, "setColorFilter", palette.accentText)
        views.setInt(R.id.btn_large_task_1_check, "setColorFilter", palette.accentText)
        views.setInt(R.id.btn_large_task_2_check, "setColorFilter", palette.accentText)
        views.setInt(R.id.btn_large_task_3_check, "setColorFilter", palette.accentText)

        val dateStr = snapshot.today.format(DateTimeFormatter.ofPattern("EEEE, MMMM d"))
        views.setTextViewText(R.id.tv_widget_date, dateStr)

        val showProgress = config.layoutDensity == WidgetLayoutDensity.DETAILED &&
            config.contentMode != WidgetContentMode.BIRTHDAYS_EVENTS &&
            config.contentMode != WidgetContentMode.MEMORY &&
            snapshot.todayTotalCount > 0
        if (showProgress) {
            views.setViewVisibility(R.id.layout_large_progress, View.VISIBLE)
            val pct = ((snapshot.todayCompletedCount * 100f) / snapshot.todayTotalCount).toInt().coerceIn(0, 100)
            views.setProgressBar(R.id.progress_widget_daily, 100, pct, false)
            views.setTextViewText(R.id.tv_large_progress_pct, "$pct%")
        } else {
            views.setViewVisibility(R.id.layout_large_progress, View.GONE)
        }

        val scopeTitle = if (config.timeScope == WidgetTimeScope.TODAY) "TODAY" else "UPCOMING"
        val sectionTitle = when (config.contentMode) {
            WidgetContentMode.MEMORY -> "MEMORY (${snapshot.ideasCount} IDEAS · ${snapshot.savedItemsCount} SAVED)"
            WidgetContentMode.BIRTHDAYS_EVENTS -> "$scopeTitle'S BIRTHDAYS & EVENTS (${items.size})"
            WidgetContentMode.REMINDERS_ONLY -> "$scopeTitle'S REMINDERS (${items.size})"
            WidgetContentMode.TASKS_ONLY -> "$scopeTitle'S TASKS (${items.size})"
            else -> "$scopeTitle'S MY DAY (${items.size} PENDING · ${snapshot.todayCompletedCount} DONE)"
        }
        views.setTextViewText(R.id.tv_large_tasks_header, sectionTitle)

        if (items.isEmpty()) {
            views.setViewVisibility(R.id.tv_large_empty_tasks, View.VISIBLE)
            views.setTextViewText(
                R.id.tv_large_empty_tasks,
                if (config.contentMode == WidgetContentMode.BIRTHDAYS_EVENTS) {
                    "No birthdays or events in this window."
                } else {
                    "All caught up! Nothing pending."
                }
            )
            views.setViewVisibility(R.id.layout_large_task_1, View.GONE)
            views.setViewVisibility(R.id.layout_large_task_2, View.GONE)
            views.setViewVisibility(R.id.layout_large_task_3, View.GONE)
        } else {
            views.setViewVisibility(R.id.tv_large_empty_tasks, View.GONE)
            bindMediumRow(
                context, views,
                R.id.layout_large_task_1, R.id.btn_large_task_1_check,
                R.id.tv_large_task_1_title, R.id.tv_large_task_1_time,
                items.getOrNull(0), appWidgetId * 40 + 1
            )
            bindMediumRow(
                context, views,
                R.id.layout_large_task_2, R.id.btn_large_task_2_check,
                R.id.tv_large_task_2_title, R.id.tv_large_task_2_time,
                items.getOrNull(1), appWidgetId * 40 + 2
            )
            bindMediumRow(
                context, views,
                R.id.layout_large_task_3, R.id.btn_large_task_3_check,
                R.id.tv_large_task_3_title, R.id.tv_large_task_3_time,
                items.getOrNull(2), appWidgetId * 40 + 3
            )
        }

        val hideFooterCard = config.layoutDensity == WidgetLayoutDensity.COMPACT ||
            config.contentMode == WidgetContentMode.TASKS_ONLY ||
            config.contentMode == WidgetContentMode.BIRTHDAYS_EVENTS ||
            config.contentMode == WidgetContentMode.MEMORY
        if (hideFooterCard) {
            views.setViewVisibility(R.id.tv_large_occasions_header, View.GONE)
            views.setViewVisibility(R.id.card_large_occasions, View.GONE)
        } else {
            views.setViewVisibility(R.id.tv_large_occasions_header, View.VISIBLE)
            views.setViewVisibility(R.id.card_large_occasions, View.VISIBLE)

            val reminderLine = if (snapshot.nextReminder != null) {
                val time = formatDueLabel(snapshot.nextReminder.effectiveTriggerMillis(), snapshot.zone, snapshot.today)
                "⏰ Next Reminder: ${snapshot.nextReminder.title} ($time)"
            } else {
                "⏰ Next Reminder: None scheduled"
            }
            views.setTextViewText(R.id.tv_large_next_reminder, reminderLine)
            if (snapshot.nextReminder != null) {
                views.setOnClickPendingIntent(
                    R.id.tv_large_next_reminder,
                    createOpenTaskPendingIntent(context, snapshot.nextReminder.id, appWidgetId * 40 + 8)
                )
            }

            val nextBirthday = snapshot.upcomingBirthdays.firstOrNull()
            val nextEvent = snapshot.upcomingEvents.firstOrNull()
            val occasionLine = when {
                nextBirthday != null ->
                    "🎂 Next Birthday: ${nextBirthday.first.name} (${OccasionCalculator.formatBirthdayCountdown(nextBirthday.second)})"
                nextEvent != null ->
                    "✨ Next Event: ${nextEvent.first.title} (${OccasionCalculator.formatEventCountdown(nextEvent.second)})"
                else -> "🎂 Next Occasion: None in next 30 days"
            }
            views.setTextViewText(R.id.tv_large_next_occasion, occasionLine)
            views.setOnClickPendingIntent(
                R.id.tv_large_next_occasion,
                createOpenTabPendingIntent(context, "people", appWidgetId * 40 + 9)
            )
        }

        val defaultTab = when (config.contentMode) {
            WidgetContentMode.MEMORY -> "ideas"
            WidgetContentMode.BIRTHDAYS_EVENTS -> "people"
            else -> "my_day"
        }
        views.setOnClickPendingIntent(R.id.widget_root, createOpenTabPendingIntent(context, defaultTab, appWidgetId * 40 + 10))
        views.setOnClickPendingIntent(R.id.btn_widget_config, createConfigureWidgetPendingIntent(context, appWidgetId))
        views.setOnClickPendingIntent(R.id.btn_widget_add, createQuickAddPendingIntent(context, appWidgetId * 40 + 11))
        views.setOnClickPendingIntent(R.id.btn_widget_refresh, createRefreshPendingIntent(context, appWidgetId * 40 + 12))

        return views
    }

    private fun bindMediumRow(
        context: Context,
        views: RemoteViews,
        rowId: Int,
        checkBtnId: Int,
        titleId: Int,
        timeId: Int,
        item: WidgetItem?,
        reqSeed: Int
    ) {
        if (item == null) {
            views.setViewVisibility(rowId, View.GONE)
            return
        }
        views.setViewVisibility(rowId, View.VISIBLE)
        views.setTextViewText(titleId, item.title)
        views.setTextViewText(timeId, item.timeText)

        if (item.taskId != null) {
            views.setViewVisibility(checkBtnId, View.VISIBLE)
            views.setOnClickPendingIntent(checkBtnId, createCompleteTaskPendingIntent(context, item.taskId, reqSeed * 10 + 1))
            views.setOnClickPendingIntent(rowId, createOpenTaskPendingIntent(context, item.taskId, reqSeed * 10 + 2))
        } else {
            views.setViewVisibility(checkBtnId, View.GONE)
            views.setOnClickPendingIntent(rowId, createOpenTabPendingIntent(context, item.openTab ?: "people", reqSeed * 10 + 3))
        }
    }

    private fun formatDueLabel(millis: Long?, zone: ZoneId, today: LocalDate): String {
        if (millis == null) return ""
        val zdt = Instant.ofEpochMilli(millis).atZone(zone)
        val date = zdt.toLocalDate()
        val time = DateTimeFormatter.ofPattern("h:mm a").format(zdt.toLocalTime())
        return when {
            date == today -> time
            date == today.plusDays(1) -> "Tom · $time"
            date.isBefore(today) -> "${date.format(DateTimeFormatter.ofPattern("MMM d"))}!"
            else -> date.format(DateTimeFormatter.ofPattern("MMM d"))
        }
    }

    private fun createOpenTaskPendingIntent(context: Context, taskId: Long, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.parse("tymora://open/task/$taskId/$requestCode")
            putExtra(MainActivity.EXTRA_OPEN_TASK_ID, taskId)
        }
        return PendingIntent.getActivity(
            context,
            400_000 + requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createOpenTabPendingIntent(context: Context, tabName: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.parse("tymora://open/tab/$tabName/$requestCode")
            putExtra(EXTRA_OPEN_TAB, tabName)
        }
        return PendingIntent.getActivity(
            context,
            450_000 + requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createQuickAddPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.parse("tymora://quickadd/$requestCode")
            putExtra(EXTRA_OPEN_QUICK_ADD, true)
        }
        return PendingIntent.getActivity(
            context,
            500_000 + requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createCompleteTaskPendingIntent(context: Context, taskId: Long, requestCode: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_COMPLETE_TASK
            data = Uri.parse("tymora://complete/$taskId/$requestCode")
            putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            600_000 + requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createRefreshPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, TymoraSmallWidgetProvider::class.java).apply {
            action = ACTION_REFRESH_WIDGETS
            data = Uri.parse("tymora://refresh/$requestCode")
        }
        return PendingIntent.getBroadcast(
            context,
            700_000 + requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createConfigureWidgetPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, TymoraWidgetConfigActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.parse("tymora://configure/$appWidgetId")
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getActivity(
            context,
            800_000 + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
