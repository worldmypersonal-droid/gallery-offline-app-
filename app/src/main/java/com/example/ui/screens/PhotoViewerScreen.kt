package com.example.ui.screens

import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddToPhotos
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoSizeSelectActual
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.local.AlbumWithDetails
import com.example.data.local.MediaItemEntity
import com.example.ui.components.AddToAlbumBottomSheet
import com.example.ui.theme.FavoriteCoral
import com.example.ui.util.FormatUtils
import java.io.File

@Composable
fun PhotoViewerScreen(
    items: List<MediaItemEntity>,
    initialMediaId: Long,
    albums: List<AlbumWithDetails>,
    onBack: () -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onShare: (MediaItemEntity) -> Unit,
    onEdit: (MediaItemEntity) -> Unit,
    onTrash: (MediaItemEntity) -> Unit,
    onLock: (MediaItemEntity) -> Unit,
    onAddToAlbum: (Long, Long) -> Unit,
    onCreateAlbumAndAdd: (String, Long) -> Unit,
    onUpdateCaptionAndTags: (Long, String, String) -> Unit
) {
    BackHandler(onBack = onBack)

    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val startIndex = remember(initialMediaId, items) {
        items.indexOfFirst { it.id == initialMediaId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = startIndex) { items.size }
    var showChrome by remember { mutableStateOf(true) }
    var isCurrentZoomed by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showAlbumSheet by remember { mutableStateOf(false) }

    val currentItem = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isCurrentZoomed,
            key = { idx -> items[idx].id },
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val item = items[page]
            if (item.isVideo) {
                VideoViewerPage(
                    item = item,
                    onTap = { showChrome = !showChrome }
                )
            } else {
                ZoomablePhotoPage(
                    item = item,
                    onTap = { showChrome = !showChrome },
                    onZoomChanged = { zoomed ->
                        if (page == pagerState.currentPage) {
                            isCurrentZoomed = zoomed
                        }
                    }
                )
            }
        }

        // Top Bar
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("viewer_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                        Column {
                            Text(
                                text = FormatUtils.formatDateHeader(currentItem.dateTakenMillis),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = FormatUtils.formatFullDateTime(currentItem.dateTakenMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1
                            )
                        }
                    }

                    Row {
                        IconButton(
                            onClick = { onToggleFavorite(currentItem) },
                            modifier = Modifier.testTag("viewer_favorite_button")
                        ) {
                            Icon(
                                imageVector = if (currentItem.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = "Toggle favorite",
                                tint = if (currentItem.isFavorite) FavoriteCoral else Color.White
                            )
                        }
                        IconButton(
                            onClick = { showInfoSheet = true },
                            modifier = Modifier.testTag("viewer_info_button")
                        ) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = "Photo details and tags",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Bottom Google Photos Action Bar
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ViewerActionItem(
                        icon = Icons.Filled.Share,
                        label = "Share",
                        testTag = "viewer_share_button",
                        onClick = { onShare(currentItem) }
                    )
                    if (!currentItem.isVideo) {
                        ViewerActionItem(
                            icon = Icons.Filled.Tune,
                            label = "Edit",
                            testTag = "viewer_edit_button",
                            onClick = { onEdit(currentItem) }
                        )
                    }
                    ViewerActionItem(
                        icon = Icons.Filled.AddToPhotos,
                        label = "Album",
                        testTag = "viewer_album_button",
                        onClick = { showAlbumSheet = true }
                    )
                    ViewerActionItem(
                        icon = Icons.Filled.Lock,
                        label = "Lock",
                        testTag = "viewer_lock_button",
                        onClick = { onLock(currentItem) }
                    )
                    ViewerActionItem(
                        icon = Icons.Filled.DeleteOutline,
                        label = "Trash",
                        testTag = "viewer_trash_button",
                        onClick = { onTrash(currentItem) }
                    )
                }
            }
        }
    }

    if (showInfoSheet) {
        PhotoDetailsBottomSheet(
            item = currentItem,
            onDismiss = { showInfoSheet = false },
            onSaveNotes = { caption, tags ->
                onUpdateCaptionAndTags(currentItem.id, caption, tags)
                showInfoSheet = false
            }
        )
    }

    if (showAlbumSheet) {
        AddToAlbumBottomSheet(
            albums = albums,
            onDismiss = { showAlbumSheet = false },
            onSelectAlbum = { albumId ->
                showAlbumSheet = false
                onAddToAlbum(albumId, currentItem.id)
            },
            onCreateNewAlbum = { title ->
                showAlbumSheet = false
                onCreateAlbumAndAdd(title, currentItem.id)
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ZoomablePhotoPage(
    item: MediaItemEntity,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit
) {
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 4.5f)
        scale = newScale
        offset = if (newScale > 1.02f) {
            offset + panChange
        } else {
            Offset.Zero
        }
        onZoomChanged(newScale > 1.02f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                            onZoomChanged(false)
                        } else {
                            scale = 2.5f
                            onZoomChanged(true)
                        }
                    }
                )
            }
            .then(
                if (scale > 1.02f) Modifier.transformable(state = transformState)
                else Modifier.transformable(state = transformState, canPan = { false })
            ),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = File(item.filePath),
            contentDescription = item.caption.ifBlank { item.fileName },
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )
    }
}

@Composable
private fun VideoViewerPage(
    item: MediaItemEntity,
    onTap: () -> Unit
) {
    var isPlaying by remember(item.id) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onTap() },
        contentAlignment = Alignment.Center
    ) {
        if (!isPlaying) {
            AsyncImage(
                model = File(item.displayThumbnailPath),
                contentDescription = item.fileName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                onClick = { isPlaying = true },
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Play video",
                        tint = Color.White,
                        modifier = Modifier.size(42.dp)
                    )
                }
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        val controller = MediaController(ctx)
                        controller.setAnchorView(this)
                        setMediaController(controller)
                        setVideoPath(item.filePath)
                        setOnCompletionListener { isPlaying = false }
                        start()
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun ViewerActionItem(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PhotoDetailsBottomSheet(
    item: MediaItemEntity,
    onDismiss: () -> Unit,
    onSaveNotes: (String, String) -> Unit
) {
    var caption by remember(item.id) { mutableStateOf(item.caption) }
    var tags by remember(item.id) { mutableStateOf(item.tags) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Details",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it },
                label = { Text("Add a description") },
                placeholder = { Text("Write a note for offline search…") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("details_caption_input")
            )

            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                label = { Text("Offline tags (comma-separated)") },
                placeholder = { Text("travel, family, sunset") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("details_tags_input")
            )

            if (item.tagList().isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item.tagList().forEach { tag ->
                        AssistChip(
                            onClick = {},
                            label = { Text("#$tag") }
                        )
                    }
                }
            }

            Button(
                onClick = { onSaveNotes(caption, tags) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("details_save_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Save description & tags")
            }

            HorizontalDivider()

            DetailRow(
                icon = Icons.Outlined.Schedule,
                title = FormatUtils.formatFullDateTime(item.dateTakenMillis),
                subtitle = "On-device timestamp"
            )
            DetailRow(
                icon = Icons.Outlined.PhotoSizeSelectActual,
                title = item.fileName,
                subtitle = buildString {
                    if (item.width > 0 && item.height > 0) {
                        append("${item.width} × ${item.height}  •  ")
                    }
                    append(FormatUtils.formatFileSize(item.sizeBytes))
                    append("  •  ${item.sourceCategory}")
                }
            )
            if (!item.cameraModel.isNullOrBlank()) {
                DetailRow(
                    icon = Icons.Outlined.CameraAlt,
                    title = item.cameraModel,
                    subtitle = item.mimeType
                )
            }
        }
    }
}

@Composable
private fun DetailRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Column {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
