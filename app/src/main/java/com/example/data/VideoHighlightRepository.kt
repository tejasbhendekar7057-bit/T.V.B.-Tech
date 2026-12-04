package com.example.data

import com.example.domain.SegmentCalculator
import com.example.model.HighlightCategory
import com.example.model.UploadedVideoInfo
import com.example.model.VideoHighlight
import kotlinx.coroutines.delay
import kotlin.math.min

data class HighlightAnalysisResult(
    val highlights: List<VideoHighlight>,
    val noticeMessage: String?,
)

interface VideoHighlightRepository {
    suspend fun analyzeBestMomentsAndJokes(
        video: UploadedVideoInfo,
        targetClipDurationSec: Int,
    ): HighlightAnalysisResult
}

/**
 * Placeholder implementation used when Firebase AI Logic is not enabled.
 * Produces clearly labeled sample 1:00–1:30 highlight windows across the uploaded video's duration.
 */
class PlaceholderHighlightRepository : VideoHighlightRepository {

    override suspend fun analyzeBestMomentsAndJokes(
        video: UploadedVideoInfo,
        targetClipDurationSec: Int,
    ): HighlightAnalysisResult {
        delay(250L)

        val durationMs = video.durationMs
        if (durationMs <= 0L) {
            return HighlightAnalysisResult(
                highlights = emptyList(),
                noticeMessage = FIREBASE_REQUIRED_NOTICE,
            )
        }

        val clipLengthMs = SegmentCalculator.clampTargetSeconds(targetClipDurationSec) * 1_000L

        if (durationMs <= clipLengthMs) {
            val single = VideoHighlight(
                id = "sample_highlight_1",
                category = HighlightCategory.BEST_MOMENT,
                title = "Best Moment #1 (Sample)",
                reason = "Sample highlight covering full clip (${SegmentCalculator.formatDuration(durationMs)}). Enable Firebase AI Logic to detect real jokes and moments.",
                startMs = 0L,
                endMs = durationMs,
                isSelected = true,
                isSamplePlaceholder = true,
            )
            return HighlightAnalysisResult(
                highlights = listOf(single),
                noticeMessage = FIREBASE_REQUIRED_NOTICE,
            )
        }

        val maxStartMs = (durationMs - clipLengthMs).coerceAtLeast(0L)
        val anchorFractions = when {
            durationMs >= clipLengthMs * 3 -> listOf(0.15, 0.50, 0.82)
            durationMs >= clipLengthMs * 2 -> listOf(0.12, 0.72)
            else -> listOf(0.25)
        }

        val templates = listOf(
            HighlightCategory.BEST_JOKE to ("Best Joke #1 (Sample)" to "Sample comedy & punchline window. Connect Firebase AI Logic for real joke detection."),
            HighlightCategory.BEST_MOMENT to ("Best Moment #2 (Sample)" to "Sample peak action & reaction window. Connect Firebase AI Logic for real moment analysis."),
            HighlightCategory.BEST_JOKE to ("Best Joke #3 (Sample)" to "Sample funny closing callback window. Connect Firebase AI Logic for real joke detection."),
        )

        val picks = anchorFractions.mapIndexed { idx, fraction ->
            val start = (maxStartMs * fraction).toLong().coerceIn(0L, maxStartMs)
            val end = min(start + clipLengthMs, durationMs)
            val (category, copy) = templates[idx % templates.size]
            VideoHighlight(
                id = "sample_highlight_${idx + 1}",
                category = category,
                title = copy.first,
                reason = copy.second,
                startMs = start,
                endMs = end,
                isSelected = true,
                isSamplePlaceholder = true,
            )
        }

        return HighlightAnalysisResult(
            highlights = picks,
            noticeMessage = FIREBASE_REQUIRED_NOTICE,
        )
    }

    companion object {
        const val FIREBASE_REQUIRED_NOTICE =
            "AI Best-Moment & Joke detection requires Firebase AI Logic. Showing sample highlight windows you can preview and cut now."
    }
}
