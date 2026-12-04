package com.example.domain

import com.example.model.PlannedSegment
import com.example.model.SplitMode
import com.example.model.VideoHighlight
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

object SegmentCalculator {
    const val MIN_CLIP_SECONDS = 60
    const val MAX_CLIP_SECONDS = 90
    const val DEFAULT_CLIP_SECONDS = 75
    private const val SHORT_TAIL_THRESHOLD_MS = 15_000L

    fun clampTargetSeconds(seconds: Int): Int =
        seconds.coerceIn(MIN_CLIP_SECONDS, MAX_CLIP_SECONDS)

    fun computePlannedSegments(
        videoDurationMs: Long,
        targetSeconds: Int,
        mode: SplitMode,
        customStartMs: Long = 0L,
        absorbShortTail: Boolean = true,
        highlights: List<VideoHighlight> = emptyList(),
    ): List<PlannedSegment> {
        if (videoDurationMs <= 0L) return emptyList()

        val clampedTargetMs = clampTargetSeconds(targetSeconds) * 1_000L
        val maxClipMs = MAX_CLIP_SECONDS * 1_000L

        if (mode == SplitMode.BEST_HIGHLIGHTS) {
            return highlights
                .filter { it.isSelected }
                .mapIndexedNotNull { idx, item ->
                    val safeStart = item.startMs.coerceIn(0L, (videoDurationMs - 1_000L).coerceAtLeast(0L))
                    val safeEnd = item.endMs.coerceIn(safeStart + 1_000L, videoDurationMs)
                    if (safeEnd <= safeStart) null
                    else PlannedSegment(
                        index = idx + 1,
                        startMs = safeStart,
                        endMs = safeEnd,
                        label = item.title,
                    )
                }
        }

        if (videoDurationMs <= clampedTargetMs) {
            return listOf(
                PlannedSegment(
                    index = 1,
                    startMs = 0L,
                    endMs = videoDurationMs,
                )
            )
        }

        return when (mode) {
            SplitMode.BEST_HIGHLIGHTS -> emptyList()

            SplitMode.CUSTOM_RANGE -> {
                val maxStart = (videoDurationMs - clampedTargetMs).coerceAtLeast(0L)
                val safeStart = customStartMs.coerceIn(0L, maxStart)
                val safeEnd = min(safeStart + clampedTargetMs, videoDurationMs)
                listOf(
                    PlannedSegment(
                        index = 1,
                        startMs = safeStart,
                        endMs = safeEnd,
                    )
                )
            }

            SplitMode.AUTO_SPLIT -> {
                val segments = mutableListOf<PlannedSegment>()
                var cursor = 0L
                var index = 1
                while (cursor < videoDurationMs) {
                    val remaining = videoDurationMs - cursor
                    if (absorbShortTail &&
                        segments.isNotEmpty() &&
                        remaining < SHORT_TAIL_THRESHOLD_MS &&
                        segments.last().durationMs + remaining <= maxClipMs
                    ) {
                        val last = segments.removeAt(segments.lastIndex)
                        segments.add(last.copy(endMs = videoDurationMs))
                        break
                    }
                    val end = min(cursor + clampedTargetMs, videoDurationMs)
                    segments.add(
                        PlannedSegment(
                            index = index,
                            startMs = cursor,
                            endMs = end,
                        )
                    )
                    cursor = end
                    index++
                }
                segments
            }
        }
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatMinutesLabel(seconds: Int): String {
        val clamped = clampTargetSeconds(seconds)
        val mins = clamped / 60
        val remSecs = clamped % 60
        val decimalMinutes = ((clamped / 60.0) * 100.0).roundToInt() / 100.0
        return String.format(Locale.US, "%d:%02d (%.2f min)", mins, remSecs, decimalMinutes)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        }
    }
}
