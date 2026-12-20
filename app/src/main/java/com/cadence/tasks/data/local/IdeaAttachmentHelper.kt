package com.cadence.tasks.data.local

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.cadence.tasks.data.model.AttachmentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

sealed class AttachmentStageResult {
    data class Success(val attachment: IdeaAttachmentEntity) : AttachmentStageResult()
    data class Duplicate(val fileName: String) : AttachmentStageResult()
    data class InsufficientStorage(val fileName: String, val requiredMb: Long, val availableMb: Long) : AttachmentStageResult()
    data class Error(val message: String) : AttachmentStageResult()
}

data class AttachmentActionResult(
    val success: Boolean,
    val message: String? = null
)

object IdeaAttachmentHelper {

    private const val ROOT_DIR_NAME = "idea_attachments"
    private const val PHOTOS_DIR_NAME = "photos"
    private const val VIDEOS_DIR_NAME = "videos"
    private const val AUDIO_DIR_NAME = "audio"
    private const val DOCS_DIR_NAME = "docs"
    private const val THUMBS_DIR_NAME = "thumbs"

    private const val THUMB_MAX_DIM_PX = 480
    private const val FULL_PHOTO_MAX_DIM_PX = 2048
    private const val FREE_SPACE_BUFFER_BYTES = 32L * 1024L * 1024L // 32 MB safety headroom
    private const val VIDEO_LOCAL_COPY_THRESHOLD_BYTES = 50L * 1024L * 1024L // 50 MB
    private const val AUDIO_LOCAL_COPY_THRESHOLD_BYTES = 50L * 1024L * 1024L // 50 MB
    private const val DOC_LOCAL_COPY_THRESHOLD_BYTES = 25L * 1024L * 1024L // 25 MB
    private const val MAX_DIRECT_COPY_BYTES = 250L * 1024L * 1024L // 250 MB guard for non-persistable URIs

    fun rootDir(context: Context): File =
        File(context.filesDir, ROOT_DIR_NAME).apply { mkdirs() }

    private fun subDir(context: Context, name: String): File =
        File(rootDir(context), name).apply { mkdirs() }

    fun getAvailableBytes(context: Context): Long {
        return runCatching {
            StatFs(context.filesDir.absolutePath).availableBytes
        }.getOrDefault(Long.MAX_VALUE)
    }

    /**
     * Stages a user-selected URI for an Ideas & Memory entry on Dispatchers.IO.
     * - Photos are copied losslessly into app-private storage with a compact cached thumbnail.
     * - Videos/Documents are copied locally when reasonably sized or when persistent URI permission
     *   is unavailable (e.g., Photo Picker). Large externally-persistable files keep a persistent URI
     *   to avoid unnecessary duplication.
     */
    suspend fun stageAttachment(
        context: Context,
        uri: Uri,
        requestedType: AttachmentType,
        existingSignatures: Set<String>,
        ideaId: Long = 0L
    ): AttachmentStageResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver

        val rawMime = runCatching { resolver.getType(uri) }.getOrNull().orEmpty().lowercase(Locale.ROOT)
        val (queriedName, queriedSize) = queryDisplayNameAndSize(context, uri)

        val resolvedType = resolveAttachmentType(requestedType, rawMime, queriedName)
        val displayName = sanitizeFileName(
            queriedName?.takeIf { it.isNotBlank() }
                ?: defaultFileNameForType(resolvedType, rawMime)
        )
        val extension = extractExtension(displayName, rawMime)
        val mimeType = rawMime.ifBlank { mimeFromExtension(extension, resolvedType) }

        val finalDisplayName = if (extension.isNotBlank() && !displayName.lowercase(Locale.ROOT).endsWith(".$extension")) {
            "$displayName.$extension"
        } else {
            displayName
        }

        // Check quick signature against existing entries before heavy copy
        val quickSignature = buildQuickSignature(finalDisplayName, queriedSize, uri)
        if (queriedSize > 0L && existingSignatures.contains(quickSignature)) {
            return@withContext AttachmentStageResult.Duplicate(finalDisplayName)
        }

        val hasPersistablePermission = tryTakePersistableReadPermission(context, uri)

        val shouldCopyLocally = when (resolvedType) {
            AttachmentType.PHOTO -> true
            AttachmentType.VIDEO -> {
                !hasPersistablePermission ||
                    queriedSize <= 0L ||
                    queriedSize <= VIDEO_LOCAL_COPY_THRESHOLD_BYTES
            }
            AttachmentType.AUDIO -> {
                !hasPersistablePermission ||
                    queriedSize <= 0L ||
                    queriedSize <= AUDIO_LOCAL_COPY_THRESHOLD_BYTES
            }
            AttachmentType.DOCUMENT -> {
                !hasPersistablePermission ||
                    queriedSize <= 0L ||
                    queriedSize <= DOC_LOCAL_COPY_THRESHOLD_BYTES
            }
        }

        if (shouldCopyLocally) {
            val availableBytes = getAvailableBytes(context)
            if (queriedSize > 0L && queriedSize + FREE_SPACE_BUFFER_BYTES > availableBytes) {
                return@withContext AttachmentStageResult.InsufficientStorage(
                    fileName = finalDisplayName,
                    requiredMb = max(1L, (queriedSize + FREE_SPACE_BUFFER_BYTES) / (1024L * 1024L)),
                    availableMb = max(0L, availableBytes / (1024L * 1024L))
                )
            }
            if (queriedSize > MAX_DIRECT_COPY_BYTES && hasPersistablePermission) {
                // Keep persistent external reference for very large media to avoid duplication
                return@withContext buildExternalAttachment(
                    context = context,
                    uri = uri,
                    ideaId = ideaId,
                    resolvedType = resolvedType,
                    displayName = finalDisplayName,
                    extension = extension,
                    mimeType = mimeType,
                    fileSizeBytes = queriedSize,
                    existingSignatures = existingSignatures
                )
            }

            val folderName = when (resolvedType) {
                AttachmentType.PHOTO -> PHOTOS_DIR_NAME
                AttachmentType.VIDEO -> VIDEOS_DIR_NAME
                AttachmentType.AUDIO -> AUDIO_DIR_NAME
                AttachmentType.DOCUMENT -> DOCS_DIR_NAME
            }
            val safeExt = extension.takeIf { it.isNotBlank() && it.length <= 10 }?.let { ".$it" }.orEmpty()
            val targetFile = File(
                subDir(context, folderName),
                "${resolvedType.name.lowercase(Locale.ROOT)}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}$safeExt"
            )

            val copyResult = copyUriToFileWithHash(
                context = context,
                uri = uri,
                targetFile = targetFile,
                availableBytes = availableBytes
            )

            if (copyResult == null) {
                targetFile.delete()
                return@withContext AttachmentStageResult.Error("Could not read \"$finalDisplayName\".")
            }

            val (bytesCopied, sha256Prefix) = copyResult
            if (bytesCopied == -1L) {
                targetFile.delete()
                return@withContext AttachmentStageResult.InsufficientStorage(
                    fileName = finalDisplayName,
                    requiredMb = max(1L, queriedSize / (1024L * 1024L)),
                    availableMb = max(0L, availableBytes / (1024L * 1024L))
                )
            }
            if (bytesCopied <= 0L) {
                targetFile.delete()
                return@withContext AttachmentStageResult.Error("The selected file \"$finalDisplayName\" is empty or unavailable.")
            }

            val contentSignature = "sha:$sha256Prefix:$bytesCopied"
            if (existingSignatures.contains(contentSignature)) {
                targetFile.delete()
                return@withContext AttachmentStageResult.Duplicate(finalDisplayName)
            }

            var thumbnailPath: String? = null
            var durationMillis = 0L

            when (resolvedType) {
                AttachmentType.PHOTO -> {
                    thumbnailPath = generatePhotoThumbnail(context, targetFile)
                }
                AttachmentType.VIDEO -> {
                    val videoMeta = extractVideoMetaAndThumbnail(context, targetFile.absolutePath, null)
                    thumbnailPath = videoMeta.thumbnailPath
                    durationMillis = videoMeta.durationMillis
                }
                AttachmentType.AUDIO -> {
                    durationMillis = extractAudioDuration(context, targetFile.absolutePath, null)
                }
                AttachmentType.DOCUMENT -> Unit
            }

            AttachmentStageResult.Success(
                IdeaAttachmentEntity(
                    ideaId = ideaId,
                    attachmentType = resolvedType,
                    fileName = finalDisplayName,
                    fileExtension = extension.uppercase(Locale.ROOT),
                    mimeType = mimeType,
                    fileSizeBytes = bytesCopied,
                    localPath = targetFile.absolutePath,
                    sourceUri = null,
                    thumbnailPath = thumbnailPath,
                    durationMillis = durationMillis,
                    isManagedLocally = true,
                    contentSignature = contentSignature,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        } else {
            buildExternalAttachment(
                context = context,
                uri = uri,
                ideaId = ideaId,
                resolvedType = resolvedType,
                displayName = finalDisplayName,
                extension = extension,
                mimeType = mimeType,
                fileSizeBytes = queriedSize,
                existingSignatures = existingSignatures
            )
        }
    }

    private fun buildExternalAttachment(
        context: Context,
        uri: Uri,
        ideaId: Long,
        resolvedType: AttachmentType,
        displayName: String,
        extension: String,
        mimeType: String,
        fileSizeBytes: Long,
        existingSignatures: Set<String>
    ): AttachmentStageResult {
        val signature = buildQuickSignature(displayName, fileSizeBytes, uri)
        if (existingSignatures.contains(signature)) {
            return AttachmentStageResult.Duplicate(displayName)
        }

        var thumbnailPath: String? = null
        var durationMillis = 0L
        if (resolvedType == AttachmentType.VIDEO) {
            val videoMeta = extractVideoMetaAndThumbnail(context, null, uri)
            thumbnailPath = videoMeta.thumbnailPath
            durationMillis = videoMeta.durationMillis
        } else if (resolvedType == AttachmentType.AUDIO) {
            durationMillis = extractAudioDuration(context, null, uri)
        }

        return AttachmentStageResult.Success(
            IdeaAttachmentEntity(
                ideaId = ideaId,
                attachmentType = resolvedType,
                fileName = displayName,
                fileExtension = extension.uppercase(Locale.ROOT),
                mimeType = mimeType,
                fileSizeBytes = fileSizeBytes.coerceAtLeast(0L),
                localPath = null,
                sourceUri = uri.toString(),
                thumbnailPath = thumbnailPath,
                durationMillis = durationMillis,
                isManagedLocally = false,
                contentSignature = signature,
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    private fun tryTakePersistableReadPermission(context: Context, uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            true
        }.getOrDefault(false)
    }

    private fun resolveAttachmentType(
        requestedType: AttachmentType,
        mimeType: String,
        fileName: String?
    ): AttachmentType {
        if (mimeType.startsWith("image/")) return AttachmentType.PHOTO
        if (mimeType.startsWith("video/")) return AttachmentType.VIDEO
        if (mimeType.startsWith("audio/")) return AttachmentType.AUDIO
        val ext = fileName?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()
        if (ext in setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp")) {
            return AttachmentType.PHOTO
        }
        if (ext in setOf("mp4", "mkv", "mov", "3gp", "webm", "m4v", "avi")) {
            return AttachmentType.VIDEO
        }
        if (ext in setOf("mp3", "m4a", "wav", "ogg", "aac", "flac", "opus", "amr", "3gpp")) {
            return AttachmentType.AUDIO
        }
        return requestedType
    }

    private fun queryDisplayNameAndSize(context: Context, uri: Uri): Pair<String?, Long> {
        var name: String? = null
        var size = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        name = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        if (size <= 0L) {
            runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length > 0L) size = afd.length
                }
            }
        }
        return name to size
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .trim()
            .trim('.')
        return cleaned.ifBlank { "attachment_${System.currentTimeMillis()}" }.take(120)
    }

    private fun defaultFileNameForType(type: AttachmentType, mimeType: String): String {
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)?.takeIf { it.isNotBlank() }
        val base = when (type) {
            AttachmentType.PHOTO -> "photo_${System.currentTimeMillis()}"
            AttachmentType.VIDEO -> "video_${System.currentTimeMillis()}"
            AttachmentType.AUDIO -> "audio_${System.currentTimeMillis()}"
            AttachmentType.DOCUMENT -> "document_${System.currentTimeMillis()}"
        }
        return if (ext != null) "$base.$ext" else base
    }

    private fun extractExtension(displayName: String, mimeType: String): String {
        val fromName = if (displayName.contains('.')) {
            displayName.substringAfterLast('.').lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9]"), "")
        } else {
            ""
        }
        if (fromName.isNotBlank() && fromName.length <= 10) return fromName
        return MimeTypeMap.getSingleton()
            .getExtensionFromMimeType(mimeType)
            ?.lowercase(Locale.ROOT)
            .orEmpty()
    }

    private fun mimeFromExtension(ext: String, type: AttachmentType): String {
        val mapped = if (ext.isNotBlank()) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase(Locale.ROOT))
        } else null
        if (!mapped.isNullOrBlank()) return mapped
        return when (type) {
            AttachmentType.PHOTO -> "image/*"
            AttachmentType.VIDEO -> "video/*"
            AttachmentType.AUDIO -> when (ext.lowercase(Locale.ROOT)) {
                "mp3" -> "audio/mpeg"
                "m4a", "aac" -> "audio/mp4"
                "wav" -> "audio/wav"
                "ogg", "opus" -> "audio/ogg"
                "flac" -> "audio/flac"
                "amr" -> "audio/amr"
                else -> "audio/*"
            }
            AttachmentType.DOCUMENT -> when (ext.lowercase(Locale.ROOT)) {
                "pdf" -> "application/pdf"
                "txt", "md", "csv" -> "text/plain"
                "doc" -> "application/msword"
                "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                "xls" -> "application/vnd.ms-excel"
                "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                "ppt" -> "application/vnd.ms-powerpoint"
                "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                else -> "application/octet-stream"
            }
        }
    }

    private fun buildQuickSignature(fileName: String, sizeBytes: Long, uri: Uri): String {
        return "uri:${fileName.lowercase(Locale.ROOT)}:$sizeBytes:${uri}"
    }

    /**
     * Streams URI contents to targetFile while computing SHA-256.
     * Returns Pair(bytesCopied, sha256HexPrefix), Pair(-1L, "") on insufficient storage, or null on read error.
     */
    private fun copyUriToFileWithHash(
        context: Context,
        uri: Uri,
        targetFile: File,
        availableBytes: Long
    ): Pair<Long, String>? {
        val digest = MessageDigest.getInstance("SHA-256")
        var totalBytes = 0L
        val buffer = ByteArray(16 * 1024)

        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { inStream ->
                FileOutputStream(targetFile).use { outStream ->
                    while (true) {
                        val read = inStream.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes + FREE_SPACE_BUFFER_BYTES > availableBytes) {
                            return -1L to ""
                        }
                        digest.update(buffer, 0, read)
                        outStream.write(buffer, 0, read)
                    }
                    outStream.flush()
                }
            }
            val hex = digest.digest().joinToString("") { "%02x".format(it) }.take(32)
            totalBytes to hex
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun generatePhotoThumbnail(context: Context, photoFile: File): String? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(photoFile.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, THUMB_MAX_DIM_PX)
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(photoFile.absolutePath, opts) ?: return@runCatching null

            val rotated = applyExifRotation(decoded, readExifOrientation(photoFile.absolutePath))
            val scaled = scaleBitmapDown(rotated, THUMB_MAX_DIM_PX)
            if (scaled !== rotated && rotated !== decoded) rotated.recycle()
            if (scaled !== decoded && decoded !== rotated) decoded.recycle()

            val thumbFile = File(
                subDir(context, THUMBS_DIR_NAME),
                "thumb_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
            )
            FileOutputStream(thumbFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            scaled.recycle()
            thumbFile.absolutePath
        }.getOrNull()
    }

    private data class VideoMeta(
        val thumbnailPath: String? = null,
        val durationMillis: Long = 0L
    )

    private fun extractVideoMetaAndThumbnail(
        context: Context,
        localPath: String?,
        uri: Uri?
    ): VideoMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            if (!localPath.isNullOrBlank()) {
                retriever.setDataSource(localPath)
            } else if (uri != null) {
                retriever.setDataSource(context, uri)
            } else {
                return VideoMeta()
            }

            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L

            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)

            val thumbPath = frame?.let { bmp ->
                val scaled = scaleBitmapDown(bmp, THUMB_MAX_DIM_PX)
                val thumbFile = File(
                    subDir(context, THUMBS_DIR_NAME),
                    "vthumb_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
                )
                runCatching {
                    FileOutputStream(thumbFile).use { out ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    }
                    thumbFile.absolutePath
                }.getOrNull().also {
                    if (scaled !== bmp) scaled.recycle()
                    bmp.recycle()
                }
            }
            VideoMeta(thumbnailPath = thumbPath, durationMillis = duration)
        } catch (_: Exception) {
            VideoMeta()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractAudioDuration(
        context: Context,
        localPath: String?,
        uri: Uri?
    ): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            if (!localPath.isNullOrBlank()) {
                retriever.setDataSource(localPath)
            } else if (uri != null) {
                retriever.setDataSource(context, uri)
            } else {
                return 0L
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun readExifOrientation(path: String): Int {
        return runCatching {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    }

    private fun readExifOrientationFromStream(context: Context, uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    }

    private fun applyExifRotation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        while ((largest / inSampleSize) > maxDim) {
            inSampleSize *= 2
        }
        return max(1, inSampleSize)
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val largest = max(width, height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val newW = (width * ratio).roundToInt().coerceAtLeast(1)
        val newH = (height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    suspend fun loadThumbnailBitmap(attachment: IdeaAttachmentEntity): Bitmap? = withContext(Dispatchers.IO) {
        val thumbPath = attachment.thumbnailPath
        if (!thumbPath.isNullOrBlank()) {
            val file = File(thumbPath)
            if (file.exists()) {
                return@withContext runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
            }
        }
        val localPath = attachment.localPath
        if (attachment.attachmentType == AttachmentType.PHOTO && !localPath.isNullOrBlank()) {
            val file = File(localPath)
            if (file.exists()) {
                return@withContext runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, THUMB_MAX_DIM_PX)
                    val decoded = BitmapFactory.decodeFile(
                        file.absolutePath,
                        BitmapFactory.Options().apply { inSampleSize = sample }
                    ) ?: return@runCatching null
                    val rotated = applyExifRotation(decoded, readExifOrientation(file.absolutePath))
                    if (rotated !== decoded) decoded.recycle()
                    rotated
                }.getOrNull()
            }
        }
        null
    }

    suspend fun loadFullPhotoBitmap(
        context: Context,
        attachment: IdeaAttachmentEntity,
        maxDim: Int = FULL_PHOTO_MAX_DIM_PX
    ): Bitmap? = withContext(Dispatchers.IO) {
        val localPath = attachment.localPath
        if (!localPath.isNullOrBlank()) {
            val file = File(localPath)
            if (file.exists()) {
                return@withContext runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                    val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
                    val decoded = BitmapFactory.decodeFile(
                        file.absolutePath,
                        BitmapFactory.Options().apply { inSampleSize = sample }
                    ) ?: return@runCatching null
                    val rotated = applyExifRotation(decoded, readExifOrientation(file.absolutePath))
                    if (rotated !== decoded) decoded.recycle()
                    rotated
                }.getOrNull()
            }
        }
        val sourceUri = attachment.sourceUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (sourceUri != null) {
            return@withContext runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
                val decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply { inSampleSize = sample })
                } ?: return@runCatching null
                val rotated = applyExifRotation(decoded, readExifOrientationFromStream(context, sourceUri))
                if (rotated !== decoded) decoded.recycle()
                rotated
            }.getOrNull()
        }
        null
    }

    fun resolveViewableUri(context: Context, attachment: IdeaAttachmentEntity): Uri? {
        val localPath = attachment.localPath
        if (!localPath.isNullOrBlank()) {
            val file = File(localPath)
            if (!file.exists()) return null
            return runCatching {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }.getOrNull()
        }
        return attachment.sourceUri?.let { raw ->
            runCatching { Uri.parse(raw) }.getOrNull()
        }
    }

    fun isAttachmentAvailable(context: Context, attachment: IdeaAttachmentEntity): Boolean {
        val localPath = attachment.localPath
        if (!localPath.isNullOrBlank()) {
            val file = File(localPath)
            return file.exists() && file.canRead()
        }
        val sourceUri = attachment.sourceUri?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return false
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(sourceUri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    fun openAttachmentExternally(context: Context, attachment: IdeaAttachmentEntity): AttachmentActionResult {
        if (!isAttachmentAvailable(context, attachment)) {
            return AttachmentActionResult(false, "File is no longer available on this device.")
        }
        val uri = resolveViewableUri(context, attachment)
            ?: return AttachmentActionResult(false, "Could not access \"${attachment.fileName}\".")
        val mime = attachment.mimeType.ifBlank {
            mimeFromExtension(attachment.fileExtension, attachment.attachmentType)
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(Intent.createChooser(intent, "Open ${attachment.fileName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            AttachmentActionResult(true)
        } catch (_: ActivityNotFoundException) {
            AttachmentActionResult(false, "No installed app can open .${attachment.fileExtension.ifBlank { "file" }} files.")
        } catch (_: Exception) {
            AttachmentActionResult(false, "Unable to open \"${attachment.fileName}\".")
        }
    }

    fun shareAttachment(context: Context, attachment: IdeaAttachmentEntity): AttachmentActionResult {
        if (!isAttachmentAvailable(context, attachment)) {
            return AttachmentActionResult(false, "File is unavailable and cannot be shared.")
        }
        val uri = resolveViewableUri(context, attachment)
            ?: return AttachmentActionResult(false, "Could not prepare \"${attachment.fileName}\" for sharing.")
        val mime = attachment.mimeType.ifBlank {
            mimeFromExtension(attachment.fileExtension, attachment.attachmentType)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, attachment.fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(Intent.createChooser(intent, "Share ${attachment.fileName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            AttachmentActionResult(true)
        } catch (_: Exception) {
            AttachmentActionResult(false, "Unable to share \"${attachment.fileName}\".")
        }
    }

    fun deleteFileIfManaged(context: Context, path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            val root = rootDir(context)
            if (file.exists() && file.canonicalPath.startsWith(root.canonicalPath)) {
                file.delete()
            }
        }
    }

    fun deleteAttachmentFiles(context: Context, attachment: IdeaAttachmentEntity) {
        deleteFileIfManaged(context, attachment.localPath)
        deleteFileIfManaged(context, attachment.thumbnailPath)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "Unknown size"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.1f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatDuration(millis: Long): String {
        if (millis <= 0L) return ""
        val totalSeconds = millis / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }
}
