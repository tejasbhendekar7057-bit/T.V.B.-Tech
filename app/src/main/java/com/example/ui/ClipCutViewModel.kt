package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PlaceholderHighlightRepository
import com.example.data.VideoClipRepository
import com.example.data.VideoHighlightRepository
import com.example.domain.SegmentCalculator
import com.example.model.ClipCutUiState
import com.example.model.CutClip
import com.example.model.CuttingProgress
import com.example.model.SeekPreviewRequest
import com.example.model.SplitMode
import com.example.model.UploadedVideoInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ClipCutViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = VideoClipRepository(application.applicationContext)
    private val highlightRepository: VideoHighlightRepository = PlaceholderHighlightRepository()

    private val _uiState = MutableStateFlow(ClipCutUiState())
    val uiState: StateFlow<ClipCutUiState> = _uiState.asStateFlow()

    private var inspectJob: Job? = null
    private var analyzeJob: Job? = null
    private var cuttingJob: Job? = null
    private var lastHandledIntentKey: String? = null

    init {
        viewModelScope.launch {
            val saved = repository.loadSavedClips()
            _uiState.update { it.copy(cutClips = saved) }
        }
    }

    fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action ?: return
        val key = "$action|${intent.dataString}|${intent.getStringExtra(Intent.EXTRA_TEXT)}"
        if (key == lastHandledIntentKey) return

        when (action) {
            Intent.ACTION_VIEW -> {
                val dataUri = intent.data ?: return
                lastHandledIntentKey = key
                val linkedUrl = dataUri.getQueryParameter("url")
                if (!linkedUrl.isNullOrBlank()) {
                    onVideoUrlSubmitted(linkedUrl)
                } else if (dataUri.scheme == "http" || dataUri.scheme == "https" ||
                    dataUri.scheme == "content" || dataUri.scheme == "file"
                ) {
                    onVideoSelected(dataUri)
                }
            }

            Intent.ACTION_SEND -> {
                val streamUri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                if (streamUri != null) {
                    lastHandledIntentKey = key
                    onVideoSelected(streamUri)
                    return
                }
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
                if (!sharedText.isNullOrBlank()) {
                    val extractedUrl = extractHttpUrl(sharedText)
                    if (extractedUrl != null) {
                        lastHandledIntentKey = key
                        onVideoUrlSubmitted(extractedUrl)
                    }
                }
            }
        }
    }

    private fun extractHttpUrl(text: String): String? {
        val regex = Regex("https?://\\S+", RegexOption.IGNORE_CASE)
        return regex.find(text)?.value?.trimEnd('.', ',', ')', ']')
    }

    fun onVideoUrlSubmitted(rawUrl: String) {
        val trimmed = rawUrl.trim()
        val parsed = runCatching { Uri.parse(trimmed) }.getOrNull()
        val scheme = parsed?.scheme?.lowercase()
        if (parsed == null || (scheme != "https" && scheme != "http")) {
            _uiState.update {
                it.copy(errorMessage = "Please enter a valid video link starting with https:// or http://")
            }
            return
        }
        onVideoSelected(parsed)
    }

    fun onVideoSelected(uri: Uri) {
        inspectJob?.cancel()
        analyzeJob?.cancel()
        inspectJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isInspectingVideo = true,
                    errorMessage = null,
                    statusMessage = null,
                    highlights = emptyList(),
                    highlightsNotice = null,
                    seekPreviewRequest = null,
                )
            }
            try {
                val info = repository.inspectVideo(uri)
                if (info.durationMs <= 0L) {
                    _uiState.update {
                        it.copy(
                            isInspectingVideo = false,
                            errorMessage = "Could not read video duration. Please try another video file or direct MP4 link.",
                        )
                    }
                    return@launch
                }
                _uiState.update { state ->
                    val segments = SegmentCalculator.computePlannedSegments(
                        videoDurationMs = info.durationMs,
                        targetSeconds = state.targetDurationSec,
                        mode = state.splitMode,
                        customStartMs = 0L,
                        absorbShortTail = state.absorbShortTail,
                        highlights = emptyList(),
                    )
                    state.copy(
                        uploadedVideo = info,
                        isInspectingVideo = false,
                        customStartMs = 0L,
                        plannedSegments = segments,
                    )
                }
                analyzeHighlightsInternal(info, _uiState.value.targetDurationSec)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isInspectingVideo = false,
                        errorMessage = e.localizedMessage ?: "Failed to load the selected video.",
                    )
                }
            }
        }
    }

    fun reanalyzeHighlights() {
        val state = _uiState.value
        val video = state.uploadedVideo ?: return
        analyzeHighlightsInternal(video, state.targetDurationSec)
    }

    private fun analyzeHighlightsInternal(video: UploadedVideoInfo, targetSeconds: Int) {
        analyzeJob?.cancel()
        analyzeJob = viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzingHighlights = true) }
            try {
                val result = highlightRepository.analyzeBestMomentsAndJokes(video, targetSeconds)
                _uiState.update { state ->
                    val segments = SegmentCalculator.computePlannedSegments(
                        videoDurationMs = video.durationMs,
                        targetSeconds = state.targetDurationSec,
                        mode = state.splitMode,
                        customStartMs = state.customStartMs,
                        absorbShortTail = state.absorbShortTail,
                        highlights = result.highlights,
                    )
                    state.copy(
                        highlights = result.highlights,
                        highlightsNotice = result.noticeMessage,
                        isAnalyzingHighlights = false,
                        plannedSegments = segments,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isAnalyzingHighlights = false,
                        errorMessage = e.localizedMessage ?: "Failed to analyze video highlights.",
                    )
                }
            }
        }
    }

    fun onSplitModeChanged(mode: SplitMode) {
        _uiState.update { state ->
            val durationMs = state.uploadedVideo?.durationMs ?: 0L
            val segments = SegmentCalculator.computePlannedSegments(
                videoDurationMs = durationMs,
                targetSeconds = state.targetDurationSec,
                mode = mode,
                customStartMs = state.customStartMs,
                absorbShortTail = state.absorbShortTail,
                highlights = state.highlights,
            )
            state.copy(
                splitMode = mode,
                plannedSegments = segments,
            )
        }
    }

    fun onTargetDurationChanged(seconds: Int) {
        val clamped = SegmentCalculator.clampTargetSeconds(seconds)
        val currentState = _uiState.value
        val video = currentState.uploadedVideo
        _uiState.update { state ->
            val durationMs = video?.durationMs ?: 0L
            val maxStart = (durationMs - clamped * 1_000L).coerceAtLeast(0L)
            val safeStart = state.customStartMs.coerceIn(0L, maxStart)
            val updatedHighlights = state.highlights.map { item ->
                if (durationMs <= 0L) item
                else {
                    val clipMs = clamped * 1_000L
                    val safeEnd = (item.startMs + clipMs).coerceAtMost(durationMs)
                    val adjustedStart = (safeEnd - clipMs).coerceAtLeast(0L)
                    item.copy(startMs = adjustedStart, endMs = safeEnd)
                }
            }
            val segments = SegmentCalculator.computePlannedSegments(
                videoDurationMs = durationMs,
                targetSeconds = clamped,
                mode = state.splitMode,
                customStartMs = safeStart,
                absorbShortTail = state.absorbShortTail,
                highlights = updatedHighlights,
            )
            state.copy(
                targetDurationSec = clamped,
                customStartMs = safeStart,
                highlights = updatedHighlights,
                plannedSegments = segments,
            )
        }
    }

    fun onToggleHighlight(highlightId: String) {
        _uiState.update { state ->
            val updated = state.highlights.map { item ->
                if (item.id == highlightId) item.copy(isSelected = !item.isSelected) else item
            }
            val durationMs = state.uploadedVideo?.durationMs ?: 0L
            val segments = SegmentCalculator.computePlannedSegments(
                videoDurationMs = durationMs,
                targetSeconds = state.targetDurationSec,
                mode = state.splitMode,
                customStartMs = state.customStartMs,
                absorbShortTail = state.absorbShortTail,
                highlights = updated,
            )
            state.copy(
                highlights = updated,
                plannedSegments = segments,
            )
        }
    }

    fun onCustomStartChanged(startMs: Long) {
        _uiState.update { state ->
            val durationMs = state.uploadedVideo?.durationMs ?: 0L
            val targetMs = state.targetDurationSec * 1_000L
            val maxStart = (durationMs - targetMs).coerceAtLeast(0L)
            val safeStart = startMs.coerceIn(0L, maxStart)
            val segments = SegmentCalculator.computePlannedSegments(
                videoDurationMs = durationMs,
                targetSeconds = state.targetDurationSec,
                mode = state.splitMode,
                customStartMs = safeStart,
                absorbShortTail = state.absorbShortTail,
                highlights = state.highlights,
            )
            state.copy(
                customStartMs = safeStart,
                plannedSegments = segments,
            )
        }
    }

    fun onAbsorbShortTailChanged(absorb: Boolean) {
        _uiState.update { state ->
            val durationMs = state.uploadedVideo?.durationMs ?: 0L
            val segments = SegmentCalculator.computePlannedSegments(
                videoDurationMs = durationMs,
                targetSeconds = state.targetDurationSec,
                mode = state.splitMode,
                customStartMs = state.customStartMs,
                absorbShortTail = absorb,
                highlights = state.highlights,
            )
            state.copy(
                absorbShortTail = absorb,
                plannedSegments = segments,
            )
        }
    }

    fun previewTimestampInPlayer(positionMs: Long, label: String? = null) {
        _uiState.update {
            it.copy(
                seekPreviewRequest = SeekPreviewRequest(
                    positionMs = positionMs,
                    autoPlay = true,
                    label = label,
                )
            )
        }
    }

    fun startCutting() {
        val current = _uiState.value
        val video = current.uploadedVideo ?: return
        if (current.cuttingProgress.isCutting || current.plannedSegments.isEmpty()) return

        cuttingJob?.cancel()
        cuttingJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    errorMessage = null,
                    statusMessage = null,
                    cuttingProgress = CuttingProgress(
                        isCutting = true,
                        currentClipIndex = 1,
                        totalClips = current.plannedSegments.size,
                        currentClipPercent = 0,
                        overallPercent = 0,
                        statusText = "Preparing video cutter…",
                    ),
                )
            }
            try {
                val created = repository.cutSegments(
                    sourceUri = Uri.parse(video.uriString),
                    sourceName = video.displayName,
                    segments = current.plannedSegments,
                    onProgress = { progress ->
                        _uiState.update { it.copy(cuttingProgress = progress) }
                    },
                )
                val refreshed = repository.loadSavedClips()
                _uiState.update {
                    it.copy(
                        cutClips = refreshed,
                        cuttingProgress = CuttingProgress(isCutting = false),
                        statusMessage = "${created.size} clip${if (created.size == 1) "" else "s"} ready to download",
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update {
                    it.copy(
                        cuttingProgress = CuttingProgress(isCutting = false),
                        statusMessage = "Video cutting cancelled",
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        cuttingProgress = CuttingProgress(isCutting = false),
                        errorMessage = e.localizedMessage ?: "Failed to cut video clips.",
                    )
                }
            }
        }
    }

    fun cancelCutting() {
        cuttingJob?.cancel()
    }

    fun downloadClip(clip: CutClip) {
        if (_uiState.value.downloadingClipIds.contains(clip.id)) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    downloadingClipIds = it.downloadingClipIds + clip.id,
                    errorMessage = null,
                )
            }
            val result = repository.downloadClipToDevice(clip)
            val refreshed = repository.loadSavedClips()
            result.fold(
                onSuccess = {
                    val updatedPreview = _uiState.value.previewingClip?.let { preview ->
                        refreshed.find { it.id == preview.id }
                    }
                    _uiState.update {
                        it.copy(
                            cutClips = refreshed,
                            previewingClip = updatedPreview,
                            downloadingClipIds = it.downloadingClipIds - clip.id,
                            statusMessage = "Downloaded \"${clip.title}\" to Movies/ClipCut",
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            downloadingClipIds = it.downloadingClipIds - clip.id,
                            errorMessage = err.localizedMessage ?: "Failed to download clip.",
                        )
                    }
                },
            )
        }
    }

    fun downloadAllClips() {
        val state = _uiState.value
        if (state.isDownloadingAll || state.cutClips.isEmpty()) return
        val targets = state.cutClips.filterNot { it.isDownloaded }
            .ifEmpty { state.cutClips }

        viewModelScope.launch {
            _uiState.update { it.copy(isDownloadingAll = true, errorMessage = null) }
            var successCount = 0
            var lastError: String? = null
            for (clip in targets) {
                _uiState.update { it.copy(downloadingClipIds = it.downloadingClipIds + clip.id) }
                val res = repository.downloadClipToDevice(clip)
                res.onSuccess { successCount++ }
                    .onFailure { lastError = it.localizedMessage }
                _uiState.update { it.copy(downloadingClipIds = it.downloadingClipIds - clip.id) }
            }
            val refreshed = repository.loadSavedClips()
            _uiState.update {
                it.copy(
                    cutClips = refreshed,
                    isDownloadingAll = false,
                    statusMessage = if (successCount > 0) {
                        "Downloaded $successCount clip${if (successCount == 1) "" else "s"} to Movies/ClipCut"
                    } else null,
                    errorMessage = if (successCount == 0) lastError ?: "Download failed." else null,
                )
            }
        }
    }

    fun deleteClip(clip: CutClip) {
        viewModelScope.launch {
            val remaining = repository.deleteClip(clip.id)
            _uiState.update { state ->
                state.copy(
                    cutClips = remaining,
                    previewingClip = if (state.previewingClip?.id == clip.id) null else state.previewingClip,
                    statusMessage = "Removed ${clip.title}",
                )
            }
        }
    }

    fun openPreview(clip: CutClip) {
        _uiState.update { it.copy(previewingClip = clip) }
    }

    fun closePreview() {
        _uiState.update { it.copy(previewingClip = null) }
    }

    fun getShareUri(clip: CutClip): Uri = repository.getShareUri(clip)

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun clearErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
