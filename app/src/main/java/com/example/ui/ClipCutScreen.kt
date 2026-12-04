package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.model.ClipCutUiState
import com.example.model.CutClip
import com.example.ui.components.ClipConfigPanel
import com.example.ui.components.ClipPreviewDialog
import com.example.ui.components.CutClipCard
import com.example.ui.components.EmptyUploadHero
import com.example.ui.components.PasteVideoLinkDialog
import com.example.ui.components.StudioHeader
import com.example.ui.components.VideoPreviewStage

@Composable
fun ClipCutScreen(
    viewModel: ClipCutViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showLinkDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.onVideoSelected(uri)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.onVideoSelected(uri)
        }
    }

    val launchPhotoPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }

    val launchDocumentPicker = {
        documentPickerLauncher.launch(arrayOf("video/*"))
    }

    val shareClip: (CutClip) -> Unit = { clip ->
        runCatching {
            val shareUri = viewModel.getShareUri(clip)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${clip.title}"))
        }
    }

    val shareAppLink: () -> Unit = {
        runCatching {
            val linkText = "Open ClipCut to preview and cut 1–1.5 min video clips: https://ais-pre-2524ypt3mdvbgk2cmgybdt-521043186504.asia-southeast1.run.app"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "ClipCut App Link")
                putExtra(Intent.EXTRA_TEXT, linkText)
            }
            context.startActivity(Intent.createChooser(intent, "Share ClipCut App Link"))
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    BackHandler(enabled = uiState.previewingClip != null) {
        viewModel.closePreview()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.background,
                        )
                    )
                )
                .padding(innerPadding),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 840.dp

                Column(modifier = Modifier.fillMaxSize()) {
                    StudioHeader(
                        clipsCount = uiState.cutClips.size,
                        onShareAppLink = shareAppLink,
                    )

                    uiState.errorMessage?.let { error ->
                        ErrorBanner(
                            message = error,
                            onDismiss = viewModel::clearErrorMessage,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        )
                    }

                    if (isWide) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentPadding = PaddingValues(bottom = 28.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                item {
                                    StudioStageSection(
                                        uiState = uiState,
                                        onUploadFromGallery = launchPhotoPicker,
                                        onBrowseFiles = launchDocumentPicker,
                                        onPasteVideoLink = { showLinkDialog = true },
                                        viewModel = viewModel,
                                    )
                                }
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .fillMaxHeight(),
                                contentPadding = PaddingValues(bottom = 28.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                item {
                                    ClipsSectionHeader(
                                        clipsCount = uiState.cutClips.size,
                                        isDownloadingAll = uiState.isDownloadingAll,
                                        onDownloadAll = viewModel::downloadAllClips,
                                    )
                                }
                                if (uiState.cutClips.isEmpty()) {
                                    item { ClipsEmptyPlaceholder() }
                                } else {
                                    items(uiState.cutClips, key = { it.id }) { clip ->
                                        CutClipCard(
                                            clip = clip,
                                            isDownloading = uiState.downloadingClipIds.contains(clip.id),
                                            onPlayClick = { viewModel.openPreview(clip) },
                                            onDownloadClick = { viewModel.downloadClip(clip) },
                                            onShareClick = { shareClip(clip) },
                                            onDeleteClick = { viewModel.deleteClip(clip) },
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 640.dp)
                                .align(Alignment.CenterHorizontally),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 32.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            item {
                                StudioStageSection(
                                    uiState = uiState,
                                    onUploadFromGallery = launchPhotoPicker,
                                    onBrowseFiles = launchDocumentPicker,
                                    onPasteVideoLink = { showLinkDialog = true },
                                    viewModel = viewModel,
                                )
                            }

                            item {
                                ClipsSectionHeader(
                                    clipsCount = uiState.cutClips.size,
                                    isDownloadingAll = uiState.isDownloadingAll,
                                    onDownloadAll = viewModel::downloadAllClips,
                                )
                            }

                            if (uiState.cutClips.isEmpty()) {
                                item { ClipsEmptyPlaceholder() }
                            } else {
                                items(uiState.cutClips, key = { it.id }) { clip ->
                                    CutClipCard(
                                        clip = clip,
                                        isDownloading = uiState.downloadingClipIds.contains(clip.id),
                                        onPlayClick = { viewModel.openPreview(clip) },
                                        onDownloadClick = { viewModel.downloadClip(clip) },
                                        onShareClick = { shareClip(clip) },
                                        onDeleteClick = { viewModel.deleteClip(clip) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    uiState.previewingClip?.let { clip ->
        ClipPreviewDialog(
            clip = clip,
            isDownloading = uiState.downloadingClipIds.contains(clip.id),
            onDismiss = viewModel::closePreview,
            onDownload = { viewModel.downloadClip(clip) },
            onShare = { shareClip(clip) },
        )
    }

    if (showLinkDialog) {
        PasteVideoLinkDialog(
            onDismiss = { showLinkDialog = false },
            onConfirmUrl = { url ->
                showLinkDialog = false
                viewModel.onVideoUrlSubmitted(url)
            },
        )
    }
}

@Composable
private fun StudioStageSection(
    uiState: ClipCutUiState,
    onUploadFromGallery: () -> Unit,
    onBrowseFiles: () -> Unit,
    onPasteVideoLink: () -> Unit,
    viewModel: ClipCutViewModel,
) {
    val video = uiState.uploadedVideo
    if (video == null) {
        EmptyUploadHero(
            isLoading = uiState.isInspectingVideo,
            onUploadFromGallery = onUploadFromGallery,
            onBrowseFiles = onBrowseFiles,
            onPasteVideoLink = onPasteVideoLink,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            VideoPreviewStage(
                video = video,
                seekRequest = uiState.seekPreviewRequest,
                onReplaceFromGallery = onUploadFromGallery,
                onReplaceFromFiles = onBrowseFiles,
            )

            ClipConfigPanel(
                video = video,
                splitMode = uiState.splitMode,
                targetDurationSec = uiState.targetDurationSec,
                customStartMs = uiState.customStartMs,
                absorbShortTail = uiState.absorbShortTail,
                highlights = uiState.highlights,
                isAnalyzingHighlights = uiState.isAnalyzingHighlights,
                highlightsNotice = uiState.highlightsNotice,
                plannedSegments = uiState.plannedSegments,
                cuttingProgress = uiState.cuttingProgress,
                onSplitModeChanged = viewModel::onSplitModeChanged,
                onTargetDurationChanged = viewModel::onTargetDurationChanged,
                onCustomStartChanged = viewModel::onCustomStartChanged,
                onPreviewTimestamp = viewModel::previewTimestampInPlayer,
                onAbsorbShortTailChanged = viewModel::onAbsorbShortTailChanged,
                onToggleHighlight = viewModel::onToggleHighlight,
                onReanalyzeHighlights = viewModel::reanalyzeHighlights,
                onStartCutting = viewModel::startCutting,
                onCancelCutting = viewModel::cancelCutting,
            )
        }
    }
}

@Composable
private fun ClipsSectionHeader(
    clipsCount: Int,
    isDownloadingAll: Boolean,
    onDownloadAll: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                text = stringResource(R.string.clips_section_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (clipsCount > 0) {
                Text(
                    text = "Saved to Movies/ClipCut when downloaded",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (clipsCount > 1) {
            FilledTonalButton(
                onClick = onDownloadAll,
                enabled = !isDownloadingAll,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("download_all_button"),
            ) {
                if (isDownloadingAll) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Saving…")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.DownloadForOffline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.download_all_clips))
                }
            }
        }
    }
}

@Composable
private fun ClipsEmptyPlaceholder() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.VideoFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = stringResource(R.string.clips_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss error",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}
