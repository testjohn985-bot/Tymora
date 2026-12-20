package com.cadence.tasks.importfeature

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min

data class OcrImageResult(
    val uri: Uri,
    val rawText: String,
    val reconstructedLines: List<String>
)

object SmartImportOcr {

    suspend fun recognizeImages(
        context: Context,
        uris: List<Uri>,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> }
    ): List<OcrImageResult> = withContext(Dispatchers.IO) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val results = mutableListOf<OcrImageResult>()
        try {
            uris.forEachIndexed { index, uri ->
                if (isPdfUri(context, uri)) {
                    val pageBitmaps = renderPdfPages(context, uri, maxPages = 10)
                    val combinedRaw = StringBuilder()
                    val combinedLines = mutableListOf<String>()
                    pageBitmaps.forEach { bmp ->
                        try {
                            val visionText = recognizeSingle(recognizer, InputImage.fromBitmap(bmp, 0))
                            if (visionText.text.isNotBlank()) {
                                if (combinedRaw.isNotEmpty()) combinedRaw.append("\n\n")
                                combinedRaw.append(visionText.text)
                            }
                            combinedLines.addAll(reconstructTableAndListLines(visionText))
                        } finally {
                            bmp.recycle()
                        }
                    }
                    results.add(
                        OcrImageResult(
                            uri = uri,
                            rawText = combinedRaw.toString(),
                            reconstructedLines = combinedLines
                        )
                    )
                } else {
                    val inputImage = createInputImage(context, uri)
                    val visionText = recognizeSingle(recognizer, inputImage)
                    val rows = reconstructTableAndListLines(visionText)
                    results.add(
                        OcrImageResult(
                            uri = uri,
                            rawText = visionText.text,
                            reconstructedLines = rows
                        )
                    )
                }
                withContext(Dispatchers.Main) {
                    onProgress(index + 1, uris.size)
                }
            }
        } finally {
            recognizer.close()
        }
        results
    }

    fun isPdfUri(context: Context, uri: Uri): Boolean {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
        if (mime == "application/pdf") return true
        val path = uri.lastPathSegment.orEmpty().lowercase()
        if (path.endsWith(".pdf")) return true
        val displayName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull().orEmpty().lowercase()
        return displayName.endsWith(".pdf")
    }

    private fun renderPdfPages(context: Context, uri: Uri, maxPages: Int): List<Bitmap> {
        val bitmaps = mutableListOf<Bitmap>()
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = min(renderer.pageCount, maxPages)
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val scale = 2
                            val width = (page.width * scale).coerceIn(600, 2200)
                            val height = (page.height * scale).coerceIn(600, 3000)
                            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps.add(bmp)
                        }
                    }
                }
            }
        }
        return bitmaps
    }

    private suspend fun recognizeSingle(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        image: InputImage
    ): Text = suspendCancellableCoroutine { cont ->
        recognizer.process(image)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }
            .addOnFailureListener { error ->
                if (cont.isActive) cont.resumeWithException(error)
            }
    }

    private fun createInputImage(context: Context, uri: Uri): InputImage {
        return runCatching {
            val bitmap = decodeScaledBitmap(context, uri, maxDim = 2200)
            if (bitmap != null) {
                InputImage.fromBitmap(bitmap, 0)
            } else {
                InputImage.fromFilePath(context, uri)
            }
        }.getOrElse {
            InputImage.fromFilePath(context, uri)
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null

        val origW = bounds.outWidth
        val origH = bounds.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (max(origW / sampleSize, origH / sampleSize) > maxDim) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val rotation = readExifRotation(context, uri)
        return if (rotation != 0f) {
            val matrix = Matrix().apply { postRotate(rotation) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        } else {
            decoded
        }
    }

    private fun readExifRotation(context: Context, uri: Uri): Float {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
    }

    /**
     * Reconstructs table rows and multi-column layouts using ML Kit bounding boxes
     * so tabular data (exam timetables, schedules, birthday lists) stays row-aligned.
     */
    internal fun reconstructTableAndListLines(visionText: Text): List<String> {
        val allLines = visionText.textBlocks.flatMap { it.lines }
        if (allLines.isEmpty()) {
            return visionText.text
                .lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }

        val withBox = allLines.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            val clean = line.text.trim()
            if (clean.isEmpty()) null else Triple(clean, box, box.centerY())
        }.sortedWith(compareBy({ it.second.top }, { it.second.left }))

        if (withBox.isEmpty()) {
            return visionText.text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        }

        val rows = mutableListOf<MutableList<Triple<String, android.graphics.Rect, Int>>>()
        for (item in withBox) {
            val itemHeight = max(1, item.second.height())
            val matchingRow = rows.lastOrNull()?.let { lastRow ->
                val ref = lastRow.first().second
                val verticalOverlap = min(ref.bottom, item.second.bottom) - max(ref.top, item.second.top)
                val threshold = max(1, min(ref.height(), itemHeight)) * 0.45f
                val centerDiff = kotlin.math.abs(ref.centerY() - item.second.centerY())
                verticalOverlap >= threshold || centerDiff <= max(12, itemHeight / 2)
            } ?: false

            if (matchingRow) {
                rows.last().add(item)
            } else {
                rows.add(mutableListOf(item))
            }
        }

        return rows.map { row ->
            val sorted = row.sortedBy { it.second.left }
            if (sorted.size == 1) {
                sorted.first().first
            } else {
                buildString {
                    sorted.forEachIndexed { idx, cell ->
                        if (idx > 0) {
                            val prevRight = sorted[idx - 1].second.right
                            val gap = cell.second.left - prevRight
                            val charWidth = max(8, cell.second.height() / 2)
                            append(if (gap > charWidth * 1.8f) " | " else " ")
                        }
                        append(cell.first)
                    }
                }.trim()
            }
        }.filter { it.isNotBlank() }
    }
}
