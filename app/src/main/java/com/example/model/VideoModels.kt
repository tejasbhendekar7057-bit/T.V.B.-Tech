package com.example.model

import android.graphics.Bitmap

enum class SplitMode {
    BEST_HIGHLIGHTS,
    AUTO_SPLIT,
    CUSTOM_RANGE,
}

enum class HighlightCategory(val label: String) {
    BEST_JOKE("Best Joke"),
    BEST_MOMENT("Best Moment"),
}

data class VideoHighlight(
    val id: String,
    val category: HighlightCategory,
    val title: String,
    val reason: String,
    val startMs: Long,
    val endMs: Long,
    val isSelected: Boolean = true,
    val isSamplePlaceholder: Boolean = true,
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

data class SeekPreviewRequest(
    val positionMs: Long,
    val autoPlay: Boolean = true,
    val label: String? = null,
    val requestId: Long = System.nanoTime(),
)

data class UploadedVideoInfo(
    val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val timelineFrames: List<Bitmap> = emptyList(),
)

data class PlannedSegment(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val label: String? = null,
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

data class CutClip(
    val id: String,
    val index: Int,
    val title: String,
    val sourceVideoName: String,
    val filePath: String,
    val thumbnailPath: String?,
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long,
    val sizeBytes: Long,
    val createdAtMs: Long,
    val isDownloaded: Boolean = false,
    val downloadedUriString: String? = null,
)

data class CuttingProgress(
    val isCutting: Boolean = false,
    val currentClipIndex: Int = 0,
    val totalClips: Int = 0,
    val currentClipPercent: Int = 0,
    val overallPercent: Int = 0,
    val statusText: String = "",
)

data class ClipCutUiState(
    val uploadedVideo: UploadedVideoInfo? = null,
    val isInspectingVideo: Boolean = false,
    val splitMode: SplitMode = SplitMode.BEST_HIGHLIGHTS,
    val targetDurationSec: Int = 75, // 1.25 min default (range 60s..90s = 1.0..1.5 min)
    val customStartMs: Long = 0L,
    val absorbShortTail: Boolean = true,
    val highlights: List<VideoHighlight> = emptyList(),
    val isAnalyzingHighlights: Boolean = false,
    val highlightsNotice: String? = null,
    val plannedSegments: List<PlannedSegment> = emptyList(),
    val cuttingProgress: CuttingProgress = CuttingProgress(),
    val cutClips: List<CutClip> = emptyList(),
    val downloadingClipIds: Set<String> = emptySet(),
    val isDownloadingAll: Boolean = false,
    val previewingClip: CutClip? = null,
    val seekPreviewRequest: SeekPreviewRequest? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)
