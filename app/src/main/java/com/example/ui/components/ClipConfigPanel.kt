package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.SegmentCalculator
import com.example.model.CuttingProgress
import com.example.model.HighlightCategory
import com.example.model.PlannedSegment
import com.example.model.SplitMode
import com.example.model.UploadedVideoInfo
import com.example.model.VideoHighlight
import kotlin.math.roundToInt

@Composable
fun ClipConfigPanel(
    video: UploadedVideoInfo,
    splitMode: SplitMode,
    targetDurationSec: Int,
    customStartMs: Long,
    absorbShortTail: Boolean,
    highlights: List<VideoHighlight>,
    isAnalyzingHighlights: Boolean,
    highlightsNotice: String?,
    plannedSegments: List<PlannedSegment>,
    cuttingProgress: CuttingProgress,
    onSplitModeChanged: (SplitMode) -> Unit,
    onTargetDurationChanged: (Int) -> Unit,
    onCustomStartChanged: (Long) -> Unit,
    onPreviewTimestamp: (Long, String?) -> Unit,
    onAbsorbShortTailChanged: (Boolean) -> Unit,
    onToggleHighlight: (String) -> Unit,
    onReanalyzeHighlights: () -> Unit,
    onStartCutting: () -> Unit,
    onCancelCutting: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCutting = cuttingProgress.isCutting

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 3-way Mode Switcher: Best Moments & Jokes | Auto-Split | Custom
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = splitMode == SplitMode.BEST_HIGHLIGHTS,
                    onClick = { if (!isCutting) onSplitModeChanged(SplitMode.BEST_HIGHLIGHTS) },
                    enabled = !isCutting,
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.testTag("mode_best_highlights_button"),
                ) {
                    Text(
                        text = "Best Cuts",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SegmentedButton(
                    selected = splitMode == SplitMode.AUTO_SPLIT,
                    onClick = { if (!isCutting) onSplitModeChanged(SplitMode.AUTO_SPLIT) },
                    enabled = !isCutting,
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesomeMotion,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.testTag("mode_auto_split_button"),
                ) {
                    Text(
                        text = stringResource(R.string.mode_auto_split),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SegmentedButton(
                    selected = splitMode == SplitMode.CUSTOM_RANGE,
                    onClick = { if (!isCutting) onSplitModeChanged(SplitMode.CUSTOM_RANGE) },
                    enabled = !isCutting,
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.testTag("mode_custom_range_button"),
                ) {
                    Text(
                        text = stringResource(R.string.mode_custom_range),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 1:00 to 1:30 Duration Controls
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.clip_duration_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = SegmentCalculator.formatMinutesLabel(targetDurationSec),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }

                Slider(
                    value = targetDurationSec.toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(
                            SegmentCalculator.MIN_CLIP_SECONDS,
                            SegmentCalculator.MAX_CLIP_SECONDS,
                        )
                        onTargetDurationChanged(snapped)
                    },
                    valueRange = SegmentCalculator.MIN_CLIP_SECONDS.toFloat()..SegmentCalculator.MAX_CLIP_SECONDS.toFloat(),
                    steps = 5,
                    enabled = !isCutting,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier.testTag("duration_slider"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        60 to "1.0 min (1:00)",
                        75 to "1.25 min (1:15)",
                        90 to "1.5 min (1:30)",
                    ).forEach { (sec, label) ->
                        FilterChip(
                            selected = targetDurationSec == sec,
                            onClick = { if (!isCutting) onTargetDurationChanged(sec) },
                            enabled = !isCutting,
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preset_${sec}_chip"),
                        )
                    }
                }
            }

            // Filmstrip Timeline Map
            FilmstripTimelineMap(
                video = video,
                plannedSegments = plannedSegments,
                splitMode = splitMode,
                onSegmentTap = { segment -> onPreviewTimestamp(segment.startMs, segment.label) },
            )

            // Best Moments & Jokes Highlight Picker
            AnimatedVisibility(visible = splitMode == SplitMode.BEST_HIGHLIGHTS) {
                BestHighlightsSection(
                    highlights = highlights,
                    isAnalyzing = isAnalyzingHighlights,
                    notice = highlightsNotice,
                    isCutting = isCutting,
                    onToggleHighlight = onToggleHighlight,
                    onPreviewHighlight = { highlight ->
                        onPreviewTimestamp(highlight.startMs, highlight.title)
                    },
                    onReanalyze = onReanalyzeHighlights,
                )
            }

            // Custom Range Start Scrubber (when CUSTOM_RANGE)
            AnimatedVisibility(visible = splitMode == SplitMode.CUSTOM_RANGE && video.durationMs > targetDurationSec * 1_000L) {
                val maxStartMs = (video.durationMs - targetDurationSec * 1_000L).coerceAtLeast(1L)
                val activeSegment = plannedSegments.firstOrNull()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Clip Window Position",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (activeSegment != null) {
                            Text(
                                text = "${SegmentCalculator.formatDuration(activeSegment.startMs)} → ${SegmentCalculator.formatDuration(activeSegment.endMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                    Slider(
                        value = (customStartMs.toFloat() / maxStartMs.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { fraction ->
                            val newStart = (fraction * maxStartMs).toLong()
                            onCustomStartChanged(newStart)
                            onPreviewTimestamp(newStart, "Custom Window")
                        },
                        enabled = !isCutting,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.secondary,
                        ),
                        modifier = Modifier.testTag("custom_window_slider"),
                    )
                }
            }

            // Auto-Split Options
            if (splitMode == SplitMode.AUTO_SPLIT && video.durationMs > targetDurationSec * 1_000L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Merge short tail (<15s)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Avoids tiny leftover ending clips when under 1:30 total",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = absorbShortTail,
                        onCheckedChange = { if (!isCutting) onAbsorbShortTailChanged(it) },
                        enabled = !isCutting,
                        modifier = Modifier.testTag("absorb_tail_switch"),
                    )
                }
            }

            // Planned segment chips row (for Auto-Split and Custom)
            if (splitMode != SplitMode.BEST_HIGHLIGHTS && plannedSegments.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    plannedSegments.forEach { seg ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.clickable {
                                onPreviewTimestamp(seg.startMs, "Clip #${seg.index}")
                            },
                        ) {
                            Text(
                                text = "#${seg.index}  ${SegmentCalculator.formatDuration(seg.startMs)}–${SegmentCalculator.formatDuration(seg.endMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // Action Area: Cutting Progress or Cut CTA
            if (isCutting) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = cuttingProgress.statusText.ifBlank { "Cutting video…" },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${cuttingProgress.overallPercent}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (cuttingProgress.overallPercent / 100f).coerceIn(0f, 1f) },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                        )
                        OutlinedButton(
                            onClick = onCancelCutting,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .align(Alignment.End)
                                .testTag("cancel_cutting_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.cancel_cutting))
                        }
                    }
                }
            } else {
                val clipCount = plannedSegments.size
                val ctaText = when {
                    splitMode == SplitMode.BEST_HIGHLIGHTS -> {
                        if (clipCount == 0) "Select at least 1 highlight"
                        else "Cut $clipCount Best Moment / Joke Clip${if (clipCount == 1) "" else "s"}"
                    }
                    splitMode == SplitMode.CUSTOM_RANGE || clipCount == 1 -> stringResource(R.string.cut_single_clip_cta)
                    else -> "Cut $clipCount Clips (${SegmentCalculator.formatDuration(targetDurationSec * 1_000L)} each)"
                }
                Button(
                    onClick = onStartCutting,
                    enabled = clipCount > 0 && !isAnalyzingHighlights,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 15.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("cut_clips_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCut,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = ctaText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun BestHighlightsSection(
    highlights: List<VideoHighlight>,
    isAnalyzing: Boolean,
    notice: String?,
    isCutting: Boolean,
    onToggleHighlight: (String) -> Unit,
    onPreviewHighlight: (VideoHighlight) -> Unit,
    onReanalyze: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Best Moments & Best Jokes",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(
                onClick = onReanalyze,
                enabled = !isAnalyzing && !isCutting,
                modifier = Modifier.testTag("reanalyze_highlights_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Refresh")
            }
        }

        if (!notice.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("firebase_ai_notice_banner"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
        }

        if (isAnalyzing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Finding best moments & jokes…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            highlights.forEachIndexed { idx, highlight ->
                val isJoke = highlight.category == HighlightCategory.BEST_JOKE
                val accentColor = if (isJoke) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
                val containerColor = if (highlight.isSelected) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = containerColor,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (highlight.isSelected) accentColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isCutting) { onToggleHighlight(highlight.id) }
                        .testTag("highlight_card_${idx + 1}"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = highlight.isSelected,
                                onCheckedChange = { if (!isCutting) onToggleHighlight(highlight.id) },
                                enabled = !isCutting,
                                modifier = Modifier.testTag("highlight_checkbox_${idx + 1}"),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = accentColor.copy(alpha = 0.18f),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (isJoke) Icons.Rounded.SentimentVerySatisfied else Icons.Rounded.Whatshot,
                                                contentDescription = null,
                                                tint = accentColor,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = highlight.category.label.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accentColor,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${SegmentCalculator.formatDuration(highlight.startMs)} → ${SegmentCalculator.formatDuration(highlight.endMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = highlight.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                            TextButton(
                                onClick = { onPreviewHighlight(highlight) },
                                modifier = Modifier.testTag("preview_highlight_button_${idx + 1}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Preview")
                            }
                        }
                        Text(
                            text = highlight.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 12.dp, end = 6.dp, bottom = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilmstripTimelineMap(
    video: UploadedVideoInfo,
    plannedSegments: List<PlannedSegment>,
    splitMode: SplitMode,
    onSegmentTap: (PlannedSegment) -> Unit,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val frameBitmaps = remember(video.uriString, video.timelineFrames) {
        video.timelineFrames.map { it.asImageBitmap() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Timeline Slice Map",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .clickable(enabled = plannedSegments.isNotEmpty()) {
                    plannedSegments.firstOrNull()?.let(onSegmentTap)
                },
        ) {
            if (frameBitmaps.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxSize()) {
                    frameBitmaps.forEach { img ->
                        Image(
                            bitmap = img,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val totalMs = video.durationMs.coerceAtLeast(1L).toFloat()
                when (splitMode) {
                    SplitMode.BEST_HIGHLIGHTS -> {
                        drawRect(
                            color = Color.Black.copy(alpha = 0.55f),
                            topLeft = Offset.Zero,
                            size = size,
                        )
                        plannedSegments.forEach { seg ->
                            val leftX = (seg.startMs / totalMs) * size.width
                            val rightX = (seg.endMs / totalMs) * size.width
                            val width = (rightX - leftX).coerceAtLeast(3f)
                            drawRect(
                                color = primaryColor.copy(alpha = 0.28f),
                                topLeft = Offset(leftX, 0f),
                                size = Size(width, size.height),
                            )
                            drawLine(
                                color = primaryColor,
                                start = Offset(leftX, 0f),
                                end = Offset(leftX, size.height),
                                strokeWidth = 2.5.dp.toPx(),
                            )
                            drawLine(
                                color = primaryColor,
                                start = Offset(rightX, 0f),
                                end = Offset(rightX, size.height),
                                strokeWidth = 2.5.dp.toPx(),
                            )
                        }
                    }

                    SplitMode.CUSTOM_RANGE -> {
                        val seg = plannedSegments.firstOrNull()
                        if (seg != null) {
                            val leftX = (seg.startMs / totalMs) * size.width
                            val rightX = (seg.endMs / totalMs) * size.width
                            if (leftX > 0f) {
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.65f),
                                    topLeft = Offset.Zero,
                                    size = Size(leftX, size.height),
                                )
                            }
                            if (rightX < size.width) {
                                drawRect(
                                    color = Color.Black.copy(alpha = 0.65f),
                                    topLeft = Offset(rightX, 0f),
                                    size = Size(size.width - rightX, size.height),
                                )
                            }
                            drawRect(
                                color = secondaryColor.copy(alpha = 0.18f),
                                topLeft = Offset(leftX, 0f),
                                size = Size((rightX - leftX).coerceAtLeast(2f), size.height),
                            )
                            drawLine(
                                color = secondaryColor,
                                start = Offset(leftX, 0f),
                                end = Offset(leftX, size.height),
                                strokeWidth = 3.dp.toPx(),
                            )
                            drawLine(
                                color = secondaryColor,
                                start = Offset(rightX, 0f),
                                end = Offset(rightX, size.height),
                                strokeWidth = 3.dp.toPx(),
                            )
                        }
                    }

                    SplitMode.AUTO_SPLIT -> {
                        drawRect(
                            color = Color.Black.copy(alpha = 0.25f),
                            topLeft = Offset.Zero,
                            size = size,
                        )
                        plannedSegments.dropLast(1).forEach { seg ->
                            val cutX = (seg.endMs / totalMs) * size.width
                            drawLine(
                                color = primaryColor,
                                start = Offset(cutX, 0f),
                                end = Offset(cutX, size.height),
                                strokeWidth = 2.5.dp.toPx(),
                            )
                        }
                    }
                }
            }
        }
    }
}
