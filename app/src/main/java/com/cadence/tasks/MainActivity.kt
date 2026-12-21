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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cadence.tasks.alarm.NotificationHelper
import com.cadence.tasks.data.local.EventWithPerson
import com.cadence.tasks.data.local.IdeaMemoryEntity
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.SavedItemEntity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.local.TaskWithDetails
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.domain.SaveAnythingParser
import com.cadence.tasks.ui.components.EventEditorSheet
import com.cadence.tasks.ui.components.IdeaEditorSheet
import com.cadence.tasks.ui.components.IncomingShareDraft
import com.cadence.tasks.ui.components.PersonEditorSheet
import com.cadence.tasks.ui.components.QuickAddDialog
import com.cadence.tasks.ui.components.QuickAddMode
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
    MY_DAY("My Day"),
    TASKS("Tasks"),
    REMEMBER("Remember"),
    CALENDAR("Calendar")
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
    val attachmentsByIdeaId by viewModel.attachmentsByIdeaId.collectAsState()
    val filteredIdeas by viewModel.filteredIdeas.collectAsState()
    val ideasFilterState by viewModel.ideasFilterState.collectAsState()

    val allSavedItems by viewModel.allSavedItems.collectAsState()
    val filteredSavedItems by viewModel.filteredSavedItems.collectAsState()
    val savedFilterState by viewModel.savedFilterState.collectAsState()

    var currentTab by remember { mutableStateOf(AppTab.MY_DAY) }
    var rememberSubTabIndex by remember { mutableIntStateOf(0) } // 0 = Ideas, 1 = Saved, 2 = People
    var peopleInitialSubTab by remember { mutableIntStateOf(0) } // 0 = Birthdays/People, 1 = Events
    var peopleSubTabNonce by remember { mutableLongStateOf(0L) }

    var showSettings by remember { mutableStateOf(false) }
    var showProgress by remember { mutableStateOf(false) }
    var showSmartImport by remember { mutableStateOf(false) }
    var smartImportInitialUri by remember { mutableStateOf<Uri?>(null) }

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
            "people" -> {
                showSettings = false
                showProgress = false
                showSmartImport = false
                currentTab = AppTab.REMEMBER
                rememberSubTabIndex = 2
                peopleInitialSubTab = 0
                peopleSubTabNonce = System.nanoTime()
            }
            "calendar" -> {
                showSettings = false
                showProgress = false
                showSmartImport = false
                currentTab = AppTab.CALENDAR
            }
            "progress" -> {
                showSettings = false
                showSmartImport = false
                showProgress = true
            }
            "ideas" -> {
                showSettings = false
                showProgress = false
                showSmartImport = false
                currentTab = AppTab.REMEMBER
                rememberSubTabIndex = 0
            }
            "saved", "save_anything" -> {
                showSettings = false
                showProgress = false
                showSmartImport = false
                currentTab = AppTab.REMEMBER
                rememberSubTabIndex = 1
            }
            "settings" -> {
                showProgress = false
                showSmartImport = false
                showSettings = true
            }
            "tasks" -> {
                showSettings = false
                showProgress = false
                showSmartImport = false
                currentTab = AppTab.TASKS
            }
            "my_day" -> {
                showSettings = false
                showProgress = false
                showSmartImport = false
                currentTab = AppTab.MY_DAY
            }
            "smart_import" -> {
                smartImportInitialUri = null
                showSmartImport = true
            }
        }
        if (launchPayload.openQuickAdd) {
            showQuickAdd = true
        }
        launchPayload.incomingShare?.let { draft ->
            showSettings = false
            showProgress = false
            showSmartImport = false
            currentTab = AppTab.REMEMBER
            rememberSubTabIndex = 1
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
                showSettings = false
                showProgress = false
                showSmartImport = false
                currentTab = AppTab.REMEMBER
                rememberSubTabIndex = 1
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
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            viewModel.exportBackupZip(stream).getOrThrow()
                        } ?: error("Unable to open destination file")
                    }
                }
                result.fold(
                    onSuccess = { summary ->
                        val extras = buildList {
                            if (summary.voiceRecordingsBundled > 0) add("${summary.voiceRecordingsBundled} voice")
                            if (summary.savedMediaBundled > 0) add("${summary.savedMediaBundled} saved media")
                            if (summary.avatarsBundled > 0) add("${summary.avatarsBundled} avatars")
                            if (summary.missingFilesSkipped > 0) add("${summary.missingFilesSkipped} missing skipped")
                        }.joinToString(", ")
                        val extraNote = if (extras.isNotEmpty()) " ($extras)" else ""
                        snackbarHostState.showSnackbar(
                            "Exported ZIP: ${summary.tasksCount} tasks, ${summary.ideasCount} ideas, ${summary.attachmentsBundled} attachments$extraNote"
                        )
                    },
                    onFailure = { err ->
                        snackbarHostState.showSnackbar(
                            "Export failed: ${err.localizedMessage ?: "Unknown error"}"
                        )
                    }
                )
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val restoreResult = viewModel.importBackupUri(uri, pendingRestoreReplace)
                restoreResult.fold(
                    onSuccess = { summary ->
                        val extras = buildList {
                            if (summary.attachmentsRestored > 0) add("${summary.attachmentsRestored} files")
                            if (summary.voiceRecordingsRestored > 0) add("${summary.voiceRecordingsRestored} voice notes")
                            if (summary.savedMediaRestored > 0) add("${summary.savedMediaRestored} saved media")
                            if (summary.avatarsRestored > 0) add("${summary.avatarsRestored} avatars")
                            if (summary.duplicatesSkipped > 0) add("${summary.duplicatesSkipped} duplicates skipped")
                            if (summary.missingFilesCount > 0) add("${summary.missingFilesCount} missing")
                        }.joinToString(", ")
                        val suffix = if (extras.isNotEmpty()) " ($extras)" else ""
                        snackbarHostState.showSnackbar(
                            "Restored ${summary.tasksRestored} tasks, ${summary.ideasRestored} ideas & ${summary.savedItemsRestored} saved items$suffix"
                        )
                    },
                    onFailure = { err ->
                        snackbarHostState.showSnackbar(
                            "Invalid backup file: ${err.localizedMessage ?: "Could not restore"}"
                        )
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
        colorTheme = settings.colorTheme,
        useDynamicColor = settings.useDynamicColor
    ) {
        when {
            showSmartImport -> {
                BackHandler {
                    showSmartImport = false
                    smartImportInitialUri = null
                }
                SmartImportScreen(
                    existingTasks = allTasks,
                    existingEvents = allEvents,
                    existingPeople = allPeople,
                    initialImageUri = smartImportInitialUri,
                    onClose = {
                        showSmartImport = false
                        smartImportInitialUri = null
                    },
                    onConfirmImport = { items, defaultReminder ->
                        viewModel.importSmartItems(items, defaultReminder)
                    }
                )
            }

            showSettings -> {
                BackHandler { showSettings = false }
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        SettingsScreen(
                            settings = settings,
                            categories = categories,
                            voiceRecordings = voiceRecordings,
                            permissionStatus = permissionStatus,
                            onThemeModeChange = viewModel::setThemeMode,
                            onColorThemeChange = viewModel::setColorTheme,
                            onDynamicColorChange = viewModel::setUseDynamicColor,
                            onAutoCleanupEnabledChange = viewModel::setAutoCleanupEnabled,
                            onCompletedCleanupDurationChange = viewModel::setCompletedCleanupDuration,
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
                            onCheckCategoryTaskCount = viewModel::countTasksInCategory,
                            onDeleteCategorySafe = viewModel::deleteCategorySafe,
                            onExportBackup = {
                                val dateStamp = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                                exportBackupLauncher.launch("tymora-backup-$dateStamp.zip")
                            },
                            onImportBackup = { replace ->
                                pendingRestoreReplace = replace
                                importBackupLauncher.launch(
                                    arrayOf("application/zip", "application/json", "text/plain", "*/*")
                                )
                            },
                            onOpenSmartImport = {
                                smartImportInitialUri = null
                                showSmartImport = true
                            },
                            onBackClick = { showSettings = false }
                        )
                    }
                }
            }

            showProgress -> {
                BackHandler { showProgress = false }
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = { Text("Progress", fontWeight = FontWeight.Bold) },
                            navigationIcon = {
                                IconButton(onClick = { showProgress = false }) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back"
                                    )
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        ProgressScreen(
                            tasks = allTasks,
                            history = history,
                            onDeleteHistoryEntry = viewModel::deleteHistoryEntry,
                            onClearHistory = viewModel::clearHistory
                        )
                    }
                }
            }

            else -> {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    floatingActionButton = {
                        FloatingActionButton(
                            onClick = {
                                when (currentTab) {
                                    AppTab.REMEMBER -> {
                                        when (rememberSubTabIndex) {
                                            0 -> {
                                                editingIdea = null
                                                showIdeaEditor = true
                                            }
                                            1 -> {
                                                editingSavedItem = null
                                                incomingShareDraft = null
                                                showSavedSheet = true
                                            }
                                            else -> showQuickAdd = true
                                        }
                                    }
                                    else -> showQuickAdd = true
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add")
                        }
                    },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = currentTab == AppTab.MY_DAY,
                                onClick = { currentTab = AppTab.MY_DAY },
                                icon = { Icon(Icons.Rounded.WbSunny, contentDescription = null) },
                                label = { Text("My Day", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                            NavigationBarItem(
                                selected = currentTab == AppTab.TASKS,
                                onClick = { currentTab = AppTab.TASKS },
                                icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
                                label = { Text("Tasks", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                            NavigationBarItem(
                                selected = currentTab == AppTab.REMEMBER,
                                onClick = { currentTab = AppTab.REMEMBER },
                                icon = { Icon(Icons.Rounded.Bookmarks, contentDescription = null) },
                                label = { Text("Remember", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                            NavigationBarItem(
                                selected = currentTab == AppTab.CALENDAR,
                                onClick = { currentTab = AppTab.CALENDAR },
                                icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                                label = { Text("Calendar", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (currentTab) {
                            AppTab.MY_DAY -> MyDayScreen(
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
                                onSmartImportClick = {
                                    smartImportInitialUri = null
                                    showSmartImport = true
                                },
                                onSettingsClick = { showSettings = true }
                            )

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
                                onSmartImportClick = {
                                    smartImportInitialUri = null
                                    showSmartImport = true
                                },
                                onProgressClick = { showProgress = true }
                            )

                            AppTab.REMEMBER -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    RememberSegmentedBar(
                                        selectedIndex = rememberSubTabIndex,
                                        onSelect = { rememberSubTabIndex = it },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp)
                                    )

                                    when (rememberSubTabIndex) {
                                        0 -> IdeasMemoryScreen(
                                            ideas = filteredIdeas,
                                            allIdeas = allIdeas,
                                            attachmentsByIdeaId = attachmentsByIdeaId,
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
                                            onRemoveAttachment = { attachment ->
                                                viewModel.removeIdeaAttachment(attachment) {
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar("Removed attachment")
                                                    }
                                                }
                                            },
                                            onReplaceAttachment = { oldAtt, newAtt ->
                                                viewModel.replaceIdeaAttachment(oldAtt, newAtt) {
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar("Attachment replaced")
                                                    }
                                                }
                                            },
                                            onScanAttachmentOcr = { uri ->
                                                smartImportInitialUri = uri
                                                showSmartImport = true
                                            },
                                            onAttachmentStatus = { msg ->
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(msg)
                                                }
                                            },
                                            onCopyToSaveAnything = { idea ->
                                                viewModel.copyIdeaToSavedItem(idea, removeFromIdeas = false) {
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar("Copied to Saved Items")
                                                    }
                                                }
                                            },
                                            onMoveToSaveAnything = { idea ->
                                                viewModel.copyIdeaToSavedItem(idea, removeFromIdeas = true) {
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar("Moved to Saved Items")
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

                                        1 -> SaveAnythingScreen(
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
                                                    reminderMode = ReminderMode.NONE,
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
                                                        snackbarHostState.showSnackbar("Removed from Saved Items")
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

                                        else -> PeopleEventsScreen(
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
                                            onSmartImportClick = {
                                                smartImportInitialUri = null
                                                showSmartImport = true
                                            },
                                            initialSubTab = peopleInitialSubTab,
                                            subTabNonce = peopleSubTabNonce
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
                                },
                                onManageEventsClick = {
                                    currentTab = AppTab.REMEMBER
                                    rememberSubTabIndex = 2
                                    peopleInitialSubTab = 1
                                    peopleSubTabNonce = System.nanoTime()
                                }
                            )
                        }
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
            existingAttachments = editingIdea?.id?.let { attachmentsByIdeaId[it] }.orEmpty(),
            availableFolders = allIdeas.map { it.folderName.ifBlank { "General" } }.distinct().sorted(),
            onDismiss = {
                showIdeaEditor = false
                editingIdea = null
            },
            onSave = { idea, pendingAttachments, removedAttachmentIds ->
                viewModel.saveIdeaWithAttachments(
                    idea = idea,
                    pendingAttachments = pendingAttachments,
                    removedAttachmentIds = removedAttachmentIds
                ) {
                    showIdeaEditor = false
                    editingIdea = null
                }
            },
            onDelete = { id ->
                viewModel.deleteIdea(id)
                showIdeaEditor = false
                editingIdea = null
            },
            onScanAttachmentOcr = { uri ->
                showIdeaEditor = false
                editingIdea = null
                smartImportInitialUri = uri
                showSmartImport = true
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
                            else "Saved to Saved Items"
                        )
                    }
                }
            },
            onSaveAsIdea = { title, content, tagsCsv, categoryName ->
                viewModel.saveIdea(
                    IdeaMemoryEntity(
                        title = title,
                        content = content,
                        folderName = categoryName.ifBlank { "General" },
                        tagsCsv = tagsCsv
                    )
                ) {
                    showSavedSheet = false
                    editingSavedItem = null
                    incomingShareDraft = null
                    currentTab = AppTab.REMEMBER
                    rememberSubTabIndex = 0
                    scope.launch {
                        snackbarHostState.showSnackbar("Saved to Ideas & Memory")
                    }
                }
            },
            onSaveAsTask = { title, notes, dueAtMillis, reminderMode, soundEnabled, vibrationEnabled ->
                viewModel.saveTask(
                    TaskEntity(
                        title = title,
                        notes = notes,
                        dueAtMillis = dueAtMillis,
                        reminderMode = reminderMode,
                        soundEnabled = soundEnabled,
                        vibrationEnabled = vibrationEnabled
                    ),
                    emptyList()
                ) {
                    showSavedSheet = false
                    editingSavedItem = null
                    incomingShareDraft = null
                    currentTab = AppTab.TASKS
                    scope.launch {
                        snackbarHostState.showSnackbar("Saved to Tasks")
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
            onAddBirthdayClick = {
                showQuickAdd = false
                editingPerson = null
                showPersonEditor = true
            },
            onSaveAnythingClick = {
                showQuickAdd = false
                currentTab = AppTab.REMEMBER
                rememberSubTabIndex = 1
                editingSavedItem = null
                incomingShareDraft = null
                showSavedSheet = true
            },
            onSmartImportClick = {
                showQuickAdd = false
                smartImportInitialUri = null
                showSmartImport = true
            },
            onOpenFullEditor = { mode ->
                showQuickAdd = false
                when (mode) {
                    QuickAddMode.TASK, QuickAddMode.REMINDER -> {
                        editingTask = null
                        editorInitialDate = LocalDate.now()
                        taskPrefillTitle = null
                        taskPrefillNotes = null
                        showEditor = true
                    }
                    QuickAddMode.EVENT -> {
                        editingEvent = null
                        showEventEditor = true
                    }
                    QuickAddMode.IDEA -> {
                        editingIdea = null
                        showIdeaEditor = true
                    }
                }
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

@Composable
private fun RememberSegmentedBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val labels = listOf("Ideas", "Saved", "People")
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            labels.forEachIndexed { index, label ->
                val isSelected = selectedIndex == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.surface
                            else androidx.compose.ui.graphics.Color.Transparent
                        )
                        .clickable { onSelect(index) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
