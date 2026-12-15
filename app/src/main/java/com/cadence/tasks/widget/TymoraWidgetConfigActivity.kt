package com.cadence.tasks.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cadence.tasks.data.model.WidgetContentMode
import com.cadence.tasks.data.model.WidgetLayoutDensity
import com.cadence.tasks.data.model.WidgetThemeMode
import com.cadence.tasks.data.model.WidgetTimeScope
import com.cadence.tasks.ui.theme.CadenceTheme
import kotlinx.coroutines.launch

class TymoraWidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(
                Activity.RESULT_CANCELED,
                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            )
        }

        val isSpecificWidget = appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
        val initialConfig = if (isSpecificWidget) {
            WidgetPreferences.getConfig(this, appWidgetId)
        } else {
            WidgetPreferences.getDefaultConfig(this)
        }

        val activeWidgetIds = readAllPlacedWidgetIds()

        setContent {
            CadenceTheme {
                WidgetConfigScreen(
                    isSpecificWidget = isSpecificWidget,
                    appWidgetId = appWidgetId,
                    activeWidgetCount = activeWidgetIds.size,
                    initialConfig = initialConfig,
                    onCancel = { finish() },
                    onSave = { config, applyToExisting ->
                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                if (isSpecificWidget) {
                                    WidgetPreferences.saveConfig(this@TymoraWidgetConfigActivity, appWidgetId, config)
                                } else {
                                    WidgetPreferences.saveDefaultConfig(this@TymoraWidgetConfigActivity, config)
                                    if (applyToExisting) {
                                        activeWidgetIds.forEach { id ->
                                            WidgetPreferences.saveConfig(this@TymoraWidgetConfigActivity, id, config)
                                        }
                                    }
                                }
                                TymoraWidgetUpdater.updateAllWidgetsSync(this@TymoraWidgetConfigActivity)
                            }
                            if (isSpecificWidget) {
                                setResult(
                                    Activity.RESULT_OK,
                                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                )
                            }
                            finish()
                        }
                    }
                )
            }
        }
    }

    private fun readAllPlacedWidgetIds(): List<Int> {
        val mgr = AppWidgetManager.getInstance(this) ?: return emptyList()
        val small = mgr.getAppWidgetIds(ComponentName(this, TymoraSmallWidgetProvider::class.java)).toList()
        val medium = mgr.getAppWidgetIds(ComponentName(this, TymoraMediumWidgetProvider::class.java)).toList()
        val large = mgr.getAppWidgetIds(ComponentName(this, TymoraLargeWidgetProvider::class.java)).toList()
        return small + medium + large
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WidgetConfigScreen(
    isSpecificWidget: Boolean,
    appWidgetId: Int,
    activeWidgetCount: Int,
    initialConfig: WidgetConfig,
    onCancel: () -> Unit,
    onSave: (WidgetConfig, applyToExisting: Boolean) -> Unit
) {
    var contentMode by remember { mutableStateOf(initialConfig.contentMode) }
    var timeScope by remember { mutableStateOf(initialConfig.timeScope) }
    var themeMode by remember { mutableStateOf(initialConfig.themeMode) }
    var layoutDensity by remember { mutableStateOf(initialConfig.layoutDensity) }
    var saving by remember { mutableStateOf(false) }

    val previewBg = when (themeMode) {
        WidgetThemeMode.DARK -> Color(0xFF0F172A)
        WidgetThemeMode.LIGHT -> Color(0xFFF8FAFC)
        WidgetThemeMode.TRANSPARENT -> Color(0x990F172A)
    }
    val previewCard = when (themeMode) {
        WidgetThemeMode.DARK -> Color(0xFF1E293B)
        WidgetThemeMode.LIGHT -> Color(0xFFE2E8F0)
        WidgetThemeMode.TRANSPARENT -> Color(0x550F172A)
    }
    val previewPrimary = when (themeMode) {
        WidgetThemeMode.LIGHT -> Color(0xFF0F172A)
        else -> Color(0xFFF8FAFC)
    }
    val previewAccent = when (themeMode) {
        WidgetThemeMode.LIGHT -> Color(0xFF0284C7)
        else -> Color(0xFF38BDF8)
    }
    val previewSecondary = when (themeMode) {
        WidgetThemeMode.LIGHT -> Color(0xFF475569)
        else -> Color(0xFF94A3B8)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isSpecificWidget) "Customize Widget" else "Widget Appearance & Defaults"
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Widget Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(previewBg)
                    .border(1.dp, Color(0x4494A3B8), RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                Icons.Rounded.Widgets,
                                contentDescription = null,
                                tint = previewAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Tymora · ${timeScope.label}",
                                color = previewPrimary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = contentMode.label,
                            color = previewAccent,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(previewCard)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = when (contentMode) {
                                WidgetContentMode.BIRTHDAYS_EVENTS -> "🎂 Upcoming birthday or event preview"
                                WidgetContentMode.REMINDERS_ONLY -> "⏰ Next scheduled reminder · 2:00 PM"
                                else -> "✓ Sample task item · ${timeScope.label}"
                            },
                            color = previewPrimary,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (layoutDensity == WidgetLayoutDensity.DETAILED) {
                        Text(
                            text = "Detailed view: shows daily progress & extra preview",
                            color = previewSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    } else {
                        Text(
                            text = "Compact view: clean minimal footprint",
                            color = previewSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            // Content Options
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("What to Show", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WidgetContentMode.entries.forEach { mode ->
                            FilterChip(
                                selected = contentMode == mode,
                                onClick = { contentMode = mode },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }

            // Time Scope
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Time Range", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WidgetTimeScope.entries.forEach { scope ->
                            FilterChip(
                                selected = timeScope == scope,
                                onClick = { timeScope = scope },
                                label = { Text(scope.label) }
                            )
                        }
                    }
                }
            }

            // Theme Mode
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Widget Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WidgetThemeMode.entries.forEach { theme ->
                            FilterChip(
                                selected = themeMode == theme,
                                onClick = { themeMode = theme },
                                label = { Text(theme.label) }
                            )
                        }
                    }
                }
            }

            // Layout Density
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Layout Style", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WidgetLayoutDensity.entries.forEach { density ->
                            FilterChip(
                                selected = layoutDensity == density,
                                onClick = { layoutDensity = density },
                                label = { Text(density.label) }
                            )
                        }
                    }
                }
            }

            val updatedConfig = WidgetConfig(
                contentMode = contentMode,
                timeScope = timeScope,
                themeMode = themeMode,
                layoutDensity = layoutDensity
            )

            if (isSpecificWidget) {
                Button(
                    onClick = {
                        saving = true
                        onSave(updatedConfig, false)
                    },
                    enabled = !saving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Apply to Widget #$appWidgetId")
                }
            } else {
                Button(
                    onClick = {
                        saving = true
                        onSave(updatedConfig, true)
                    },
                    enabled = !saving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        if (activeWidgetCount > 0) "Save & Apply to All ($activeWidgetCount) Widgets"
                        else "Save Default Widget Settings"
                    )
                }

                if (activeWidgetCount > 0) {
                    OutlinedButton(
                        onClick = {
                            saving = true
                            onSave(updatedConfig, false)
                        },
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save as Default for New Widgets Only")
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
