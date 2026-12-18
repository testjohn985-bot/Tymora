package com.cadence.tasks.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.cadence.tasks.data.model.SavedContentType
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.Locale

data class ParsedSavedContent(
    val title: String,
    val url: String,
    val note: String,
    val sharedText: String,
    val contentType: SavedContentType
)

object SaveAnythingParser {

    private val URL_REGEX = Regex(
        """(?i)\b((?:https?://|www\.)[^\s<>"{}|\\^`\[\]]+)"""
    )

    fun extractFirstUrl(text: String?): String {
        if (text.isNullOrBlank()) return ""
        val match = URL_REGEX.find(text)?.value ?: return ""
        return cleanTrailingUrlPunctuation(match)
    }

    private fun cleanTrailingUrlPunctuation(raw: String): String {
        var cleaned = raw.trim()
        while (cleaned.isNotEmpty() && cleaned.last() in charArrayOf('.', ',', ';', '!', '?', ')', ']', '"', '\'')) {
            if (cleaned.last() == ')' && cleaned.count { it == '(' } == cleaned.count { it == ')' }) {
                break
            }
            cleaned = cleaned.dropLast(1)
        }
        return normalizeUrl(cleaned)
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("www.", ignoreCase = true) -> "https://$trimmed"
            looksLikeBareDomain(trimmed) -> "https://$trimmed"
            else -> trimmed
        }
    }

    private fun looksLikeBareDomain(value: String): Boolean {
        if (value.contains(' ')) return false
        return Regex("""^[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)+(/.*)?$""").matches(value)
    }

    fun isValidWebUrl(url: String): Boolean {
        if (url.isBlank()) return false
        return runCatching {
            val normalized = normalizeUrl(url)
            val parsed = URI(normalized)
            val scheme = parsed.scheme?.lowercase(Locale.US)
            (scheme == "http" || scheme == "https") && !parsed.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    fun detectContentType(
        url: String,
        text: String = "",
        hasImage: Boolean = false
    ): SavedContentType {
        if (hasImage && url.isBlank()) return SavedContentType.IMAGE
        val lowerUrl = url.lowercase(Locale.US)
        if (lowerUrl.isNotBlank()) {
            val host = extractHost(lowerUrl)
            return when {
                host == "youtu.be" || host.endsWith("youtube.com") -> SavedContentType.YOUTUBE
                host == "instagr.am" || host.endsWith("instagram.com") -> SavedContentType.INSTAGRAM
                isValidWebUrl(url) -> SavedContentType.WEBSITE
                else -> SavedContentType.OTHER
            }
        }
        if (hasImage) return SavedContentType.IMAGE
        val trimmed = text.trim()
        return when {
            trimmed.startsWith("\"") || trimmed.startsWith("“") || trimmed.contains("\n—") || trimmed.contains(" - ") && trimmed.length < 280 ->
                SavedContentType.QUOTE
            trimmed.contains('\n') || trimmed.length > 160 -> SavedContentType.NOTE
            trimmed.isNotBlank() -> SavedContentType.TEXT
            else -> SavedContentType.OTHER
        }
    }

    fun extractHost(url: String): String {
        return runCatching {
            val host = URI(normalizeUrl(url)).host?.lowercase(Locale.US).orEmpty()
            host.removePrefix("www.").removePrefix("m.")
        }.getOrDefault("")
    }

    fun extractPlatformDetail(url: String, type: SavedContentType): String {
        if (url.isBlank()) return ""
        val lower = url.lowercase(Locale.US)
        val host = extractHost(url)
        return when (type) {
            SavedContentType.YOUTUBE -> when {
                "/shorts/" in lower -> "YouTube Short"
                "/live/" in lower -> "YouTube Live"
                "music.youtube.com" in lower -> "YouTube Music"
                else -> "YouTube Video"
            }
            SavedContentType.INSTAGRAM -> when {
                "/reel/" in lower || "/reels/" in lower -> "Instagram Reel"
                "/p/" in lower -> "Instagram Post"
                "/stories/" in lower -> "Instagram Story"
                else -> "Instagram"
            }
            SavedContentType.WEBSITE -> host.ifBlank { "Website" }
            else -> host
        }
    }

    fun fallbackTitle(url: String, type: SavedContentType): String {
        if (url.isBlank()) return type.label
        val detail = extractPlatformDetail(url, type)
        val slug = runCatching {
            val path = URI(normalizeUrl(url)).path.orEmpty().trim('/')
            val last = path.split('/').lastOrNull { it.isNotBlank() }.orEmpty()
            last.replace('-', ' ')
                .replace('_', ' ')
                .replace(Regex("""\.\w{2,5}$"""), "")
                .trim()
                .take(48)
        }.getOrDefault("")

        return when {
            type == SavedContentType.YOUTUBE || type == SavedContentType.INSTAGRAM -> detail
            slug.isNotBlank() && slug.length >= 3 && !slug.all { it.isDigit() } -> {
                val cap = slug.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                if (detail.isNotBlank()) "$cap · $detail" else cap
            }
            detail.isNotBlank() -> detail
            else -> type.label
        }
    }

    fun parseTextOrUrl(
        subject: String? = null,
        rawText: String? = null,
        hasImage: Boolean = false
    ): ParsedSavedContent {
        val cleanSubject = subject?.trim().orEmpty()
        val cleanRaw = rawText?.trim().orEmpty()
        val url = extractFirstUrl(cleanRaw).ifBlank { extractFirstUrl(cleanSubject) }

        val textWithoutUrl = if (url.isNotBlank()) {
            cleanRaw.replace(url, "", ignoreCase = true)
                .replace(Regex("""\s*\n\s*\n+"""), "\n")
                .trim()
                .trim('-', ':', '|', '·')
                .trim()
        } else {
            cleanRaw
        }

        val type = detectContentType(url = url, text = textWithoutUrl.ifBlank { cleanSubject }, hasImage = hasImage)

        val candidateTitle = when {
            cleanSubject.isNotBlank() && !cleanSubject.equals(url, ignoreCase = true) -> {
                cleanSubject
                    .removePrefix("Watch \"")
                    .removeSuffix("\" on YouTube")
                    .trim()
                    .take(120)
            }
            textWithoutUrl.isNotBlank() -> {
                textWithoutUrl.lineSequence()
                    .map { it.trim() }
                    .firstOrNull { it.isNotBlank() }
                    ?.take(120)
                    .orEmpty()
            }
            else -> ""
        }.ifBlank { fallbackTitle(url, type) }

        val noteText = when {
            textWithoutUrl.isNotBlank() && textWithoutUrl != candidateTitle -> textWithoutUrl
            else -> ""
        }

        return ParsedSavedContent(
            title = candidateTitle,
            url = url,
            note = noteText,
            sharedText = cleanRaw,
            contentType = type
        )
    }

    fun persistImageLocally(context: Context, sourceUri: Uri): String? {
        return runCatching {
            val mediaDir = File(context.filesDir, "saved_media").apply {
                if (!exists()) mkdirs()
            }
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOpts)
            }
            val maxDim = 1280
            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > maxDim || boundsOpts.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            }

            val destFile = File(mediaDir, "saved_${System.currentTimeMillis()}.jpg")
            if (bitmap != null) {
                FileOutputStream(destFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
                }
                bitmap.recycle()
                destFile.absolutePath
            } else {
                // Fallback direct stream copy if bitmap decode returns null
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(destFile).use { out ->
                        input.copyTo(out)
                    }
                    destFile.absolutePath
                }
            }
        }.getOrNull()
    }
}
