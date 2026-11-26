package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AlbumEntity
import com.example.data.local.MediaItemEntity
import com.example.ui.components.AlbumNameDialog
import com.example.ui.components.PhotoGridTile
import com.example.ui.util.FormatUtils
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimpleCollectionGridScreen(
    title: String,
    emptyMessage: String,
    items: List<MediaItemEntity>,
    gridColumns: Int,
    onBack: () -> Unit,
    onItemClick: (MediaItemEntity) -> Unit
) {
    BackHandler(onBack = onBack)

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(title) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )

        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items, key = { it.id }) { item ->
                    PhotoGridTile(
                        item = item,
                        isSelectionMode = false,
                        isSelected = false,
                        onClick = { onItemClick(item) },
                        onLongClick = {}
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    album: AlbumEntity?,
    albumMedia: List<MediaItemEntity>,
    allActiveMedia: List<MediaItemEntity>,
    gridColumns: Int,
    onBack: () -> Unit,
    onItemClick: (MediaItemEntity) -> Unit,
    onAddPhotos: (List<Long>) -> Unit,
    onRemoveFromAlbum: (List<Long>) -> Unit,
    onRenameAlbum: (String, String) -> Unit,
    onDeleteAlbum: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showPickPhotosSheet by remember { mutableStateOf(false) }
    var selectedForRemoval by remember { mutableStateOf<Set<Long>>(emptySet()) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = if (selectedForRemoval.isNotEmpty()) "${selectedForRemoval.size} selected"
                    else album?.title ?: "Album"
                )
            },
            navigationIcon = {
                IconButton(onClick = {
                    if (selectedForRemoval.isNotEmpty()) selectedForRemoval = emptySet()
                    else onBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                if (selectedForRemoval.isNotEmpty()) {
                    TextButton(onClick = {
                        onRemoveFromAlbum(selectedForRemoval.toList())
                        selectedForRemoval = emptySet()
                    }) {
                        Text("Remove")
                    }
                } else {
                    IconButton(
                        onClick = { showPickPhotosSheet = true },
                        modifier = Modifier.testTag("album_add_photos_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add photos to album")
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Album options")
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Rename album") },
                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    showRenameDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete album") },
                                leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    showDeleteConfirm = true
                                }
                            )
                        }
                    }
                }
            }
        )

        if (!album?.description.isNullOrBlank()) {
            Text(
                text = album!!.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        if (albumMedia.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "This album is empty",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Add photos or videos from your offline library.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = { showPickPhotosSheet = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add photos")
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(albumMedia, key = { it.id }) { item ->
                    PhotoGridTile(
                        item = item,
                        isSelectionMode = selectedForRemoval.isNotEmpty(),
                        isSelected = item.id in selectedForRemoval,
                        onClick = {
                            if (selectedForRemoval.isNotEmpty()) {
                                selectedForRemoval = if (item.id in selectedForRemoval) {
                                    selectedForRemoval - item.id
                                } else {
                                    selectedForRemoval + item.id
                                }
                            } else {
                                onItemClick(item)
                            }
                        },
                        onLongClick = {
                            selectedForRemoval = selectedForRemoval + item.id
                        }
                    )
                }
            }
        }
    }

    if (showRenameDialog && album != null) {
        AlbumNameDialog(
            title = "Rename album",
            confirmLabel = "Save",
            initialName = album.title,
            initialDescription = album.description,
            showDescription = true,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newTitle, newDesc ->
                showRenameDialog = false
                onRenameAlbum(newTitle, newDesc)
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete album?") },
            text = { Text("Photos in this album will stay safe in your Photos timeline.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeleteAlbum()
                    onBack()
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showPickPhotosSheet) {
        val existingIds = albumMedia.map { it.id }.toSet()
        val available = allActiveMedia.filter { it.id !in existingIds }
        MediaPickerBottomSheet(
            title = "Add to ${album?.title ?: "album"}",
            items = available,
            onDismiss = { showPickPhotosSheet = false },
            onConfirm = { pickedIds ->
                showPickPhotosSheet = false
                onAddPhotos(pickedIds)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    trashedMedia: List<MediaItemEntity>,
    gridColumns: Int,
    onBack: () -> Unit,
    onRestore: (List<Long>) -> Unit,
    onDeleteForever: (List<Long>) -> Unit,
    onEmptyTrash: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showEmptyConfirm by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    if (selectedIds.isNotEmpty()) "${selectedIds.size} selected"
                    else "Trash"
                )
            },
            navigationIcon = {
                IconButton(onClick = {
                    if (selectedIds.isNotEmpty()) selectedIds = emptySet() else onBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                if (selectedIds.isNotEmpty()) {
                    IconButton(onClick = {
                        onRestore(selectedIds.toList())
                        selectedIds = emptySet()
                    }) {
                        Icon(Icons.Filled.RestoreFromTrash, contentDescription = "Restore")
                    }
                    IconButton(onClick = {
                        onDeleteForever(selectedIds.toList())
                        selectedIds = emptySet()
                    }) {
                        Icon(
                            Icons.Filled.DeleteForever,
                            contentDescription = "Delete permanently",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                } else if (trashedMedia.isNotEmpty()) {
                    TextButton(
                        onClick = { showEmptyConfirm = true },
                        modifier = Modifier.testTag("empty_trash_button")
                    ) {
                        Text("Empty trash", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                text = "Items in Trash are stored locally and permanently removed after 30 days. Long-press or tap to restore or delete.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }

        if (trashedMedia.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Trash is empty",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(trashedMedia, key = { it.id }) { item ->
                    Box {
                        PhotoGridTile(
                            item = item,
                            isSelectionMode = true,
                            isSelected = item.id in selectedIds,
                            onClick = {
                                selectedIds = if (item.id in selectedIds) {
                                    selectedIds - item.id
                                } else {
                                    selectedIds + item.id
                                }
                            },
                            onLongClick = {
                                selectedIds = selectedIds + item.id
                            }
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                        ) {
                            Text(
                                text = "${FormatUtils.daysRemainingInTrash(item.trashedAtMillis)}d",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEmptyConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyConfirm = false },
            title = { Text("Empty Trash?") },
            text = { Text("Permanently delete all ${trashedMedia.size} items from your device? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showEmptyConfirm = false
                    onEmptyTrash()
                }) {
                    Text("Empty trash", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LockedFolderScreen(
    hasPin: Boolean,
    isUnlocked: Boolean,
    lockedMedia: List<MediaItemEntity>,
    activeMedia: List<MediaItemEntity>,
    gridColumns: Int,
    onBack: () -> Unit,
    onSetupPin: (String) -> Unit,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit,
    onLockSession: () -> Unit,
    onAddItemsToLocked: (List<Long>) -> Unit,
    onUnlockItems: (List<Long>) -> Unit,
    onTrashItems: (List<Long>) -> Unit,
    onOpenPhoto: (MediaItemEntity) -> Unit
) {
    BackHandler(onBack = onBack)

    var pinEntry by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var showPickSheet by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    if (selectedIds.isNotEmpty()) "${selectedIds.size} selected"
                    else "Locked Folder"
                )
            },
            navigationIcon = {
                IconButton(onClick = {
                    if (selectedIds.isNotEmpty()) selectedIds = emptySet() else onBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                if (isUnlocked) {
                    if (selectedIds.isNotEmpty()) {
                        IconButton(onClick = {
                            onUnlockItems(selectedIds.toList())
                            selectedIds = emptySet()
                        }) {
                            Icon(Icons.Filled.LockOpen, contentDescription = "Move back to Photos")
                        }
                        IconButton(onClick = {
                            onTrashItems(selectedIds.toList())
                            selectedIds = emptySet()
                        }) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Move to Trash",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        IconButton(onClick = { showPickSheet = true }) {
                            Icon(Icons.Filled.Add, contentDescription = "Move photos to Locked Folder")
                        }
                        IconButton(onClick = onLockSession) {
                            Icon(Icons.Filled.Lock, contentDescription = "Lock folder")
                        }
                    }
                }
            }
        )

        if (!isUnlocked) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_locked_folder),
                    contentDescription = "Locked folder illustration",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(160.dp, 120.dp)
                        .clip(RoundedCornerShape(22.dp))
                )
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = if (hasPin) "Enter 4-digit PIN" else "Create a 4-digit PIN",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Stored strictly on-device. Locked photos are hidden from your timeline and search.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))

                // PIN Dots
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { idx ->
                        val filled = idx < pinEntry.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                    }
                }

                if (pinError != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = pinError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Numeric keypad
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("C", "0", "<")
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            row.forEach { key ->
                                Surface(
                                    onClick = {
                                        pinError = null
                                        when (key) {
                                            "C" -> pinEntry = ""
                                            "<" -> if (pinEntry.isNotEmpty()) pinEntry = pinEntry.dropLast(1)
                                            else -> {
                                                if (pinEntry.length < 4) {
                                                    val next = pinEntry + key
                                                    pinEntry = next
                                                    if (next.length == 4) {
                                                        if (!hasPin) {
                                                            onSetupPin(next)
                                                            pinEntry = ""
                                                        } else {
                                                            onVerifyPin(next) { ok ->
                                                                if (!ok) {
                                                                    pinError = "Incorrect PIN. Try again."
                                                                    pinEntry = ""
                                                                } else {
                                                                    pinEntry = ""
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .testTag("pin_key_$key")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (key == "<") {
                                            Icon(
                                                Icons.AutoMirrored.Filled.Backspace,
                                                contentDescription = "Backspace"
                                            )
                                        } else {
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.titleLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (lockedMedia.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "No locked items yet",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Move sensitive photos here so they stay private behind your PIN.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                FilledTonalButton(onClick = { showPickSheet = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Move photos here")
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(lockedMedia, key = { it.id }) { item ->
                    PhotoGridTile(
                        item = item,
                        isSelectionMode = selectedIds.isNotEmpty(),
                        isSelected = item.id in selectedIds,
                        onClick = {
                            if (selectedIds.isNotEmpty()) {
                                selectedIds = if (item.id in selectedIds) selectedIds - item.id
                                else selectedIds + item.id
                            } else {
                                onOpenPhoto(item)
                            }
                        },
                        onLongClick = { selectedIds = selectedIds + item.id }
                    )
                }
            }
        }
    }

    if (showPickSheet) {
        MediaPickerBottomSheet(
            title = "Move to Locked Folder",
            items = activeMedia,
            onDismiss = { showPickSheet = false },
            onConfirm = { pickedIds ->
                showPickSheet = false
                onAddItemsToLocked(pickedIds)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaPickerBottomSheet(
    title: String,
    items: List<MediaItemEntity>,
    onDismiss: () -> Unit,
    onConfirm: (List<Long>) -> Unit
) {
    var selected by remember { mutableStateOf<Set<Long>>(emptySet()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(480.dp)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge
                )
                Button(
                    onClick = { onConfirm(selected.toList()) },
                    enabled = selected.isNotEmpty()
                ) {
                    Text("Add (${selected.size})")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No available photos to add",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(items, key = { it.id }) { item ->
                        val isPicked = item.id in selected
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    selected = if (isPicked) selected - item.id else selected + item.id
                                }
                        ) {
                            AsyncImage(
                                model = File(item.displayThumbnailPath),
                                contentDescription = item.fileName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Icon(
                                imageVector = if (isPicked) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isPicked) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
