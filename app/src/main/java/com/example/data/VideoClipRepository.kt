package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.domain.SegmentCalculator
import com.example.model.CutClip
import com.example.model.CuttingProgress
import com.example.model.PlannedSegment
import com.example.model.UploadedVideoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class VideoClipRepository(private val context: Context) {

    private val clipsDir: File by lazy {
        File(context.filesDir, "clips").apply { mkdirs() }
    }

    private val thumbsDir: File by lazy {
        File(context.filesDir, "thumbs").apply { mkdirs() }
    }

    private val indexFile: File by lazy {
        File(context.filesDir, "clips_index.json")
    }

    suspend fun inspectVideo(uri: Uri): UploadedVideoInfo = withContext(Dispatchers.IO) {
        val scheme = uri.scheme?.lowercase()
        val isRemoteUrl = scheme == "https" || scheme == "http"
        val (displayName, sizeBytes) = if (isRemoteUrl) {
            val pathName = uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.takeIf { it.isNotBlank() }
                ?: "Linked_Video.mp4"
            pathName to 0L
        } else {
            queryDisplayNameAndSize(uri)
        }
        val retriever = MediaMetadataRetriever()
        try {
            if (isRemoteUrl) {
                retriever.setDataSource(uri.toString(), emptyMap())
            } else {
                retriever.setDataSource(context, uri)
            }
            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
            val rawWidth = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
                ?: 0
            val rawHeight = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
                ?: 0
            val rotation = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull()
                ?: 0

            val (width, height) = if (rotation == 90 || rotation == 270) {
                rawHeight to rawWidth
            } else {
                rawWidth to rawHeight
            }

            val frames = extractTimelineFrames(retriever, durationMs, count = if (isRemoteUrl) 5 else 8)

            UploadedVideoInfo(
                uriString = uri.toString(),
                displayName = displayName,
                durationMs = durationMs,
                width = width,
                height = height,
                sizeBytes = sizeBytes,
                timelineFrames = frames,
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun queryDisplayNameAndSize(uri: Uri): Pair<String, Long> {
        var name = "Uploaded_Video.mp4"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        return name to size
    }

    private fun extractTimelineFrames(
        retriever: MediaMetadataRetriever,
        durationMs: Long,
        count: Int,
    ): List<Bitmap> {
        if (durationMs <= 0L || count <= 0) return emptyList()
        val frames = mutableListOf<Bitmap>()
        for (i in 0 until count) {
            val fraction = if (count == 1) 0.5 else (i + 0.5) / count.toDouble()
            val timeUs = (durationMs * 1000.0 * fraction).toLong().coerceAtLeast(0L)
            val bitmap = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        240,
                        135,
                    )
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?.let { raw ->
                            val scaled = Bitmap.createScaledBitmap(raw, 240, 135, true)
                            if (scaled !== raw) raw.recycle()
                            scaled
                        }
                }
            }.getOrNull()
            if (bitmap != null) {
                frames.add(bitmap)
            }
        }
        return frames
    }

    suspend fun cutSegments(
        sourceUri: Uri,
        sourceName: String,
        segments: List<PlannedSegment>,
        onProgress: (CuttingProgress) -> Unit,
    ): List<CutClip> {
        val createdClips = mutableListOf<CutClip>()
        val cleanBaseName = sourceName.substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .take(28)
            .ifBlank { "ClipCut" }

        val total = segments.size
        for ((idx, segment) in segments.withIndex()) {
            val clipId = UUID.randomUUID().toString()
            val fileName = "${cleanBaseName}_part${segment.index}_${clipId.take(6)}.mp4"
            val outputFile = File(clipsDir, fileName)

            onProgress(
                CuttingProgress(
                    isCutting = true,
                    currentClipIndex = idx + 1,
                    totalClips = total,
                    currentClipPercent = 0,
                    overallPercent = ((idx * 100) / total).coerceIn(0, 99),
                    statusText = "Cutting clip ${idx + 1} of $total (${SegmentCalculator.formatDuration(segment.startMs)} – ${SegmentCalculator.formatDuration(segment.endMs)})",
                )
            )

            exportSingleClipWithTransformer(
                sourceUri = sourceUri,
                startMs = segment.startMs,
                endMs = segment.endMs,
                outputFile = outputFile,
                onClipPercent = { percent ->
                    val overall = (((idx * 100) + percent) / total).coerceIn(0, 99)
                    onProgress(
                        CuttingProgress(
                            isCutting = true,
                            currentClipIndex = idx + 1,
                            totalClips = total,
                            currentClipPercent = percent,
                            overallPercent = overall,
                            statusText = "Cutting clip ${idx + 1} of $total · $percent%",
                        )
                    )
                },
            )

            val thumbPath = generateClipThumbnail(outputFile, clipId)
            val actualDurationMs = readClipDurationMs(outputFile).takeIf { it > 0L } ?: segment.durationMs
            val clipLabel = segment.label?.takeIf { it.isNotBlank() }
                ?: "Clip ${segment.index.toString().padStart(2, '0')}"
            val clip = CutClip(
                id = clipId,
                index = segment.index,
                title = "$clipLabel · ${SegmentCalculator.formatDuration(actualDurationMs)}",
                sourceVideoName = sourceName,
                filePath = outputFile.absolutePath,
                thumbnailPath = thumbPath,
                startMs = segment.startMs,
                endMs = segment.endMs,
                durationMs = actualDurationMs,
                sizeBytes = outputFile.length(),
                createdAtMs = System.currentTimeMillis(),
                isDownloaded = false,
            )
            createdClips.add(clip)
        }

        val existing = loadSavedClips()
        val combined = createdClips + existing
        saveClipsIndex(combined)

        onProgress(
            CuttingProgress(
                isCutting = false,
                currentClipIndex = total,
                totalClips = total,
                currentClipPercent = 100,
                overallPercent = 100,
                statusText = "Finished cutting $total clip${if (total == 1) "" else "s"}",
            )
        )
        return createdClips
    }

    @OptIn(UnstableApi::class)
    private suspend fun exportSingleClipWithTransformer(
        sourceUri: Uri,
        startMs: Long,
        endMs: Long,
        outputFile: File,
        onClipPercent: (Int) -> Unit,
    ) = withContext(Dispatchers.Main) {
        if (outputFile.exists()) outputFile.delete()

        suspendCancellableCoroutine<Unit> { continuation ->
            val mediaItem = MediaItem.Builder()
                .setUri(sourceUri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(startMs)
                        .setEndPositionMs(endMs)
                        .build()
                )
                .build()

            val editedMediaItem = EditedMediaItem.Builder(mediaItem).build()
            val mainHandler = Handler(Looper.getMainLooper())
            var finished = false
            lateinit var transformer: Transformer

            val progressRunnable = object : Runnable {
                val progressHolder = ProgressHolder()
                override fun run() {
                    if (finished || !continuation.isActive) return
                    val state = transformer.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onClipPercent(progressHolder.progress.coerceIn(0, 100))
                    }
                    if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                        mainHandler.postDelayed(this, 250L)
                    }
                }
            }

            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    finished = true
                    mainHandler.removeCallbacks(progressRunnable)
                    onClipPercent(100)
                    if (continuation.isActive) {
                        continuation.resume(Unit)
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException,
                ) {
                    finished = true
                    mainHandler.removeCallbacks(progressRunnable)
                    outputFile.delete()
                    if (continuation.isActive) {
                        continuation.resumeWithException(exportException)
                    }
                }
            }

            transformer = Transformer.Builder(context)
                .addListener(listener)
                .build()

            continuation.invokeOnCancellation {
                finished = true
                mainHandler.removeCallbacks(progressRunnable)
                mainHandler.post {
                    runCatching { transformer.cancel() }
                    outputFile.delete()
                }
            }

            transformer.start(editedMediaItem, outputFile.absolutePath)
            mainHandler.postDelayed(progressRunnable, 200L)
        }
    }

    private suspend fun generateClipThumbnail(videoFile: File, clipId: String): String? =
        withContext(Dispatchers.IO) {
            if (!videoFile.exists()) return@withContext null
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(videoFile.absolutePath)
                val bitmap = retriever.getFrameAtTime(
                    500_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                ) ?: retriever.getFrameAtTime(0L)
                bitmap?.let { bmp ->
                    val thumbFile = File(thumbsDir, "thumb_$clipId.jpg")
                    FileOutputStream(thumbFile).use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 84, out)
                    }
                    bmp.recycle()
                    thumbFile.absolutePath
                }
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

    private suspend fun readClipDurationMs(videoFile: File): Long = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoFile.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun downloadClipToDevice(clip: CutClip): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = File(clip.filePath)
            require(sourceFile.exists() && sourceFile.length() > 0L) {
                "Clip file is no longer available on device."
            }

            val sanitizedTitle = clip.title
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .trim('_')
                .ifBlank { "ClipCut_${clip.index}" }
            val exportFileName = "${sanitizedTitle}_${clip.id.take(4)}.mp4"

            val savedUriString: String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, exportFileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_MOVIES}/ClipCut",
                    )
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val itemUri = resolver.insert(collection, values)
                    ?: error("Unable to create entry in Movies/ClipCut")

                try {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        FileInputStream(sourceFile).use { input ->
                            input.copyTo(out, bufferSize = 64 * 1024)
                        }
                    } ?: error("Unable to open output stream for clip download")

                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                    itemUri.toString()
                } catch (t: Throwable) {
                    resolver.delete(itemUri, null, null)
                    throw t
                }
            } else {
                val targetDir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_MOVIES),
                    "ClipCut",
                ).apply { mkdirs() }
                val destFile = File(targetDir, exportFileName)
                FileInputStream(sourceFile).use { input ->
                    FileOutputStream(destFile).use { out ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(destFile.absolutePath),
                    arrayOf("video/mp4"),
                    null,
                )
                Uri.fromFile(destFile).toString()
            }

            val updatedList = loadSavedClips().map { existing ->
                if (existing.id == clip.id) {
                    existing.copy(isDownloaded = true, downloadedUriString = savedUriString)
                } else {
                    existing
                }
            }
            saveClipsIndex(updatedList)
            savedUriString
        }
    }

    fun getShareUri(clip: CutClip): Uri {
        val file = File(clip.filePath)
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }

    suspend fun loadSavedClips(): List<CutClip> = withContext(Dispatchers.IO) {
        if (!indexFile.exists()) return@withContext emptyList()
        runCatching {
            val raw = indexFile.readText()
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val filePath = obj.getString("filePath")
                    val file = File(filePath)
                    if (file.exists() && file.length() > 0L) {
                        add(
                            CutClip(
                                id = obj.getString("id"),
                                index = obj.getInt("index"),
                                title = obj.getString("title"),
                                sourceVideoName = obj.optString("sourceVideoName", "Video"),
                                filePath = filePath,
                                thumbnailPath = obj.optString("thumbnailPath").takeIf { it.isNotBlank() && File(it).exists() },
                                startMs = obj.getLong("startMs"),
                                endMs = obj.getLong("endMs"),
                                durationMs = obj.getLong("durationMs"),
                                sizeBytes = file.length(),
                                createdAtMs = obj.getLong("createdAtMs"),
                                isDownloaded = obj.optBoolean("isDownloaded", false),
                                downloadedUriString = obj.optString("downloadedUriString").takeIf { it.isNotBlank() },
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun deleteClip(clipId: String): List<CutClip> = withContext(Dispatchers.IO) {
        val current = loadSavedClips()
        val target = current.find { it.id == clipId }
        if (target != null) {
            File(target.filePath).delete()
            target.thumbnailPath?.let { File(it).delete() }
        }
        val remaining = current.filterNot { it.id == clipId }
        saveClipsIndex(remaining)
        remaining
    }

    private suspend fun saveClipsIndex(clips: List<CutClip>) = withContext(Dispatchers.IO) {
        val array = JSONArray()
        clips.forEach { clip ->
            array.put(
                JSONObject().apply {
                    put("id", clip.id)
                    put("index", clip.index)
                    put("title", clip.title)
                    put("sourceVideoName", clip.sourceVideoName)
                    put("filePath", clip.filePath)
                    put("thumbnailPath", clip.thumbnailPath ?: "")
                    put("startMs", clip.startMs)
                    put("endMs", clip.endMs)
                    put("durationMs", clip.durationMs)
                    put("sizeBytes", clip.sizeBytes)
                    put("createdAtMs", clip.createdAtMs)
                    put("isDownloaded", clip.isDownloaded)
                    put("downloadedUriString", clip.downloadedUriString ?: "")
                }
            )
        }
        indexFile.writeText(array.toString())
    }
}
