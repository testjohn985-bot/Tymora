package com.cadence.tasks

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cadence.tasks.alarm.NotificationHelper
import com.cadence.tasks.data.local.EventWithPerson
import com.cadence.tasks.data.local.IdeaMemoryEntity
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.SavedItemEntity
import com.cadence.tasks.data.local.TaskWithDetails
import com.cadence.tasks.domain.SaveAnythingParser
import com.cadence.tasks.ui.components.EventEditorSheet
import com.cadence.tasks.ui.components.IdeaEditorSheet
import com.cadence.tasks.ui.components.IncomingShareDraft
import com.cadence.tasks.ui.components.PersonEditorSheet
import com.cadence.tasks.ui.components.QuickAddDialog
import com.cadence.tasks.ui.components.SaveAnythingSheet
import com.cadence.tasks.ui.components.SnoozeDialog
import com.cadence.tasks.ui.components.TaskEditorSheet
import com.cadence.tasks.ui.screens.CalendarScreen
import com.cadence.tasks.ui.screens.IdeasMemoryScreen
import com.cadence.tasks.ui.screens.MyDayScreen
import com.cadence.tasks.ui.screens.PeopleEventsScreen
import com.cadence.tasks.ui.screens.ProgressScreen
import com.cadence.tasks.ui.screens.SaveAnythingScreen
import com.cadence.tasks.ui.screens.SettingsScreen
import com.cadence.tasks.ui.screens.SmartImportScreen
import com.cadence.tasks.ui.screens.TasksScreen
import com.cadence.tasks.ui.theme.CadenceTheme
import com.cadence.tasks.ui.viewmodel.MainViewModel
import com.cadence.tasks.widget.TymoraWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class AppTab(val label: String) {
    TASKS("Tasks"),
    CALENDAR("Calendar"),
    PEOPLE("People"),
    LIBRARY("Library"),
    SETTINGS("Settings")
}

private data class LaunchPayload(
    val taskId: Long = -1L,
    val savedItemId: Long = -1L,
    val launchSavedUrl: Boolean = false,
    val openQuickAdd: Boolean = false,
    val tabName: String? = null,
    val incomingShare: IncomingShareDraft? = null,
    val nonce: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {

    private var launchPayloadState by mutableStateOf(LaunchPayload())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        launchPayloadState = extractPayload(intent)
        val app = application as CadenceApplication

        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(app, app.container)
            )
            CadenceRoot(
                viewModel = viewModel,
                launchPayload = launchPayloadState
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchPayloadState = extractPayload(intent)
    }

    private fun extractImageUri(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                ?: intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)?.firstOrNull()
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                ?: @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.firstOrNull()
        }
    }

    private fun extractPayload(intent: Intent?): LaunchPayload {
        val taskId = intent?.getLongExtra(EXTRA_OPEN_TASK_ID, -1L)?.takeIf { it > 0 }
            ?: intent?.getLongExtra(NotificationHelper.EXTRA_TASK_ID, -1L) ?: -1L
        val savedItemId = intent?.getLongExtra(NotificationHelper.EXTRA_SAVED_ITEM_ID, -1L) ?: -1L
        val launchSavedUrl = intent?.getBooleanExtra(NotificationHelper.EXTRA_LAUNCH_SAVED_URL, false) ?: false
        val openQuickAdd = intent?.getBooleanExtra(
            TymoraWidgetUpdater.EXTRA_OPEN_QUICK_ADD,
            false
        ) ?: false
        val tabName = intent?.getStringExtra(TymoraWidgetUpdater.EXTRA_OPEN_TAB)

        val incomingShare = if (intent?.action == Intent.ACTION_SEND || intent?.action == Intent.ACTION_SEND_MULTIPLE) {
            val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
                ?: intent.getStringExtra(Intent.EXTRA_TITLE)
                ?: ""
            val rawExtraText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            val rawClipText = if (rawExtraText.isBlank()) {
                intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString().orEmpty()
            } else {
                ""
            }
            val sharedText = rawExtraText.ifBlank { rawClipText }
            val imageUri = extractImageUri(intent)
            if (subject.isNotBlank() || sharedText.isNotBlank() || imageUri != null) {
                IncomingShareDraft(
                    subject = subject.trim(),
                    text = sharedText.trim(),
                    imageUri = imageUri
                )
            } else {
                null
            }
        } else {
            null
        }

        return LaunchPayload(
            taskId = taskId,
            savedItemId = savedItemId,
            launchSavedUrl = launchSavedUrl,
            openQuickAdd = openQuickAdd,
            tabName = tabName,
            incomingShare = incomingShare
        )
    }

    companion object {
        const val EXTRA_OPEN_TASK_ID = "extra_open_task_id"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CadenceRoot(
    viewModel: MainViewModel,
    launchPayload: LaunchPayload
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsState()
    val allTasks by viewModel.allTasks.collectAsState()
    val filteredTasks by viewModel.filteredTasks.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val history by viewModel.history.collectAsState()
    val allPeople by viewModel.allPeople.collectAsState()
    val allEvents by viewModel.allEvents.collectAsState()
    val voiceRecordings by viewModel.voiceRecordings.collectAsState()
    val filterState by viewModel.filterState.collectAsState()
    val permissionStatus by viewModel.permissionStatus.collectAsState()

    val allIdeas by viewModel.allIdeas.collectAsState()
    val filteredIdeas by viewModel.filteredIdeas.collectAsState()
    val ideasFilterState by viewModel.ideasFilterState.collectAsState()

    val allSavedItems by viewModel.allSavedItems.collectAsState()
    val filteredSavedItems by viewModel.filteredSavedItems.collectAsState()
    val savedFilterState by viewModel.savedFilterState.collectAsState()

    var currentTab by remember { mutableStateOf(AppTab.TASKS) }
    var tasksSubTabIndex by remember { mutableIntStateOf(0) } // 0 = My Day, 1 = All Tasks, 2 = Progress
    var librarySubTabIndex by remember { mutableIntStateOf(0) } // 0 = Ideas & Memory, 1 = Save Anything
    var lastHandledTaskNonce by remember { mutableStateOf(-1L) }
    var lastHandledSavedNonce by remember { mutableStateOf(-1L) }

    var editingTask by remember { mutableStateOf<TaskWithDetails?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editorInitialDate by remember { mutableStateOf<LocalDate?>(null) }
    var taskPrefillTitle by remember { mutableStateOf<String?>(null) }
    var taskPrefillNotes by remember { mutableStateOf<String?>(null) }
    var snoozingTask by remember { mutableStateOf<TaskWithDetails?>(null) }

    var editingPerson by remember { mutableStateOf<PersonEntity?>(null) }
    var showPersonEditor by remember { mutableStateOf(false) }

    var editingEvent by remember { mutableStateOf<EventWithPerson?>(null) }
    var showEventEditor by remember { mutableStateOf(false) }

    var editingIdea by remember { mutableStateOf<IdeaMemoryEntity?>(null) }
    var showIdeaEditor by remember { mutableStateOf(false) }

    var editingSavedItem by remember { mutableStateOf<SavedItemEntity?>(null) }
    var incomingShareDraft by remember { mutableStateOf<IncomingShareDraft?>(null) }
    var showSavedSheet by remember { mutableStateOf(false) }

    var showQuickAdd by remember { mutableStateOf(false) }
    var showSmartImport by remember { mutableStateOf(false) }

    var pendingRestoreReplace by remember { mutableStateOf(false) }

    fun openExternalUrl(rawUrl: String) {
        val normalized = SaveAnythingParser.normalizeUrl(rawUrl)
        if (!SaveAnythingParser.isValidWebUrl(normalized)) {
            scope.launch {
                snackbarHostState.showSnackbar("Invalid or missing web URL")
            }
            return
        }
        runCatching {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
        }.onFailure {
            scope.launch {
                snackbarHostState.showSnackbar("No app available to open this link")
            }
        }
    }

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

    // Handle external intent launches (tabs, Quick Add, Android Share Sheet)
    LaunchedEffect(launchPayload.nonce) {
        when (launchPayload.tabName) {
            "people" -> currentTab = AppTab.PEOPLE
            "calendar" -> currentTab = AppTab.CALENDAR
            "progress" -> {
                currentTab = AppTab.TASKS
                tasksSubTabIndex = 2
            }
            "ideas" -> {
                currentTab = AppTab.LIBRARY
                librarySubTabIndex = 0
            }
            "saved", "save_anything" -> {
                currentTab = AppTab.LIBRARY
                librarySubTabIndex = 1
            }
            "settings" -> currentTab = AppTab.SETTINGS
            "tasks" -> {
                currentTab = AppTab.TASKS
                tasksSubTabIndex = 1
            }
            "my_day" -> {
                currentTab = AppTab.TASKS
                tasksSubTabIndex = 0
            }
            "smart_import" -> showSmartImport = true
        }
        if (launchPayload.openQuickAdd) {
            showQuickAdd = true
        }
        launchPayload.incomingShare?.let { draft ->
            currentTab = AppTab.LIBRARY
            librarySubTabIndex = 1
            editingSavedItem = null
            incomingShareDraft = draft
            showSavedSheet = true
        }
    }

    // Open task if launched from a notification or widget tap
    LaunchedEffect(launchPayload.nonce, launchPayload.taskId, allTasks) {
        if (launchPayload.taskId > 0L && lastHandledTaskNonce != launchPayload.nonce) {
            val match = allTasks.firstOrNull { it.task.id == launchPayload.taskId }
            if (match != null) {
                lastHandledTaskNonce = launchPayload.nonce
                editingTask = match
                editorInitialDate = null
                taskPrefillTitle = null
                taskPrefillNotes = null
                showEditor = true
            }
        }
    }

    // Open saved item or launch its saved URL when triggered from a reminder notification
    LaunchedEffect(launchPayload.nonce, launchPayload.savedItemId, allSavedItems) {
        if (launchPayload.savedItemId > 0L && lastHandledSavedNonce != launchPayload.nonce) {
            val match = allSavedItems.firstOrNull { it.id == launchPayload.savedItemId }
            if (match != null) {
                lastHandledSavedNonce = launchPayload.nonce
                currentTab = AppTab.LIBRARY
                librarySubTabIndex = 1
                if (launchPayload.launchSavedUrl && SaveAnythingParser.isValidWebUrl(match.url)) {
                    openExternalUrl(match.url)
                } else {
                    editingSavedItem = match
                    incomingShareDraft = null
                    showSavedSheet = true
                }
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
                                    "Restored ${summary.tasksRestored} tasks, ${summary.ideasRestored} ideas & ${summary.savedItemsRestored} saved items"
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
        if (showSmartImport) {
            BackHandler { showSmartImport = false }
            SmartImportScreen(
                existingTasks = allTasks,
                existingEvents = allEvents,
                existingPeople = allPeople,
                onClose = { showSmartImport = false },
                onConfirmImport = { items, defaultReminder ->
                    viewModel.importSmartItems(items, defaultReminder)
                }
            )
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    if (currentTab != AppTab.SETTINGS) {
                        FloatingActionButton(
                            onClick = {
                                when (currentTab) {
                                    AppTab.LIBRARY -> {
                                        if (librarySubTabIndex == 0) {
                                            editingIdea = null
                                            showIdeaEditor = true
                                        } else {
                                            editingSavedItem = null
                                            incomingShareDraft = null
                                            showSavedSheet = true
                                        }
                                    }
                                    else -> showQuickAdd = true
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add")
                        }
                    }
                },
                bottomBar = {
                    NavigationBar {
                        NavigationBarItem(
                            selected = currentTab == AppTab.TASKS,
                            onClick = { currentTab = AppTab.TASKS },
                            icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
                            label = { Text("Tasks", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                        NavigationBarItem(
                            selected = currentTab == AppTab.CALENDAR,
                            onClick = { currentTab = AppTab.CALENDAR },
                            icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                            label = { Text("Calendar", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                        NavigationBarItem(
                            selected = currentTab == AppTab.PEOPLE,
                            onClick = { currentTab = AppTab.PEOPLE },
                            icon = { Icon(Icons.Rounded.Cake, contentDescription = null) },
                            label = { Text("People", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                        NavigationBarItem(
                            selected = currentTab == AppTab.LIBRARY,
                            onClick = { currentTab = AppTab.LIBRARY },
                            icon = { Icon(Icons.Rounded.Bookmarks, contentDescription = null) },
                            label = { Text("Library", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                        NavigationBarItem(
                            selected = currentTab == AppTab.SETTINGS,
                            onClick = { currentTab = AppTab.SETTINGS },
                            icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                            label = { Text("Settings", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    when (currentTab) {
                        AppTab.TASKS -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                SecondaryTabRow(
                                    selectedTabIndex = tasksSubTabIndex,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Tab(
                                        selected = tasksSubTabIndex == 0,
                                        onClick = { tasksSubTabIndex = 0 },
                                        text = { Text("My Day", maxLines = 1) }
                                    )
                                    Tab(
                                        selected = tasksSubTabIndex == 1,
                                        onClick = { tasksSubTabIndex = 1 },
                                        text = { Text("All Tasks", maxLines = 1) }
                                    )
                                    Tab(
                                        selected = tasksSubTabIndex == 2,
                                        onClick = { tasksSubTabIndex = 2 },
                                        text = { Text("Progress", maxLines = 1) }
                                    )
                                }

                                when (tasksSubTabIndex) {
                                    0 -> MyDayScreen(
                                        allTasks = allTasks,
                                        history = history,
                                        people = allPeople,
                                        events = allEvents,
                                        permissionStatus = permissionStatus,
                                        onRequestNotificationPermission = ::requestNotifications,
                                        onRequestExactAlarmPermission = ::requestExactAlarms,
                                        onToggleComplete = viewModel::completeTask,
                                        onReopenTask = viewModel::reopenTask,
                                        onTaskClick = { item ->
                                            editingTask = item
                                            editorInitialDate = null
                                            taskPrefillTitle = null
                                            taskPrefillNotes = null
                                            showEditor = true
                                        },
                                        onToggleSubtask = viewModel::toggleSubtask,
                                        onSnoozeClick = { item -> snoozingTask = item },
                                        onRescheduleToToday = { item ->
                                            viewModel.rescheduleTaskToToday(item.task.id)
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Moved \"${item.task.title}\" to Today")
                                            }
                                        },
                                        onPersonClick = { person ->
                                            editingPerson = person
                                            showPersonEditor = true
                                        },
                                        onEventClick = { item ->
                                            editingEvent = item
                                            showEventEditor = true
                                        },
                                        onAddTaskClick = {
                                            editingTask = null
                                            editorInitialDate = LocalDate.now()
                                            taskPrefillTitle = null
                                            taskPrefillNotes = null
                                            showEditor = true
                                        },
                                        onSmartImportClick = { showSmartImport = true }
                                    )
                                    1 -> TasksScreen(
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
                                            taskPrefillTitle = null
                                            taskPrefillNotes = null
                                            showEditor = true
                                        },
                                        onToggleSubtask = viewModel::toggleSubtask,
                                        onSnoozeClick = { item -> snoozingTask = item },
                                        onAddTaskClick = {
                                            editingTask = null
                                            editorInitialDate = null
                                            taskPrefillTitle = null
                                            taskPrefillNotes = null
                                            showEditor = true
                                        },
                                        onSmartImportClick = { showSmartImport = true }
                                    )
                                    else -> ProgressScreen(
                                        tasks = allTasks,
                                        history = history,
                                        onDeleteHistoryEntry = viewModel::deleteHistoryEntry,
                                        onClearHistory = viewModel::clearHistory
                                    )
                                }
                            }
                        }

                        AppTab.CALENDAR -> CalendarScreen(
                            tasks = allTasks,
                            people = allPeople,
                            events = allEvents,
                            onToggleComplete = viewModel::completeTask,
                            onReopenTask = viewModel::reopenTask,
                            onTaskClick = { item ->
                                editingTask = item
                                editorInitialDate = null
                                taskPrefillTitle = null
                                taskPrefillNotes = null
                                showEditor = true
                            },
                            onToggleSubtask = viewModel::toggleSubtask,
                            onSnoozeClick = { item -> snoozingTask = item },
                            onAddTaskForDate = { date ->
                                editingTask = null
                                editorInitialDate = date
                                taskPrefillTitle = null
                                taskPrefillNotes = null
                                showEditor = true
                            },
                            onPersonClick = { person ->
                                editingPerson = person
                                showPersonEditor = true
                            },
                            onEventClick = { item ->
                                editingEvent = item
                                showEventEditor = true
                            }
                        )

                        AppTab.PEOPLE -> PeopleEventsScreen(
                            people = allPeople,
                            events = allEvents,
                            onAddPersonClick = {
                                editingPerson = null
                                showPersonEditor = true
                            },
                            onEditPersonClick = { person ->
                                editingPerson = person
                                showPersonEditor = true
                            },
                            onAddEventClick = {
                                editingEvent = null
                                showEventEditor = true
                            },
                            onEditEventClick = { item ->
                                editingEvent = item
                                showEventEditor = true
                            },
                            onSmartImportClick = { showSmartImport = true }
                        )

                        AppTab.LIBRARY -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                SecondaryTabRow(
                                    selectedTabIndex = librarySubTabIndex,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Tab(
                                        selected = librarySubTabIndex == 0,
                                        onClick = { librarySubTabIndex = 0 },
                                        text = { Text("Ideas & Memory", maxLines = 1) }
                                    )
                                    Tab(
                                        selected = librarySubTabIndex == 1,
                                        onClick = { librarySubTabIndex = 1 },
                                        text = { Text("Save Anything", maxLines = 1) }
                                    )
                                }

                                if (librarySubTabIndex == 0) {
                                    IdeasMemoryScreen(
                                        ideas = filteredIdeas,
                                        allIdeas = allIdeas,
                                        filterState = ideasFilterState,
                                        onSearchChange = viewModel::updateIdeasSearchQuery,
                                        onEntryTypeChange = viewModel::updateIdeasEntryType,
                                        onFolderChange = viewModel::updateIdeasFolder,
                                        onTagChange = viewModel::updateIdeasTag,
                                        onTogglePinnedOnly = viewModel::toggleIdeasPinnedOnly,
                                        onClearFilters = viewModel::clearIdeasFilters,
                                        onQuickSaveIdea = { title, content ->
                                            viewModel.saveIdea(
                                                IdeaMemoryEntity(
                                                    title = title,
                                                    content = content
                                                )
                                            ) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Saved to Ideas & Memory")
                                                }
                                            }
                                        },
                                        onIdeaClick = { idea ->
                                            editingIdea = idea
                                            showIdeaEditor = true
                                        },
                                        onTogglePin = viewModel::toggleIdeaPinned,
                                        onDeleteIdea = { idea ->
                                            viewModel.deleteIdea(idea.id)
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Deleted entry")
                                            }
                                        },
                                        onCopyToSaveAnything = { idea ->
                                            viewModel.copyIdeaToSavedItem(idea, removeFromIdeas = false) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Copied to Save Anything")
                                                }
                                            }
                                        },
                                        onMoveToSaveAnything = { idea ->
                                            viewModel.copyIdeaToSavedItem(idea, removeFromIdeas = true) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Moved to Save Anything")
                                                }
                                            }
                                        },
                                        onCreateTaskFromIdea = { idea ->
                                            editingTask = null
                                            editorInitialDate = null
                                            taskPrefillTitle = idea.title
                                            taskPrefillNotes = idea.content
                                            showEditor = true
                                        },
                                        onAddIdeaClick = {
                                            editingIdea = null
                                            showIdeaEditor = true
                                        }
                                    )
                                } else {
                                    SaveAnythingScreen(
                                        items = filteredSavedItems,
                                        allItems = allSavedItems,
                                        allTasks = allTasks,
                                        filterState = savedFilterState,
                                        onSearchChange = viewModel::updateSavedSearchQuery,
                                        onContentTypeChange = viewModel::updateSavedContentType,
                                        onCategoryChange = viewModel::updateSavedCategory,
                                        onTagChange = viewModel::updateSavedTag,
                                        onTogglePinnedOnly = viewModel::toggleSavedPinnedOnly,
                                        onToggleUnviewedOnly = viewModel::toggleSavedUnviewedOnly,
                                        onClearFilters = viewModel::clearSavedFilters,
                                        onQuickSaveInput = { rawInput ->
                                            val parsed = SaveAnythingParser.parseTextOrUrl(
                                                subject = null,
                                                rawText = rawInput
                                            )
                                            val draftItem = SavedItemEntity(
                                                title = parsed.title.ifBlank { "Saved item" },
                                                url = parsed.url,
                                                note = parsed.note,
                                                sharedText = parsed.sharedText,
                                                contentType = parsed.contentType
                                            )
                                            viewModel.saveSavedItem(
                                                item = draftItem,
                                                reminderAtMillis = null,
                                                reminderMode = com.cadence.tasks.data.model.ReminderMode.NONE,
                                                soundEnabled = settings.defaultSoundEnabled,
                                                vibrationEnabled = settings.defaultVibrationEnabled
                                            ) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Saved to library (no reminder)")
                                                }
                                            }
                                        },
                                        onItemClick = { item ->
                                            editingSavedItem = item
                                            incomingShareDraft = null
                                            showSavedSheet = true
                                        },
                                        onOpenUrl = ::openExternalUrl,
                                        onTogglePin = viewModel::toggleSavedItemPinned,
                                        onToggleViewed = viewModel::toggleSavedItemViewed,
                                        onCancelReminder = { item ->
                                            viewModel.cancelSavedItemReminder(item) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Reminder removed")
                                                }
                                            }
                                        },
                                        onDeleteItem = { item, deleteLinked ->
                                            viewModel.deleteSavedItem(item, deleteLinked) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Removed from Save Anything")
                                                }
                                            }
                                        },
                                        onCopyToIdeas = { item ->
                                            viewModel.copySavedItemToIdea(item, removeFromSaved = false) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Copied to Ideas & Memory")
                                                }
                                            }
                                        },
                                        onMoveToIdeas = { item, deleteLinked ->
                                            viewModel.copySavedItemToIdea(
                                                item = item,
                                                removeFromSaved = true,
                                                deleteLinkedReminder = deleteLinked
                                            ) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Moved to Ideas & Memory")
                                                }
                                            }
                                        },
                                        onConvertToTask = { item ->
                                            editingTask = null
                                            editorInitialDate = null
                                            taskPrefillTitle = item.title.ifBlank { "Check saved item" }
                                            taskPrefillNotes = listOfNotNull(
                                                item.url.takeIf { it.isNotBlank() },
                                                item.note.takeIf { it.isNotBlank() },
                                                item.sharedText.takeIf { it.isNotBlank() && it != item.note }
                                            ).joinToString("\n\n")
                                            showEditor = true
                                        },
                                        onAddClick = {
                                            editingSavedItem = null
                                            incomingShareDraft = null
                                            showSavedSheet = true
                                        }
                                    )
                                }
                            }
                        }

                        AppTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            categories = categories,
                            voiceRecordings = voiceRecordings,
                            permissionStatus = permissionStatus,
                            onThemeModeChange = viewModel::setThemeMode,
                            onDynamicColorChange = viewModel::setUseDynamicColor,
                            onDefaultSnoozeChange = viewModel::setDefaultSnoozeMinutes,
                            onDefaultSoundChange = viewModel::setDefaultSoundEnabled,
                            onDefaultVibrationChange = viewModel::setDefaultVibrationEnabled,
                            onDefaultAlarmSoundChange = viewModel::setDefaultAlarmSound,
                            onPersistentNotificationsChange = viewModel::setPersistentNotificationsEnabled,
                            onPersistentScopeChange = viewModel::setPersistentNotificationScope,
                            onPersistentBehaviorChange = viewModel::setPersistentNotificationBehavior,
                            onSaveVoiceRecording = viewModel::saveVoiceRecording,
                            onRenameVoiceRecording = viewModel::renameVoiceRecording,
                            onCheckVoiceUsage = viewModel::getVoiceRecordingUsage,
                            onDeleteVoiceRecording = viewModel::deleteVoiceRecording,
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
                            },
                            onOpenSmartImport = { showSmartImport = true }
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        TaskEditorSheet(
            existingTask = editingTask,
            initialDate = editorInitialDate,
            prefillTitle = taskPrefillTitle,
            prefillNotes = taskPrefillNotes,
            categories = categories,
            userSettings = settings,
            voiceRecordings = voiceRecordings,
            onSaveVoiceRecording = viewModel::saveVoiceRecording,
            onRenameVoiceRecording = viewModel::renameVoiceRecording,
            onCheckVoiceUsage = viewModel::getVoiceRecordingUsage,
            onDeleteVoiceRecording = viewModel::deleteVoiceRecording,
            onDismiss = {
                showEditor = false
                taskPrefillTitle = null
                taskPrefillNotes = null
            },
            onSave = { task, subtasks ->
                viewModel.saveTask(task, subtasks) {
                    showEditor = false
                    taskPrefillTitle = null
                    taskPrefillNotes = null
                }
            },
            onDelete = { id ->
                viewModel.deleteTask(id)
                showEditor = false
                taskPrefillTitle = null
                taskPrefillNotes = null
            },
            onCreateCategory = { name, color ->
                viewModel.saveCategory(name, color)
            }
        )
    }

    if (showIdeaEditor) {
        IdeaEditorSheet(
            existingIdea = editingIdea,
            availableFolders = allIdeas.map { it.folderName.ifBlank { "General" } }.distinct().sorted(),
            onDismiss = {
                showIdeaEditor = false
                editingIdea = null
            },
            onSave = { idea ->
                viewModel.saveIdea(idea) {
                    showIdeaEditor = false
                    editingIdea = null
                }
            },
            onDelete = { id ->
                viewModel.deleteIdea(id)
                showIdeaEditor = false
                editingIdea = null
            }
        )
    }

    if (showSavedSheet) {
        val linkedTask = editingSavedItem?.linkedTaskId?.let { linkedId ->
            allTasks.firstOrNull { it.task.id == linkedId }?.task
        }
        SaveAnythingSheet(
            existingItem = editingSavedItem,
            existingLinkedTask = linkedTask,
            incomingShare = incomingShareDraft,
            availableCategories = allSavedItems.map { it.categoryName.ifBlank { "General" } }.distinct().sorted(),
            userSettings = settings,
            onDismiss = {
                showSavedSheet = false
                editingSavedItem = null
                incomingShareDraft = null
            },
            onSave = { item, reminderAtMillis, reminderMode, soundEnabled, vibrationEnabled ->
                viewModel.saveSavedItem(
                    item = item,
                    reminderAtMillis = reminderAtMillis,
                    reminderMode = reminderMode,
                    soundEnabled = soundEnabled,
                    vibrationEnabled = vibrationEnabled
                ) {
                    showSavedSheet = false
                    editingSavedItem = null
                    incomingShareDraft = null
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (reminderAtMillis != null) "Saved with reminder"
                            else "Saved to Save Anything"
                        )
                    }
                }
            },
            onCancelReminder = { item ->
                viewModel.cancelSavedItemReminder(item) {
                    scope.launch {
                        snackbarHostState.showSnackbar("Reminder cancelled")
                    }
                }
            },
            onDelete = { item, deleteLinked ->
                viewModel.deleteSavedItem(item, deleteLinked) {
                    showSavedSheet = false
                    editingSavedItem = null
                    incomingShareDraft = null
                    scope.launch {
                        snackbarHostState.showSnackbar("Deleted saved item")
                    }
                }
            },
            onOpenUrl = ::openExternalUrl
        )
    }

    if (showPersonEditor) {
        PersonEditorSheet(
            existingPerson = editingPerson,
            voiceRecordings = voiceRecordings,
            onSaveVoiceRecording = viewModel::saveVoiceRecording,
            onRenameVoiceRecording = viewModel::renameVoiceRecording,
            onCheckVoiceUsage = viewModel::getVoiceRecordingUsage,
            onDeleteVoiceRecording = viewModel::deleteVoiceRecording,
            onDismiss = { showPersonEditor = false },
            onSave = { person ->
                viewModel.savePerson(person) {
                    showPersonEditor = false
                }
            },
            onDelete = { id ->
                viewModel.deletePerson(id)
                showPersonEditor = false
            }
        )
    }

    if (showEventEditor) {
        EventEditorSheet(
            existingEvent = editingEvent,
            people = allPeople,
            voiceRecordings = voiceRecordings,
            onSaveVoiceRecording = viewModel::saveVoiceRecording,
            onRenameVoiceRecording = viewModel::renameVoiceRecording,
            onCheckVoiceUsage = viewModel::getVoiceRecordingUsage,
            onDeleteVoiceRecording = viewModel::deleteVoiceRecording,
            onDismiss = { showEventEditor = false },
            onSave = { event ->
                viewModel.saveEvent(event) {
                    showEventEditor = false
                }
            },
            onDelete = { id ->
                viewModel.deleteEvent(id)
                showEventEditor = false
            }
        )
    }

    if (showQuickAdd) {
        QuickAddDialog(
            categories = categories,
            voiceRecordings = voiceRecordings,
            onSaveVoiceRecording = viewModel::saveVoiceRecording,
            onRenameVoiceRecording = viewModel::renameVoiceRecording,
            onCheckVoiceUsage = viewModel::getVoiceRecordingUsage,
            onDeleteVoiceRecording = viewModel::deleteVoiceRecording,
            onDismiss = { showQuickAdd = false },
            onSaveTask = { task ->
                viewModel.saveTask(task, emptyList()) {
                    showQuickAdd = false
                }
            },
            onSaveEvent = { event ->
                viewModel.saveEvent(event) {
                    showQuickAdd = false
                }
            },
            onSaveIdea = { idea ->
                viewModel.saveIdea(idea) {
                    showQuickAdd = false
                    scope.launch {
                        snackbarHostState.showSnackbar("Saved to Ideas & Memory")
                    }
                }
            },
            onSaveAnythingClick = {
                showQuickAdd = false
                currentTab = AppTab.LIBRARY
                librarySubTabIndex = 1
                editingSavedItem = null
                incomingShareDraft = null
                showSavedSheet = true
            },
            onSmartImportClick = {
                showQuickAdd = false
                showSmartImport = true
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
