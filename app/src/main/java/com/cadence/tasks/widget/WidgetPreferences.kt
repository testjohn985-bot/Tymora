package com.cadence.tasks.widget

import android.content.Context
import com.cadence.tasks.data.model.WidgetContentMode
import com.cadence.tasks.data.model.WidgetLayoutDensity
import com.cadence.tasks.data.model.WidgetThemeMode
import com.cadence.tasks.data.model.WidgetTimeScope

data class WidgetConfig(
    val contentMode: WidgetContentMode = WidgetContentMode.ALL,
    val timeScope: WidgetTimeScope = WidgetTimeScope.TODAY,
    val themeMode: WidgetThemeMode = WidgetThemeMode.DARK,
    val layoutDensity: WidgetLayoutDensity = WidgetLayoutDensity.DETAILED
)

object WidgetPreferences {
    private const val PREFS_NAME = "tymora_widget_prefs"
    private const val DEFAULT_PREFIX = "default_"

    fun getDefaultConfig(context: Context): WidgetConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return readFromPrefs(prefs, DEFAULT_PREFIX, WidgetConfig())
    }

    fun saveDefaultConfig(context: Context, config: WidgetConfig) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            writeToEditor(this, DEFAULT_PREFIX, config)
            apply()
        }
    }

    fun getConfig(context: Context, appWidgetId: Int): WidgetConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaults = getDefaultConfig(context)
        return readFromPrefs(prefs, "widget_${appWidgetId}_", defaults)
    }

    fun saveConfig(context: Context, appWidgetId: Int, config: WidgetConfig) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            writeToEditor(this, "widget_${appWidgetId}_", config)
            apply()
        }
    }

    fun removeConfig(context: Context, appWidgetId: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prefix = "widget_${appWidgetId}_"
        prefs.edit()
            .remove("${prefix}content")
            .remove("${prefix}scope")
            .remove("${prefix}theme")
            .remove("${prefix}density")
            .apply()
    }

    fun exportAllConfigs(context: Context): Map<String, WidgetConfig> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val result = mutableMapOf<String, WidgetConfig>()
        result["default"] = readFromPrefs(prefs, DEFAULT_PREFIX, WidgetConfig())
        val widgetPrefixes = prefs.all.keys
            .filter { it.startsWith("widget_") && it.endsWith("_content") }
            .mapNotNull { key ->
                val idPart = key.removePrefix("widget_").removeSuffix("_content")
                idPart.toIntOrNull()?.let { "widget_${it}_" to it.toString() }
            }
        widgetPrefixes.forEach { (prefix, idKey) ->
            result[idKey] = readFromPrefs(prefs, prefix, result["default"] ?: WidgetConfig())
        }
        return result
    }

    fun importAllConfigs(context: Context, configs: Map<String, WidgetConfig>, replaceExisting: Boolean) {
        if (configs.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            if (replaceExisting) {
                clear()
            }
            configs.forEach { (key, config) ->
                val prefix = if (key == "default") DEFAULT_PREFIX else "widget_${key}_"
                writeToEditor(this, prefix, config)
            }
            apply()
        }
    }

    private fun readFromPrefs(
        prefs: android.content.SharedPreferences,
        prefix: String,
        fallback: WidgetConfig
    ): WidgetConfig {
        val content = prefs.getString("${prefix}content", null)?.let {
            runCatching { WidgetContentMode.valueOf(it) }.getOrNull()
        } ?: fallback.contentMode
        val scope = prefs.getString("${prefix}scope", null)?.let {
            runCatching { WidgetTimeScope.valueOf(it) }.getOrNull()
        } ?: fallback.timeScope
        val theme = prefs.getString("${prefix}theme", null)?.let {
            runCatching { WidgetThemeMode.valueOf(it) }.getOrNull()
        } ?: fallback.themeMode
        val density = prefs.getString("${prefix}density", null)?.let {
            runCatching { WidgetLayoutDensity.valueOf(it) }.getOrNull()
        } ?: fallback.layoutDensity
        return WidgetConfig(
            contentMode = content,
            timeScope = scope,
            themeMode = theme,
            layoutDensity = density
        )
    }

    private fun writeToEditor(
        editor: android.content.SharedPreferences.Editor,
        prefix: String,
        config: WidgetConfig
    ) {
        editor.putString("${prefix}content", config.contentMode.name)
        editor.putString("${prefix}scope", config.timeScope.name)
        editor.putString("${prefix}theme", config.themeMode.name)
        editor.putString("${prefix}density", config.layoutDensity.name)
    }
}
