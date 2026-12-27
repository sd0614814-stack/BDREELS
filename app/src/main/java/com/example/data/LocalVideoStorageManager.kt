package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class ImportedVideo(
    val fileName: String,
    val file: File,
    val thumbnailFile: File?,
    val sizeBytes: Long,
    val durationMs: Long,
    val mimeType: String
)

data class DeviceStorageSummary(
    val bd6UsedBytes: Long,
    val bd6FileCount: Int,
    val deviceFreeBytes: Long,
    val deviceTotalBytes: Long,
    val localFiles: List<LocalVideoFileInfo>
)

data class LocalVideoFileInfo(
    val fileName: String,
    val file: File,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val thumbnailFile: File?
)

sealed interface VideoImportResult {
    data class Success(val video: ImportedVideo) : VideoImportResult
    data class TooLarge(val actualBytes: Long, val maxBytes: Long = MAX_VIDEO_BYTES) : VideoImportResult
    data class QuotaExceeded(val currentUsedBytes: Long, val incomingBytes: Long, val quotaBytes: Long) : VideoImportResult
    data class Error(val message: String) : VideoImportResult
}

/**
 * Manages short videos stored STRICTLY on the uploader's own phone storage
 * (app-private internal storage) with hard 100 MB (104,857,600 byte) enforcement.
 * Zero video bytes are ever uploaded to the cloud server.
 */
class LocalVideoStorageManager(context: Context) {
    private val appContext = context.applicationContext
    private val videosDir = File(appContext.filesDir, "bd6shorts_videos").apply { mkdirs() }
    private val thumbsDir = File(appContext.filesDir, "bd6shorts_thumbs").apply { mkdirs() }

    fun getVideoFile(localFileName: String): File? {
        if (localFileName.isBlank() || localFileName.contains("/") || localFileName.contains("..")) return null
        val file = File(videosDir, localFileName)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun getThumbnailFile(localFileName: String): File? {
        if (localFileName.isBlank() || localFileName.contains("/") || localFileName.contains("..")) return null
        val thumb = File(thumbsDir, "$localFileName.jpg")
        return if (thumb.exists() && thumb.length() > 0L) thumb else null
    }

    fun deleteLocalVideo(localFileName: String): Boolean {
        if (localFileName.isBlank() || localFileName.contains("/") || localFileName.contains("..")) return false
        val videoDeleted = File(videosDir, localFileName).let { if (it.exists()) it.delete() else true }
        val thumbFile = File(thumbsDir, "$localFileName.jpg")
        if (thumbFile.exists()) thumbFile.delete()
        return videoDeleted
    }

    suspend fun inspectSelectedUriSize(uri: Uri): Long = withContext(Dispatchers.IO) {
        var size = -1L
        try {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        size = cursor.getLong(idx)
                    }
                }
            }
            if (size <= 0L) {
                appContext.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    size = pfd.statSize
                }
            }
        } catch (_: Exception) {
            size = -1L
        }
        size
    }

    fun getUsedBytesSync(): Long =
        (videosDir.listFiles() ?: emptyArray()).filter { it.isFile }.sumOf { it.length() }

    suspend fun importVideoWithLimit(
        uri: Uri,
        fileBaseName: String,
        totalQuotaBytes: Long = DEFAULT_MOBILE_SERVER_QUOTA_GB.toLong() * 1024L * 1024L * 1024L,
        onProgress: (Float) -> Unit = {}
    ): VideoImportResult = withContext(Dispatchers.IO) {
        val reportedSize = inspectSelectedUriSize(uri)
        if (reportedSize > MAX_VIDEO_BYTES) {
            return@withContext VideoImportResult.TooLarge(reportedSize, MAX_VIDEO_BYTES)
        }
        val currentUsedBytes = getUsedBytesSync()
        if (reportedSize > 0L && currentUsedBytes + reportedSize > totalQuotaBytes) {
            return@withContext VideoImportResult.QuotaExceeded(currentUsedBytes, reportedSize, totalQuotaBytes)
        }

        val mimeType = appContext.contentResolver.getType(uri) ?: "video/mp4"
        val ext = when {
            mimeType.contains("webm", ignoreCase = true) -> "webm"
            mimeType.contains("quicktime", ignoreCase = true) || mimeType.contains("mov", ignoreCase = true) -> "mov"
            mimeType.contains("3gpp", ignoreCase = true) -> "3gp"
            else -> "mp4"
        }
        val safeBase = fileBaseName.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(48)
        val fileName = "${safeBase.ifBlank { "short" }}_${System.currentTimeMillis()}.$ext"
        val destFile = File(videosDir, fileName)

        var totalCopied = 0L
        try {
            val input = appContext.contentResolver.openInputStream(uri)
                ?: return@withContext VideoImportResult.Error("Could not open the selected video.")

            input.use { stream ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read == -1) break
                        totalCopied += read
                        // Hard runtime byte guard: reject & delete immediately if > 100 MB or > mobile quota
                        if (totalCopied > MAX_VIDEO_BYTES) {
                            output.flush()
                            destFile.delete()
                            return@withContext VideoImportResult.TooLarge(totalCopied, MAX_VIDEO_BYTES)
                        }
                        if (currentUsedBytes + totalCopied > totalQuotaBytes) {
                            output.flush()
                            destFile.delete()
                            return@withContext VideoImportResult.QuotaExceeded(currentUsedBytes, totalCopied, totalQuotaBytes)
                        }
                        output.write(buffer, 0, read)
                        if (reportedSize > 0L) {
                            onProgress((totalCopied.toFloat() / reportedSize.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }

            if (totalCopied <= 0L) {
                destFile.delete()
                return@withContext VideoImportResult.Error("Selected video file is empty.")
            }

            val (durationMs, thumbFile) = extractMetadataAndThumbnail(destFile, fileName)
            onProgress(1f)
            VideoImportResult.Success(
                ImportedVideo(
                    fileName = fileName,
                    file = destFile,
                    thumbnailFile = thumbFile,
                    sizeBytes = totalCopied,
                    durationMs = durationMs.coerceIn(0L, 600_000L),
                    mimeType = mimeType.take(60)
                )
            )
        } catch (e: Exception) {
            if (destFile.exists()) destFile.delete()
            VideoImportResult.Error(e.localizedMessage ?: "Failed to save video on phone storage.")
        }
    }

    suspend fun importPhotoWithLimit(
        uri: Uri,
        fileBaseName: String,
        totalQuotaBytes: Long = DEFAULT_MOBILE_SERVER_QUOTA_GB.toLong() * 1024L * 1024L * 1024L,
        onProgress: (Float) -> Unit = {}
    ): VideoImportResult = withContext(Dispatchers.IO) {
        val reportedSize = inspectSelectedUriSize(uri)
        if (reportedSize > MAX_VIDEO_BYTES) {
            return@withContext VideoImportResult.TooLarge(reportedSize, MAX_VIDEO_BYTES)
        }
        val currentUsedBytes = getUsedBytesSync()
        if (reportedSize > 0L && currentUsedBytes + reportedSize > totalQuotaBytes) {
            return@withContext VideoImportResult.QuotaExceeded(currentUsedBytes, reportedSize, totalQuotaBytes)
        }

        val mimeType = (appContext.contentResolver.getType(uri) ?: "image/jpeg").let {
            if (it.startsWith("image/", ignoreCase = true)) it else "image/jpeg"
        }
        val ext = when {
            mimeType.contains("png", ignoreCase = true) -> "png"
            mimeType.contains("webp", ignoreCase = true) -> "webp"
            mimeType.contains("gif", ignoreCase = true) -> "gif"
            else -> "jpg"
        }
        val safeBase = fileBaseName.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(48)
        val fileName = "photo_${safeBase.ifBlank { "img" }}_${System.currentTimeMillis()}.$ext"
        val destFile = File(videosDir, fileName)

        var totalCopied = 0L
        try {
            val input = appContext.contentResolver.openInputStream(uri)
                ?: return@withContext VideoImportResult.Error("Could not open the selected photo.")

            input.use { stream ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read == -1) break
                        totalCopied += read
                        if (totalCopied > MAX_VIDEO_BYTES) {
                            output.flush()
                            destFile.delete()
                            return@withContext VideoImportResult.TooLarge(totalCopied, MAX_VIDEO_BYTES)
                        }
                        if (currentUsedBytes + totalCopied > totalQuotaBytes) {
                            output.flush()
                            destFile.delete()
                            return@withContext VideoImportResult.QuotaExceeded(currentUsedBytes, totalCopied, totalQuotaBytes)
                        }
                        output.write(buffer, 0, read)
                        if (reportedSize > 0L) {
                            onProgress((totalCopied.toFloat() / reportedSize.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }

            if (totalCopied <= 0L) {
                destFile.delete()
                return@withContext VideoImportResult.Error("Selected photo file is empty.")
            }

            val thumbFile = createImageThumbnail(destFile, fileName)
            onProgress(1f)
            VideoImportResult.Success(
                ImportedVideo(
                    fileName = fileName,
                    file = destFile,
                    thumbnailFile = thumbFile ?: destFile,
                    sizeBytes = totalCopied,
                    durationMs = 0L,
                    mimeType = mimeType.take(60)
                )
            )
        } catch (e: Exception) {
            if (destFile.exists()) destFile.delete()
            VideoImportResult.Error(e.localizedMessage ?: "Failed to save photo on phone storage.")
        }
    }

    private fun createImageThumbnail(photoFile: File, fileName: String): File? {
        return try {
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(photoFile.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 960 || bounds.outHeight / sample > 960) {
                sample *= 2
            }
            val decoded = android.graphics.BitmapFactory.decodeFile(
                photoFile.absolutePath,
                android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return null
            val scaled = scaleBitmapDown(decoded, 480)
            val out = File(thumbsDir, "$fileName.jpg")
            FileOutputStream(out).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            if (scaled != decoded) scaled.recycle()
            decoded.recycle()
            out
        } catch (_: Exception) {
            null
        }
    }

    private fun extractMetadataAndThumbnail(videoFile: File, fileName: String): Pair<Long, File?> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoFile.absolutePath)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            val thumbFile = if (frame != null) {
                val scaled = scaleBitmapDown(frame, 480)
                val out = File(thumbsDir, "$fileName.jpg")
                FileOutputStream(out).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                }
                if (scaled != frame) scaled.recycle()
                frame.recycle()
                out
            } else {
                null
            }
            duration to thumbFile
        } catch (_: Exception) {
            0L to null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun scaleBitmapDown(source: Bitmap, maxDim: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDim && height <= maxDim) return source
        val ratio = width.toFloat() / height.toFloat()
        val (targetW, targetH) = if (width >= height) {
            maxDim to (maxDim / ratio).toInt().coerceAtLeast(1)
        } else {
            (maxDim * ratio).toInt().coerceAtLeast(1) to maxDim
        }
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    suspend fun getStorageSummary(): DeviceStorageSummary = withContext(Dispatchers.IO) {
        val files = (videosDir.listFiles() ?: emptyArray())
            .filter { it.isFile }
            .sortedByDescending { it.lastModified() }
        val usedBytes = files.sumOf { it.length() }
        val stat = StatFs(appContext.filesDir.absolutePath)
        val freeBytes = stat.availableBytes
        val totalBytes = stat.totalBytes

        DeviceStorageSummary(
            bd6UsedBytes = usedBytes,
            bd6FileCount = files.size,
            deviceFreeBytes = freeBytes,
            deviceTotalBytes = totalBytes,
            localFiles = files.map { file ->
                LocalVideoFileInfo(
                    fileName = file.name,
                    file = file,
                    sizeBytes = file.length(),
                    lastModifiedMs = file.lastModified(),
                    thumbnailFile = getThumbnailFile(file.name)
                )
            }
        )
    }

    companion object {
        fun formatBytes(bytes: Long): String {
            if (bytes < 1024L) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
            val gb = mb / 1024.0
            return String.format(Locale.US, "%.2f GB", gb)
        }

        fun formatDuration(durationMs: Long): String {
            val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
            val mins = totalSeconds / 60L
            val secs = totalSeconds % 60L
            return String.format(Locale.US, "%d:%02d", mins, secs)
        }
    }
}
