package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AlbumWithDetails
import com.example.data.local.MediaItemEntity
import com.example.ui.components.AddToAlbumBottomSheet
import com.example.ui.components.AlbumNameDialog
import com.example.ui.components.BrandPinwheelLogo
import com.example.ui.components.OfflineStatusChip
import com.example.ui.components.PhotoGridTile
import com.example.ui.viewmodel.DatePhotoGroup
import com.example.ui.viewmodel.MemoryCollection
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotosScreen(
    groupedMedia: List<DatePhotoGroup>,
    allActiveMedia: List<MediaItemEntity>,
    memories: List<MemoryCollection>,
    albums: List<AlbumWithDetails>,
    selectedIds: Set<Long>,
    gridColumns: Int,
    onToggleGridColumns: () -> Unit,
    onPhotoClick: (MediaItemEntity) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onOpenMemory: (MemoryCollection) -> Unit,
    onImportFromDevice: () -> Unit,
    onTakePhoto: () -> Unit,
    onLoadStarterSamples: () -> Unit,
    onShareSelected: () -> Unit,
    onFavoriteSelected: () -> Unit,
    onAddSelectedToAlbum: (Long) -> Unit,
    onCreateAlbumWithSelected: (String) -> Unit,
    onLockSelected: () -> Unit,
    onTrashSelected: () -> Unit,
    onCreateEmptyAlbum: (String) -> Unit
) {
    val isSelectionMode = selectedIds.isNotEmpty()
    var showAddMenu by remember { mutableStateOf(false) }
    var showAlbumSheet by remember { mutableStateOf(false) }
    var showNewAlbumDialog by remember { mutableStateOf(false) }

    if (isSelectionMode) {
        BackHandler(onBack = onClearSelection)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isSelectionMode) {
                TopAppBar(
                    title = {
                        Text(
                            text = "${selectedIds.size} selected",
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onClearSelection,
                            modifier = Modifier.testTag("clear_selection_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel selection")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onSelectAll,
                            modifier = Modifier.testTag("select_all_button")
                        ) {
                            Icon(Icons.Filled.SelectAll, contentDescription = "Select all")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BrandPinwheelLogo(size = 26.dp)
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            OfflineStatusChip()
                        }
                    },
                    actions = {
                        if (allActiveMedia.isNotEmpty()) {
                            IconButton(
                                onClick = onToggleGridColumns,
                                modifier = Modifier.testTag("grid_density_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GridView,
                                    contentDescription = "Change grid layout ($gridColumns columns)"
                                )
                            }
                        }
                        Box {
                            IconButton(
                                onClick = { showAddMenu = true },
                                modifier = Modifier.testTag("add_media_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Add photos or albums"
                                )
                            }
                            DropdownMenu(
                                expanded = showAddMenu,
                                onDismissRequest = { showAddMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Import from device") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                                    },
                                    onClick = {
                                        showAddMenu = false
                                        onImportFromDevice()
                                    },
                                    modifier = Modifier.testTag("menu_import_media")
                                )
                                DropdownMenuItem(
                                    text = { Text("Take a photo") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.PhotoCamera, contentDescription = null)
                                    },
                                    onClick = {
                                        showAddMenu = false
                                        onTakePhoto()
                                    },
                                    modifier = Modifier.testTag("menu_take_photo")
                                )
                                DropdownMenuItem(
                                    text = { Text("New album") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null)
                                    },
                                    onClick = {
                                        showAddMenu = false
                                        showNewAlbumDialog = true
                                    },
                                    modifier = Modifier.testTag("menu_new_album")
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }

            if (allActiveMedia.isEmpty()) {
                EmptyPhotosState(
                    onImportFromDevice = onImportFromDevice,
                    onTakePhoto = onTakePhoto,
                    onLoadStarterSamples = onLoadStarterSamples
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridColumns),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("photos_grid"),
                    contentPadding = PaddingValues(
                        start = 4.dp,
                        end = 4.dp,
                        top = 4.dp,
                        bottom = if (isSelectionMode) 96.dp else 20.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (memories.isNotEmpty() && !isSelectionMode) {
                        item(
                            key = "memories_carousel",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            MemoriesCarousel(
                                memories = memories,
                                onOpenMemory = onOpenMemory
                            )
                        }
                    }

                    groupedMedia.forEach { group ->
                        item(
                            key = "header_${group.header}",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = group.header,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "${group.items.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        items(
                            items = group.items,
                            key = { it.id }
                        ) { item ->
                            PhotoGridTile(
                                item = item,
                                isSelectionMode = isSelectionMode,
                                isSelected = item.id in selectedIds,
                                onClick = {
                                    if (isSelectionMode) {
                                        onToggleSelect(item.id)
                                    } else {
                                        onPhotoClick(item)
                                    }
                                },
                                onLongClick = { onToggleSelect(item.id) }
                            )
                        }
                    }
                }
            }
        }

        // Bottom contextual selection bar
        AnimatedVisibility(
            visible = isSelectionMode,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onShareSelected,
                        modifier = Modifier.testTag("selection_share")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share selected")
                    }
                    IconButton(
                        onClick = onFavoriteSelected,
                        modifier = Modifier.testTag("selection_favorite")
                    ) {
                        Icon(Icons.Filled.FavoriteBorder, contentDescription = "Favorite selected")
                    }
                    IconButton(
                        onClick = { showAlbumSheet = true },
                        modifier = Modifier.testTag("selection_add_to_album")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add selected to album")
                    }
                    IconButton(
                        onClick = onLockSelected,
                        modifier = Modifier.testTag("selection_lock")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = "Move to Locked Folder")
                    }
                    IconButton(
                        onClick = onTrashSelected,
                        modifier = Modifier.testTag("selection_trash")
                    ) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Move to Trash",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (showAlbumSheet) {
        AddToAlbumBottomSheet(
            albums = albums,
            onDismiss = { showAlbumSheet = false },
            onSelectAlbum = { albumId ->
                showAlbumSheet = false
                onAddSelectedToAlbum(albumId)
            },
            onCreateNewAlbum = { title ->
                showAlbumSheet = false
                onCreateAlbumWithSelected(title)
            }
        )
    }

    if (showNewAlbumDialog) {
        AlbumNameDialog(
            title = "Create album",
            confirmLabel = "Create",
            initialName = "",
            onDismiss = { showNewAlbumDialog = false },
            onConfirm = { title, _ ->
                showNewAlbumDialog = false
                onCreateEmptyAlbum(title)
            }
        )
    }
}

@Composable
private fun MemoriesCarousel(
    memories: List<MemoryCollection>,
    onOpenMemory: (MemoryCollection) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 10.dp)
    ) {
        Text(
            text = stringResource(R.string.memories_header),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(memories, key = { it.id }) { memory ->
                val cover = memory.items.firstOrNull()
                Box(
                    modifier = Modifier
                        .width(136.dp)
                        .height(178.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onOpenMemory(memory) }
                        .testTag("memory_card_${memory.id}")
                ) {
                    if (cover != null) {
                        AsyncImage(
                            model = File(cover.displayThumbnailPath),
                            contentDescription = memory.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.15f),
                                        Color.Black.copy(alpha = 0.78f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = memory.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = memory.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyPhotosState(
    onImportFromDevice: () -> Unit,
    onTakePhoto: () -> Unit,
    onLoadStarterSamples: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_gallery),
                contentDescription = "Private offline gallery illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(28.dp))
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.empty_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onImportFromDevice,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("empty_import_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_import_media))
            }

            Spacer(modifier = Modifier.height(12.dp))

            FilledTonalButton(
                onClick = onTakePhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("empty_camera_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Outlined.CameraAlt, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_take_photo))
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onLoadStarterSamples,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_starter_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_load_samples))
            }
        }
    }
}
