package com.cadence.tasks

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cadence.tasks.alarm.NotificationHelper
import com.cadence.tasks.data.local.TaskWithDetails
import com.cadence.tasks.ui.components.SnoozeDialog
import com.cadence.tasks.ui.components.TaskEditorSheet
import com.cadence.tasks.ui.screens.CalendarScreen
import com.cadence.tasks.ui.screens.ProgressScreen
import com.cadence.tasks.ui.screens.SettingsScreen
import com.cadence.tasks.ui.screens.TasksScreen
import com.cadence.tasks.ui.theme.CadenceTheme
import com.cadence.tasks.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class AppTab(val label: String) {
    TASKS("Tasks"),
    CALENDAR("Calendar"),
    PROGRESS("Progress"),
    SETTINGS("Settings")
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialTaskId = intent?.getLongExtra(NotificationHelper.EXTRA_TASK_ID, -1L) ?: -1L
        val app = application as CadenceApplication

        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(app, app.container)
            )
            CadenceRoot(viewModel = viewModel, initialTaskId = initialTaskId)
        }
    }
}

@Composable
private fun CadenceRoot(
    viewModel: MainViewModel,
    initialTaskId: Long
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsState()
    val allTasks by viewModel.allTasks.collectAsState()
    val filteredTasks by viewModel.filteredTasks.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val history by viewModel.history.collectAsState()
    val filterState by viewModel.filterState.collectAsState()
    val permissionStatus by viewModel.permissionStatus.collectAsState()

    var currentTab by remember { mutableStateOf(AppTab.TASKS) }
    var editingTask by remember { mutableStateOf<TaskWithDetails?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editorInitialDate by remember { mutableStateOf<LocalDate?>(null) }
    var snoozingTask by remember { mutableStateOf<TaskWithDetails?>(null) }
    var pendingRestoreReplace by remember { mutableStateOf(false) }

    // Refresh permission status whenever user returns from system settings
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Open task if launched from a notification tap
    LaunchedEffect(initialTaskId, allTasks) {
        if (initialTaskId > 0L) {
            val match = allTasks.firstOrNull { it.task.id == initialTaskId }
            if (match != null) {
                editingTask = match
                showEditor = true
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    val json = viewModel.exportBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open destination file")
                    }
                }
                snackbarHostState.showSnackbar(
                    if (result.isSuccess) "Backup exported successfully"
                    else "Export failed: ${result.exceptionOrNull()?.localizedMessage ?: "Unknown error"}"
                )
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val readResult = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Unable to read selected backup file")
                    }
                }
                readResult.fold(
                    onSuccess = { jsonText ->
                        val restoreResult = viewModel.importBackupJson(jsonText, pendingRestoreReplace)
                        restoreResult.fold(
                            onSuccess = { summary ->
                                snackbarHostState.showSnackbar(
                                    "Restored ${summary.tasksRestored} tasks & ${summary.categoriesRestored} categories"
                                )
                            },
                            onFailure = { err ->
                                snackbarHostState.showSnackbar("Invalid backup file: ${err.localizedMessage}")
                            }
                        )
                    },
                    onFailure = { err ->
                        snackbarHostState.showSnackbar("Could not open file: ${err.localizedMessage}")
                    }
                )
            }
        }
    }

    fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            context.startActivity(intent)
        }
    }

    fun requestExactAlarms() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            context.startActivity(intent)
        }
    }

    CadenceTheme(
        themeMode = settings.themeMode,
        useDynamicColor = settings.useDynamicColor
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (currentTab == AppTab.TASKS || currentTab == AppTab.CALENDAR) {
                    FloatingActionButton(
                        onClick = {
                            editingTask = null
                            editorInitialDate = null
                            showEditor = true
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Create task")
                    }
                }
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentTab == AppTab.TASKS,
                        onClick = { currentTab = AppTab.TASKS },
                        icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
                        label = { Text("Tasks") }
                    )
                    NavigationBarItem(
                        selected = currentTab == AppTab.CALENDAR,
                        onClick = { currentTab = AppTab.CALENDAR },
                        icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                        label = { Text("Calendar") }
                    )
                    NavigationBarItem(
                        selected = currentTab == AppTab.PROGRESS,
                        onClick = { currentTab = AppTab.PROGRESS },
                        icon = { Icon(Icons.Rounded.Insights, contentDescription = null) },
                        label = { Text("Progress") }
                    )
                    NavigationBarItem(
                        selected = currentTab == AppTab.SETTINGS,
                        onClick = { currentTab = AppTab.SETTINGS },
                        icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        label = { Text("Settings") }
                    )
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                when (currentTab) {
                    AppTab.TASKS -> TasksScreen(
                        tasks = filteredTasks,
                        allTasks = allTasks,
                        categories = categories,
                        filterState = filterState,
                        permissionStatus = permissionStatus,
                        onRequestNotificationPermission = ::requestNotifications,
                        onRequestExactAlarmPermission = ::requestExactAlarms,
                        onSearchChange = viewModel::updateSearchQuery,
                        onQuickFilterChange = viewModel::updateQuickFilter,
                        onCategoryFilterChange = viewModel::updateCategoryFilter,
                        onPriorityFilterChange = viewModel::updatePriorityFilter,
                        onReminderModeFilterChange = viewModel::updateReminderModeFilter,
                        onTagFilterChange = viewModel::updateTagFilter,
                        onClearExtraFilters = viewModel::clearExtraFilters,
                        onToggleComplete = viewModel::completeTask,
                        onReopenTask = viewModel::reopenTask,
                        onTaskClick = { item ->
                            editingTask = item
                            editorInitialDate = null
                            showEditor = true
                        },
                        onToggleSubtask = viewModel::toggleSubtask,
                        onSnoozeClick = { item -> snoozingTask = item },
                        onAddTaskClick = {
                            editingTask = null
                            editorInitialDate = null
                            showEditor = true
                        }
                    )
                    AppTab.CALENDAR -> CalendarScreen(
                        tasks = allTasks,
                        onToggleComplete = viewModel::completeTask,
                        onReopenTask = viewModel::reopenTask,
                        onTaskClick = { item ->
                            editingTask = item
                            editorInitialDate = null
                            showEditor = true
                        },
                        onToggleSubtask = viewModel::toggleSubtask,
                        onSnoozeClick = { item -> snoozingTask = item },
                        onAddTaskForDate = { date ->
                            editingTask = null
                            editorInitialDate = date
                            showEditor = true
                        }
                    )
                    AppTab.PROGRESS -> ProgressScreen(
                        tasks = allTasks,
                        history = history,
                        onDeleteHistoryEntry = viewModel::deleteHistoryEntry,
                        onClearHistory = viewModel::clearHistory
                    )
                    AppTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        categories = categories,
                        permissionStatus = permissionStatus,
                        onThemeModeChange = viewModel::setThemeMode,
                        onDynamicColorChange = viewModel::setUseDynamicColor,
                        onDefaultSnoozeChange = viewModel::setDefaultSnoozeMinutes,
                        onDefaultSoundChange = viewModel::setDefaultSoundEnabled,
                        onDefaultVibrationChange = viewModel::setDefaultVibrationEnabled,
                        onDefaultAlarmSoundChange = viewModel::setDefaultAlarmSound,
                        onRequestNotificationPermission = ::requestNotifications,
                        onRequestExactAlarmPermission = ::requestExactAlarms,
                        onSaveCategory = viewModel::saveCategory,
                        onDeleteCategory = viewModel::deleteCategory,
                        onExportBackup = {
                            val dateStamp = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                            exportBackupLauncher.launch("tymora-backup-$dateStamp.json")
                        },
                        onImportBackup = { replace ->
                            pendingRestoreReplace = replace
                            importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        }
                    )
                }
            }
        }
    }

    if (showEditor) {
        TaskEditorSheet(
            existingTask = editingTask,
            initialDate = editorInitialDate,
            categories = categories,
            userSettings = settings,
            onDismiss = { showEditor = false },
            onSave = { task, subtasks ->
                viewModel.saveTask(task, subtasks) {
                    showEditor = false
                }
            },
            onDelete = { id ->
                viewModel.deleteTask(id)
                showEditor = false
            },
            onCreateCategory = { name, color ->
                viewModel.saveCategory(name, color)
            }
        )
    }

    snoozingTask?.let { target ->
        SnoozeDialog(
            taskTitle = target.task.title,
            onDismiss = { snoozingTask = null },
            onSelectMinutes = { mins ->
                viewModel.snoozeTask(target.task.id, mins)
                snoozingTask = null
                scope.launch {
                    snackbarHostState.showSnackbar("Snoozed for $mins minutes")
                }
            }
        )
    }
}
