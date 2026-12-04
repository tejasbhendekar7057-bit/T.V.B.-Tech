package com.example

import com.example.data.PlaceholderHighlightRepository
import com.example.domain.SegmentCalculator
import com.example.model.HighlightCategory
import com.example.model.SplitMode
import com.example.model.UploadedVideoInfo
import com.example.model.VideoHighlight
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SegmentCalculatorTest {

    @Test
    fun `clampTargetSeconds enforces 1 to 1_5 minute range`() {
        assertEquals(60, SegmentCalculator.clampTargetSeconds(20))
        assertEquals(60, SegmentCalculator.clampTargetSeconds(60))
        assertEquals(75, SegmentCalculator.clampTargetSeconds(75))
        assertEquals(90, SegmentCalculator.clampTargetSeconds(90))
        assertEquals(90, SegmentCalculator.clampTargetSeconds(180))
    }

    @Test
    fun `autoSplit splits 3 minute video into 3 equal 60s clips`() {
        val segments = SegmentCalculator.computePlannedSegments(
            videoDurationMs = 180_000L,
            targetSeconds = 60,
            mode = SplitMode.AUTO_SPLIT,
        )
        assertEquals(3, segments.size)
        assertEquals(0L, segments[0].startMs)
        assertEquals(60_000L, segments[0].endMs)
        assertEquals(60_000L, segments[1].startMs)
        assertEquals(120_000L, segments[1].endMs)
        assertEquals(120_000L, segments[2].startMs)
        assertEquals(180_000L, segments[2].endMs)
    }

    @Test
    fun `autoSplit absorbs short tail when combined length stays under 90s`() {
        val segments = SegmentCalculator.computePlannedSegments(
            videoDurationMs = 160_000L,
            targetSeconds = 75,
            mode = SplitMode.AUTO_SPLIT,
            absorbShortTail = true,
        )
        assertEquals(2, segments.size)
        assertEquals(75_000L, segments[0].durationMs)
        assertEquals(85_000L, segments[1].durationMs)
        assertTrue(segments[1].durationMs <= 90_000L)
    }

    @Test
    fun `autoSplit keeps separate tail if absorbing would exceed 90s`() {
        val segments = SegmentCalculator.computePlannedSegments(
            videoDurationMs = 190_000L,
            targetSeconds = 90,
            mode = SplitMode.AUTO_SPLIT,
            absorbShortTail = true,
        )
        assertEquals(3, segments.size)
        assertEquals(90_000L, segments[0].durationMs)
        assertEquals(90_000L, segments[1].durationMs)
        assertEquals(10_000L, segments[2].durationMs)
    }

    @Test
    fun `customRange clamps start position to video end`() {
        val segments = SegmentCalculator.computePlannedSegments(
            videoDurationMs = 200_000L,
            targetSeconds = 90,
            mode = SplitMode.CUSTOM_RANGE,
            customStartMs = 180_000L,
        )
        assertEquals(1, segments.size)
        assertEquals(110_000L, segments[0].startMs)
        assertEquals(200_000L, segments[0].endMs)
        assertEquals(90_000L, segments[0].durationMs)
    }

    @Test
    fun `bestHighlights builds segments only from selected highlights`() {
        val highlights = listOf(
            VideoHighlight(
                id = "h1",
                category = HighlightCategory.BEST_JOKE,
                title = "Best Joke #1 (Sample)",
                reason = "Punchline",
                startMs = 20_000L,
                endMs = 95_000L,
                isSelected = true,
            ),
            VideoHighlight(
                id = "h2",
                category = HighlightCategory.BEST_MOMENT,
                title = "Best Moment #2 (Sample)",
                reason = "Reaction",
                startMs = 120_000L,
                endMs = 195_000L,
                isSelected = false,
            ),
        )
        val segments = SegmentCalculator.computePlannedSegments(
            videoDurationMs = 240_000L,
            targetSeconds = 75,
            mode = SplitMode.BEST_HIGHLIGHTS,
            highlights = highlights,
        )
        assertEquals(1, segments.size)
        assertEquals("Best Joke #1 (Sample)", segments[0].label)
        assertEquals(20_000L, segments[0].startMs)
        assertEquals(95_000L, segments[0].endMs)
    }

    @Test
    fun `placeholderHighlightRepository returns sample highlights within bounds and notice`() = runTest {
        val repo = PlaceholderHighlightRepository()
        val video = UploadedVideoInfo(
            uriString = "content://test/video.mp4",
            displayName = "standup.mp4",
            durationMs = 300_000L,
            width = 1920,
            height = 1080,
            sizeBytes = 50_000_000L,
        )
        val result = repo.analyzeBestMomentsAndJokes(video, targetClipDurationSec = 75)
        assertEquals(3, result.highlights.size)
        assertNotNull(result.noticeMessage)
        result.highlights.forEach { item ->
            assertTrue(item.isSamplePlaceholder)
            assertTrue(item.startMs >= 0L)
            assertTrue(item.endMs <= video.durationMs)
            assertEquals(75_000L, item.durationMs)
        }
    }

    @Test
    fun `formatDuration formats mm_ss and hh_mm_ss properly`() {
        assertEquals("01:15", SegmentCalculator.formatDuration(75_000L))
        assertEquals("01:30", SegmentCalculator.formatDuration(90_000L))
        assertEquals("1:05:02", SegmentCalculator.formatDuration(3_902_000L))
    }
}
