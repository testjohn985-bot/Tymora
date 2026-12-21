package com.cadence.tasks.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.core.content.FileProvider
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.tasks.data.local.EventWithPerson
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.TaskWithDetails
import com.cadence.tasks.data.model.EventType
import com.cadence.tasks.data.model.Priority
import com.cadence.tasks.importfeature.CustomReminderUnit
import com.cadence.tasks.importfeature.DuplicateResolution
import com.cadence.tasks.importfeature.SmartImportCandidate
import com.cadence.tasks.importfeature.SmartImportDestination
import com.cadence.tasks.importfeature.SmartImportDuplicateDetector
import com.cadence.tasks.importfeature.SmartImportItemCategory
import com.cadence.tasks.importfeature.SmartImportOcr
import com.cadence.tasks.importfeature.SmartImportParser
import com.cadence.tasks.importfeature.SmartImportReminderConfig
import com.cadence.tasks.importfeature.SmartImportReminderTiming
import com.cadence.tasks.importfeature.SmartImportSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.max

private enum class SmartImportStep {
    SELECT_IMAGES,
    REVIEW_AND_CONFIGURE,
    COMPLETED
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SmartImportScreen(
    existingTasks: List<TaskWithDetails>,
    existingEvents: List<EventWithPerson>,
    existingPeople: List<PersonEntity>,
    initialImageUri: Uri? = null,
    onClose: () -> Unit,
    onConfirmImport: suspend (List<SmartImportCandidate>, SmartImportReminderConfig) -> SmartImportSummary
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentStep by remember { mutableStateOf(SmartImportStep.SELECT_IMAGES) }
    val selectedUris = remember { mutableStateListOf<Uri>() }
    var destination by remember { mutableStateOf(SmartImportDestination.AUTO_DETECT) }
    var defaultReminder by remember { mutableStateOf(SmartImportReminderConfig()) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(initialImageUri) {
        if (initialImageUri != null && !selectedUris.contains(initialImageUri)) {
            selectedUris.add(initialImageUri)
            currentStep = SmartImportStep.SELECT_IMAGES
        }
    }

    var isScanning by remember { mutableStateOf(false) }
    var scanProgressText by remember { mutableStateOf("") }
    var scanError by remember { mutableStateOf<String?>(null) }
    var rawOcrText by remember { mutableStateOf("") }
    var showRawOcrText by remember { mutableStateOf(false) }

    var candidates by remember { mutableStateOf<List<SmartImportCandidate>>(emptyList()) }
    var isSaving by remember { mutableStateOf(false) }
    var importSummary by remember { mutableStateOf<SmartImportSummary?>(null) }

    // Dialog states
    var datePickerItemId by remember { mutableStateOf<String?>(null) }
    var timePickerItemId by remember { mutableStateOf<String?>(null) }
    var customReminderTargetItemId by remember { mutableStateOf<String?>(null) }
    var showCustomDefaultReminderDialog by remember { mutableStateOf(false) }
    var perItemReminderDialogItemId by remember { mutableStateOf<String?>(null) }

    fun recheckDuplicates(list: List<SmartImportCandidate>): List<SmartImportCandidate> {
        return SmartImportDuplicateDetector.annotateDuplicates(
            candidates = list,
            existingTasks = existingTasks,
            existingEvents = existingEvents,
            existingPeople = existingPeople
        )
    }

    fun applyDestinationMode(newDest: SmartImportDestination, list: List<SmartImportCandidate>): List<SmartImportCandidate> {
        val mapped = list.map { item ->
            val targetCat = when (newDest) {
                SmartImportDestination.AUTO_DETECT -> item.suggestedCategory
                SmartImportDestination.REMINDER -> SmartImportItemCategory.REMINDER
                SmartImportDestination.TASK -> SmartImportItemCategory.TASK
                SmartImportDestination.EVENT -> SmartImportItemCategory.EVENT
                SmartImportDestination.BIRTHDAY -> SmartImportItemCategory.BIRTHDAY
                SmartImportDestination.PERSON -> SmartImportItemCategory.PERSON
                SmartImportDestination.IDEA -> SmartImportItemCategory.IDEA
                SmartImportDestination.SAVED_ITEM -> SmartImportItemCategory.SAVED_ITEM
            }
            item.copy(selectedCategory = targetCat)
        }
        return recheckDuplicates(mapped)
    }

    fun addSelectedUris(uris: List<Uri>) {
        uris.forEach { uri ->
            if (!selectedUris.contains(uri)) {
                selectedUris.add(uri)
            }
        }
        scanError = null
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) addSelectedUris(uris)
    }

    val documentImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) addSelectedUris(uris)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            addSelectedUris(listOf(uri))
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val dir = File(context.cacheDir, "smart_import_camera").apply { mkdirs() }
            val photoFile = File(dir, "scan_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure { err ->
            scanError = "Camera unavailable: ${err.localizedMessage ?: "No camera app found"}"
        }
    }

    fun startScan() {
        if (selectedUris.isEmpty() || isScanning) return
        isScanning = true
        scanError = null
        scanProgressText = "Preparing on-device OCR..."

        scope.launch {
            val result = runCatching {
                val ocrResults = SmartImportOcr.recognizeImages(
                    context = context,
                    uris = selectedUris.toList(),
                    onProgress = { done, total ->
                        scanProgressText = "Scanning image $done of $total..."
                    }
                )
                val allLines = ocrResults.flatMap { it.reconstructedLines }
                val combinedRaw = ocrResults.mapIndexed { idx, res ->
                    if (ocrResults.size > 1) "--- Image ${idx + 1} ---\n${res.rawText}" else res.rawText
                }.joinToString("\n\n").trim()

                val parsed = withContext(Dispatchers.Default) {
                    SmartImportParser.parseLines(allLines)
                }
                Pair(combinedRaw, parsed)
            }

            result.fold(
                onSuccess = { (combinedRaw, parsed) ->
                    rawOcrText = combinedRaw
                    if (parsed.isEmpty()) {
                        scanError = "No readable dates, tasks, events, or names were found in the selected files. Try cropping closer or choosing a clearer image or PDF."
                    } else {
                        candidates = applyDestinationMode(destination, parsed)
                        currentStep = SmartImportStep.REVIEW_AND_CONFIGURE
                    }
                },
                onFailure = { err ->
                    scanError = "Unable to scan file: ${err.localizedMessage ?: "Unsupported or unreadable image/PDF"}"
                }
            )
            isScanning = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Smart Import", fontWeight = FontWeight.Bold)
                        Text(
                            text = when (currentStep) {
                                SmartImportStep.SELECT_IMAGES -> "Step 1 · Select Images, Camera or PDF"
                                SmartImportStep.REVIEW_AND_CONFIGURE -> "Step 2 · Review & Configure"
                                SmartImportStep.COMPLETED -> "Import Complete"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (currentStep == SmartImportStep.REVIEW_AND_CONFIGURE && !isSaving) {
                                currentStep = SmartImportStep.SELECT_IMAGES
                            } else {
                                onClose()
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (currentStep == SmartImportStep.REVIEW_AND_CONFIGURE) {
                                Icons.AutoMirrored.Rounded.ArrowBack
                            } else {
                                Icons.Rounded.Close
                            },
                            contentDescription = "Close Smart Import"
                        )
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        when (currentStep) {
            SmartImportStep.SELECT_IMAGES -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DocumentScanner,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Universal Image-to-Tymora Import",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Scan screenshots, schedules, exam timetables, birthday lists, to-do notes, notices, or contact lists. ML Kit OCR runs 100% on your phone with zero cloud uploads.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    item {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "1. Select Images, Camera, or PDF",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        enabled = !isScanning,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                                    ) {
                                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Gallery", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }

                                    OutlinedButton(
                                        onClick = ::launchCameraCapture,
                                        enabled = !isScanning,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                                    ) {
                                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Camera", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            documentImagePickerLauncher.launch(arrayOf("application/pdf", "image/*"))
                                        },
                                        enabled = !isScanning,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                                    ) {
                                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("PDF/File", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                if (selectedUris.isNotEmpty()) {
                                    Text(
                                        text = "${selectedUris.size} file(s) ready to scan",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        items(selectedUris, key = { it.toString() }) { uri ->
                                            ImagePreviewThumbnail(
                                                uri = uri,
                                                enabled = !isScanning,
                                                onRemove = { selectedUris.remove(uri) }
                                            )
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                            .clickable {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                            .padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.PhotoLibrary,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(32.dp)
                                            )
                                            Text(
                                                text = "Tap to choose one or more images",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = "Supports PNG, JPG, WEBP images, camera scans & PDFs",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "2. Where should items be imported?",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = destination.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SmartImportDestination.entries.forEach { dest ->
                                        FilterChip(
                                            selected = destination == dest,
                                            onClick = { destination = dest },
                                            label = { Text(dest.label) },
                                            leadingIcon = if (dest == SmartImportDestination.AUTO_DETECT) {
                                                { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                            } else null
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (scanError != null) {
                        item {
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = scanError ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = ::startScan,
                            enabled = selectedUris.isNotEmpty() && !isScanning,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(scanProgressText)
                            } else {
                                Icon(Icons.Rounded.DocumentScanner, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Scan & Extract Information", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            SmartImportStep.REVIEW_AND_CONFIGURE -> {
                val readyCount = candidates.count { it.willBeImported }
                val duplicateCount = candidates.count { it.possibleDuplicateReason != null }
                val reviewCount = candidates.count { it.needsReview && it.isSelected }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Destination Switcher
                        item {
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Import Destination",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        SmartImportDestination.entries.forEach { dest ->
                                            FilterChip(
                                                selected = destination == dest,
                                                onClick = {
                                                    destination = dest
                                                    candidates = applyDestinationMode(dest, candidates)
                                                },
                                                label = { Text(dest.label) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Default Reminder Timing Card
                        item {
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Notifications,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Default Reminder Timing",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (candidates.any { it.reminderConfig != null }) {
                                            TextButton(
                                                onClick = {
                                                    candidates = candidates.map { it.copy(reminderConfig = null) }
                                                }
                                            ) {
                                                Text("Apply to All")
                                            }
                                        }
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        SmartImportReminderTiming.entries.forEach { timing ->
                                            FilterChip(
                                                selected = defaultReminder.timing == timing,
                                                onClick = {
                                                    if (timing == SmartImportReminderTiming.CUSTOM) {
                                                        showCustomDefaultReminderDialog = true
                                                    } else {
                                                        defaultReminder = defaultReminder.copy(timing = timing)
                                                    }
                                                },
                                                label = {
                                                    Text(
                                                        if (timing == SmartImportReminderTiming.CUSTOM && defaultReminder.timing == SmartImportReminderTiming.CUSTOM) {
                                                            defaultReminder.describe()
                                                        } else {
                                                            timing.label
                                                        }
                                                    )
                                                }
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Applies to all items unless customized individually below. Advance task timing schedules a reminder before the deadline.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Summary, Duplicate Controls & Manual Add
                        item {
                            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "$readyCount of ${candidates.size} items ready",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            val meta = buildList {
                                                if (reviewCount > 0) add("$reviewCount need review")
                                                if (duplicateCount > 0) add("$duplicateCount possible duplicate(s)")
                                            }.joinToString(" · ")
                                            if (meta.isNotEmpty()) {
                                                Text(
                                                    text = meta,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.tertiary
                                                )
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val defaultCat = when (destination) {
                                                    SmartImportDestination.REMINDER -> SmartImportItemCategory.REMINDER
                                                    SmartImportDestination.TASK -> SmartImportItemCategory.TASK
                                                    SmartImportDestination.EVENT -> SmartImportItemCategory.EVENT
                                                    SmartImportDestination.BIRTHDAY -> SmartImportItemCategory.BIRTHDAY
                                                    SmartImportDestination.PERSON -> SmartImportItemCategory.PERSON
                                                    SmartImportDestination.IDEA -> SmartImportItemCategory.IDEA
                                                    SmartImportDestination.SAVED_ITEM -> SmartImportItemCategory.SAVED_ITEM
                                                    SmartImportDestination.AUTO_DETECT -> SmartImportItemCategory.TASK
                                                }
                                                val newItem = SmartImportCandidate(
                                                    title = "",
                                                    suggestedCategory = defaultCat,
                                                    selectedCategory = defaultCat,
                                                    date = LocalDate.now(),
                                                    needsReview = false
                                                )
                                                candidates = listOf(newItem) + candidates
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Add Item")
                                        }
                                    }

                                    if (duplicateCount > 0) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TextButton(
                                                onClick = {
                                                    candidates = candidates.map {
                                                        if (it.possibleDuplicateReason != null) {
                                                            it.copy(duplicateResolution = DuplicateResolution.SKIP)
                                                        } else it
                                                    }
                                                }
                                            ) {
                                                Text("Skip All Duplicates")
                                            }
                                            TextButton(
                                                onClick = {
                                                    candidates = candidates.map {
                                                        if (it.possibleDuplicateReason != null) {
                                                            it.copy(duplicateResolution = DuplicateResolution.IMPORT_ANYWAY)
                                                        } else it
                                                    }
                                                }
                                            ) {
                                                Text("Import Duplicates Anyway")
                                            }
                                        }
                                    }

                                    if (rawOcrText.isNotBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { showRawOcrText = !showRawOcrText },
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Scanned OCR Text",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Icon(
                                                imageVector = if (showRawOcrText) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        AnimatedVisibility(visible = showRawOcrText) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 6.dp)
                                            ) {
                                                Text(
                                                    text = rawOcrText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.padding(10.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Editable Candidate Cards
                        items(candidates, key = { it.id }) { item ->
                            SmartImportCandidateCard(
                                item = item,
                                defaultReminder = defaultReminder,
                                onUpdate = { updated ->
                                    val reannotated = SmartImportDuplicateDetector.findDuplicateReason(
                                        item = updated,
                                        existingTasks = existingTasks,
                                        existingEvents = existingEvents,
                                        existingPeople = existingPeople
                                    )
                                    val finalItem = updated.copy(
                                        possibleDuplicateReason = reannotated,
                                        duplicateResolution = if (reannotated == null) {
                                            DuplicateResolution.SKIP
                                        } else if (updated.possibleDuplicateReason == null && reannotated != null) {
                                            DuplicateResolution.SKIP
                                        } else {
                                            updated.duplicateResolution
                                        }
                                    )
                                    candidates = candidates.map { if (it.id == item.id) finalItem else it }
                                },
                                onRemove = {
                                    candidates = candidates.filterNot { it.id == item.id }
                                },
                                onPickDate = { datePickerItemId = item.id },
                                onPickTime = { timePickerItemId = item.id },
                                onPickReminder = { perItemReminderDialogItemId = item.id }
                            )
                        }
                    }

                    // Bottom Confirm Bar
                    Surface(
                        tonalElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { currentStep = SmartImportStep.SELECT_IMAGES },
                                enabled = !isSaving,
                                modifier = Modifier.weight(0.9f)
                            ) {
                                Text("Back")
                            }
                            Button(
                                onClick = {
                                    if (isSaving || readyCount == 0) return@Button
                                    isSaving = true
                                    scope.launch {
                                        val summary = onConfirmImport(candidates, defaultReminder)
                                        importSummary = summary
                                        isSaving = false
                                        currentStep = SmartImportStep.COMPLETED
                                    }
                                },
                                enabled = readyCount > 0 && !isSaving,
                                modifier = Modifier.weight(1.4f)
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Importing...")
                                } else {
                                    Text("Confirm Import ($readyCount)", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            SmartImportStep.COMPLETED -> {
                val summary = importSummary ?: SmartImportSummary()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(68.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Imported ${summary.totalSaved} Item(s)",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(10.dp))

                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (summary.remindersSaved > 0) Text("• ${summary.remindersSaved} Reminder(s) scheduled")
                            if (summary.tasksSaved > 0) Text("• ${summary.tasksSaved} Task(s) added to To-Do")
                            if (summary.eventsSaved > 0) Text("• ${summary.eventsSaved} Event(s) added")
                            if (summary.birthdaysSaved > 0) Text("• ${summary.birthdaysSaved} Birthday(s) added")
                            if (summary.peopleSaved > 0) Text("• ${summary.peopleSaved} Person profile(s) added")
                            if (summary.ideasSaved > 0) Text("• ${summary.ideasSaved} Idea(s) saved to Ideas & Memory")
                            if (summary.savedItemsSaved > 0) Text("• ${summary.savedItemsSaved} Saved Item(s) added")
                            if (summary.skippedDuplicates > 0) {
                                Text(
                                    text = "• ${summary.skippedDuplicates} duplicate(s) skipped",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                selectedUris.clear()
                                candidates = emptyList()
                                rawOcrText = ""
                                importSummary = null
                                currentStep = SmartImportStep.SELECT_IMAGES
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Import More")
                        }
                        Button(
                            onClick = onClose,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Done")
                        }
                    }
                }
            }
        }
    }

    // Date Picker Dialog
    datePickerItemId?.let { targetId ->
        val item = candidates.firstOrNull { it.id == targetId }
        val initialMillis = (item?.date ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { datePickerItemId = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedMillis = pickerState.selectedDateMillis
                        if (pickedMillis != null && item != null) {
                            val pickedDate = Instant.ofEpochMilli(pickedMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            val updated = item.copy(
                                date = pickedDate,
                                needsReview = false,
                                reviewReasons = item.reviewReasons.filterNot {
                                    it.contains("date", ignoreCase = true) || it.contains("day/month", ignoreCase = true) || it.contains("Year", ignoreCase = true) || it.contains("weekday", ignoreCase = true)
                                }
                            )
                            val dup = SmartImportDuplicateDetector.findDuplicateReason(updated, existingTasks, existingEvents, existingPeople)
                            candidates = candidates.map {
                                if (it.id == targetId) updated.copy(possibleDuplicateReason = dup) else it
                            }
                        }
                        datePickerItemId = null
                    }
                ) { Text("Set Date") }
            },
            dismissButton = {
                TextButton(onClick = { datePickerItemId = null }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    // Time Picker Dialog
    timePickerItemId?.let { targetId ->
        val item = candidates.firstOrNull { it.id == targetId }
        val initialTime = item?.time ?: LocalTime.of(9, 0)
        val is24Hour = android.text.format.DateFormat.is24HourFormat(androidx.compose.ui.platform.LocalContext.current)
        val timeState = rememberTimePickerState(
            initialHour = initialTime.hour,
            initialMinute = initialTime.minute,
            is24Hour = is24Hour
        )
        AlertDialog(
            onDismissRequest = { timePickerItemId = null },
            title = { Text("Select Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                Button(
                    onClick = {
                        if (item != null) {
                            val updated = item.copy(
                                time = LocalTime.of(timeState.hour, timeState.minute),
                                reviewReasons = item.reviewReasons.filterNot { it.contains("Time", ignoreCase = true) }
                            )
                            candidates = candidates.map {
                                if (it.id == targetId) updated.copy(needsReview = updated.reviewReasons.isNotEmpty()) else it
                            }
                        }
                        timePickerItemId = null
                    }
                ) { Text("Set Time") }
            },
            dismissButton = {
                TextButton(onClick = { timePickerItemId = null }) { Text("Cancel") }
            }
        )
    }

    // Per-Item Reminder Selector Dialog
    perItemReminderDialogItemId?.let { targetId ->
        val item = candidates.firstOrNull { it.id == targetId }
        if (item != null) {
            AlertDialog(
                onDismissRequest = { perItemReminderDialogItemId = null },
                title = { Text("Reminder for \"${item.title.ifBlank { "Item" }}\"") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = item.reminderConfig == null,
                            onClick = {
                                candidates = candidates.map {
                                    if (it.id == targetId) it.copy(reminderConfig = null) else it
                                }
                                perItemReminderDialogItemId = null
                            },
                            label = { Text("Use Default (${defaultReminder.describe()})") }
                        )
                        SmartImportReminderTiming.entries.forEach { timing ->
                            val selected = item.reminderConfig?.timing == timing
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (timing == SmartImportReminderTiming.CUSTOM) {
                                        perItemReminderDialogItemId = null
                                        customReminderTargetItemId = targetId
                                    } else {
                                        val cfg = (item.reminderConfig ?: defaultReminder).copy(timing = timing)
                                        candidates = candidates.map {
                                            if (it.id == targetId) it.copy(reminderConfig = cfg) else it
                                        }
                                        perItemReminderDialogItemId = null
                                    }
                                },
                                label = { Text(timing.label) }
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { perItemReminderDialogItemId = null }) { Text("Close") }
                }
            )
        }
    }

    // Custom Default Reminder Dialog
    if (showCustomDefaultReminderDialog) {
        CustomReminderTimingDialog(
            initialConfig = defaultReminder,
            onDismiss = { showCustomDefaultReminderDialog = false },
            onConfirm = { newConfig ->
                defaultReminder = newConfig
                showCustomDefaultReminderDialog = false
            }
        )
    }

    // Custom Per-Item Reminder Dialog
    customReminderTargetItemId?.let { targetId ->
        val item = candidates.firstOrNull { it.id == targetId }
        CustomReminderTimingDialog(
            initialConfig = item?.reminderConfig ?: defaultReminder,
            onDismiss = { customReminderTargetItemId = null },
            onConfirm = { newConfig ->
                candidates = candidates.map {
                    if (it.id == targetId) it.copy(reminderConfig = newConfig) else it
                }
                customReminderTargetItemId = null
            }
        )
    }
}

@Composable
private fun ImagePreviewThumbnail(
    uri: Uri,
    enabled: Boolean,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val isPdf = remember(uri) { SmartImportOcr.isPdfUri(context, uri) }
    var bitmap by remember(uri, isPdf) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(uri, isPdf) {
        if (isPdf) return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                val sample = max(1, max(bounds.outWidth, bounds.outHeight) / 300)
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .size(92.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
    ) {
        val bmp = bitmap
        if (isPdf) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Rounded.PictureAsPdf,
                    contentDescription = "PDF document",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "PDF",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Selected image preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
            }
        }
        if (enabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Remove image",
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartImportCandidateCard(
    item: SmartImportCandidate,
    defaultReminder: SmartImportReminderConfig,
    onUpdate: (SmartImportCandidate) -> Unit,
    onRemove: () -> Unit,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit,
    onPickReminder: () -> Unit
) {
    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d, yyyy") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a") }
    val effectiveReminder = item.reminderConfig ?: defaultReminder

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (item.willBeImported) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar: include checkbox, suggested badge, remove button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = item.isSelected,
                    onCheckedChange = { checked -> onUpdate(item.copy(isSelected = checked)) }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = when (item.selectedCategory) {
                                SmartImportItemCategory.REMINDER -> Icons.Rounded.Notifications
                                SmartImportItemCategory.TASK -> Icons.Rounded.CheckCircle
                                SmartImportItemCategory.EVENT -> Icons.Rounded.Event
                                SmartImportItemCategory.BIRTHDAY -> Icons.Rounded.Cake
                                SmartImportItemCategory.PERSON -> Icons.Rounded.Person
                                SmartImportItemCategory.IDEA -> Icons.Rounded.Lightbulb
                                SmartImportItemCategory.SAVED_ITEM -> Icons.Rounded.Bookmarks
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = item.selectedCategory.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (item.selectedCategory == item.suggestedCategory) {
                            Text(
                                text = "• Suggested",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (item.needsReview && item.reviewReasons.isNotEmpty()) {
                        Text(
                            text = "Review: ${item.reviewReasons.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Remove item",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Duplicate Warning Banner
            if (item.possibleDuplicateReason != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = item.possibleDuplicateReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        TextButton(
                            onClick = {
                                val nextRes = if (item.duplicateResolution == DuplicateResolution.SKIP) {
                                    DuplicateResolution.IMPORT_ANYWAY
                                } else {
                                    DuplicateResolution.SKIP
                                }
                                onUpdate(item.copy(duplicateResolution = nextRes))
                            }
                        ) {
                            Text(
                                if (item.duplicateResolution == DuplicateResolution.SKIP) "Import Anyway"
                                else "Skip"
                            )
                        }
                    }
                }
            }

            // Editable Title / Name
            OutlinedTextField(
                value = item.title,
                onValueChange = { onUpdate(item.copy(title = it)) },
                label = {
                    Text(
                        if (item.selectedCategory == SmartImportItemCategory.BIRTHDAY ||
                            item.selectedCategory == SmartImportItemCategory.PERSON
                        ) "Name *" else "Title *"
                    )
                },
                isError = item.title.isBlank(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Editable Description / Notes
            OutlinedTextField(
                value = item.description,
                onValueChange = { onUpdate(item.copy(description = it)) },
                label = { Text("Description / Notes") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            // Per-item Category Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SmartImportItemCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = item.selectedCategory == cat,
                        onClick = { onUpdate(item.copy(selectedCategory = cat)) },
                        label = { Text(cat.label) }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Date, Time & Reminder Controls
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = item.date != null,
                    onClick = onPickDate,
                    leadingIcon = { Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = {
                        Text(item.date?.format(dateFormatter) ?: "Add Date")
                    },
                    trailingIcon = if (item.date != null) {
                        {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Clear date",
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { onUpdate(item.copy(date = null)) }
                            )
                        }
                    } else null
                )

                if (item.selectedCategory != SmartImportItemCategory.PERSON) {
                    FilterChip(
                        selected = item.time != null,
                        onClick = onPickTime,
                        leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = {
                            Text(item.time?.format(timeFormatter) ?: "Add Time")
                        },
                        trailingIcon = if (item.time != null) {
                            {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear time",
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onUpdate(item.copy(time = null)) }
                                )
                            }
                        } else null
                    )
                }

                FilterChip(
                    selected = effectiveReminder.timing != SmartImportReminderTiming.NONE,
                    onClick = onPickReminder,
                    leadingIcon = { Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = {
                        Text(
                            if (item.reminderConfig == null) "Reminder: ${defaultReminder.timing.shortLabel}"
                            else "Reminder: ${effectiveReminder.describe()}"
                        )
                    }
                )
            }

            // Category-specific extra controls
            when (item.selectedCategory) {
                SmartImportItemCategory.TASK -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(Priority.LOW, Priority.MEDIUM, Priority.HIGH).forEach { prio ->
                                FilterChip(
                                    selected = item.priority == prio,
                                    onClick = { onUpdate(item.copy(priority = prio)) },
                                    label = { Text(prio.label) }
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Done", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.width(4.dp))
                            Switch(
                                checked = item.isCompleted,
                                onCheckedChange = { onUpdate(item.copy(isCompleted = it)) }
                            )
                        }
                    }
                }
                SmartImportItemCategory.EVENT -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EventType.entries.forEach { evtType ->
                            FilterChip(
                                selected = item.eventType == evtType,
                                onClick = { onUpdate(item.copy(eventType = evtType)) },
                                label = { Text(evtType.label) }
                            )
                        }
                    }
                }
                SmartImportItemCategory.BIRTHDAY,
                SmartImportItemCategory.PERSON -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Friend", "Family", "Colleague", "Partner").forEach { rel ->
                            FilterChip(
                                selected = item.relationship.equals(rel, ignoreCase = true),
                                onClick = { onUpdate(item.copy(relationship = rel)) },
                                label = { Text(rel) }
                            )
                        }
                    }
                }
                SmartImportItemCategory.REMINDER,
                SmartImportItemCategory.IDEA,
                SmartImportItemCategory.SAVED_ITEM -> Unit
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomReminderTimingDialog(
    initialConfig: SmartImportReminderConfig,
    onDismiss: () -> Unit,
    onConfirm: (SmartImportReminderConfig) -> Unit
) {
    var amountText by remember { mutableStateOf(initialConfig.customAmount.toString()) }
    var unit by remember { mutableStateOf(initialConfig.customUnit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Reminder Timing") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input -> amountText = input.filter(Char::isDigit).take(3) },
                    label = { Text("Amount") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomReminderUnit.entries.forEach { u ->
                        FilterChip(
                            selected = unit == u,
                            onClick = { unit = u },
                            label = { Text(u.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = (amountText.toIntOrNull() ?: 30).coerceIn(1, 365)
                    onConfirm(
                        SmartImportReminderConfig(
                            timing = SmartImportReminderTiming.CUSTOM,
                            customAmount = amount,
                            customUnit = unit
                        )
                    )
                }
            ) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
