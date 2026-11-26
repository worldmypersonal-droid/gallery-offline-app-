package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.local.MediaItemEntity
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.CollectionsScreen
import com.example.ui.screens.LockedFolderScreen
import com.example.ui.screens.MemoryStoryViewerScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.PhotoViewerScreen
import com.example.ui.screens.PhotosScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SimpleCollectionGridScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.theme.LocalPhotosTheme
import com.example.ui.viewmodel.PhotosViewModel
import java.io.File

private enum class TopTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    PHOTOS("photos", R.string.tab_photos, Icons.Filled.Photo, Icons.Outlined.Photo),
    COLLECTIONS("collections", R.string.tab_collections, Icons.Filled.CollectionsBookmark, Icons.Outlined.CollectionsBookmark),
    SEARCH("search", R.string.tab_search, Icons.Filled.Search, Icons.Outlined.Search),
    TOOLS("tools", R.string.tab_tools, Icons.Filled.Build, Icons.Outlined.Build)
}

private object Routes {
    const val FAVORITES = "favorites"
    const val VIDEOS = "videos"
    const val TRASH = "trash"
    const val LOCKED = "locked"
    const val ALBUM_DETAIL = "album/{albumId}"
    const val VIEWER = "viewer/{mediaId}?source={source}"
    const val EDITOR = "editor/{mediaId}"
    const val MEMORY = "memory/{memoryId}"

    fun albumDetail(albumId: Long) = "album/$albumId"
    fun viewer(mediaId: Long, source: String = "active") = "viewer/$mediaId?source=$source"
    fun editor(mediaId: Long) = "editor/$mediaId"
    fun memory(memoryId: String) = "memory/$memoryId"
}

@Composable
fun LocalPhotosApp(
    viewModel: PhotosViewModel = viewModel()
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val gridColumns by viewModel.gridColumns.collectAsStateWithLifecycle()
    val activeMedia by viewModel.activeMedia.collectAsStateWithLifecycle()
    val groupedMedia by viewModel.groupedMedia.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val trashedMedia by viewModel.trashedMedia.collectAsStateWithLifecycle()
    val lockedMedia by viewModel.lockedMedia.collectAsStateWithLifecycle()
    val albumsWithDetails by viewModel.albumsWithDetails.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchFilter by viewModel.searchFilter.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val hasLockedPin by viewModel.hasLockedPin.collectAsStateWithLifecycle()
    val isLockedUnlocked by viewModel.isLockedFolderUnlocked.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    // Photo Picker launcher (Zero permissions required)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importFromUris(uris)
        }
    }

    // Camera capture launcher via FileProvider (Zero CAMERA permission required)
    var pendingCaptureFile by remember { mutableStateOf<File?>(null) }
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCaptureFile
        pendingCaptureFile = null
        if (success && file != null) {
            viewModel.importCapturedPhoto(file)
        } else {
            file?.delete()
        }
    }

    val launchImportPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }

    val launchCameraCapture = {
        val (file, uri) = viewModel.createCameraCaptureTarget()
        pendingCaptureFile = file
        takePictureLauncher.launch(uri)
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = if (event.undoTrashIds != null) "Undo" else null,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && event.undoTrashIds != null) {
                viewModel.restoreFromTrash(event.undoTrashIds)
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in TopTab.entries.map { it.route } && selectedIds.isEmpty()

    LocalPhotosTheme(themeMode = themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (showTopLevelNav && !isWideScreen) {
                        NavigationBar {
                            TopTab.entries.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag("nav_tab_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showTopLevelNav && isWideScreen) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            TopTab.entries.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag("rail_tab_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        NavHost(
                            navController = navController,
                            startDestination = TopTab.PHOTOS.route,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(TopTab.PHOTOS.route) {
                                PhotosScreen(
                                    groupedMedia = groupedMedia,
                                    allActiveMedia = activeMedia,
                                    memories = memories,
                                    albums = albumsWithDetails,
                                    selectedIds = selectedIds,
                                    gridColumns = gridColumns,
                                    onToggleGridColumns = {
                                        val next = when (gridColumns) {
                                            3 -> 4
                                            4 -> 5
                                            else -> 3
                                        }
                                        viewModel.setGridColumns(next)
                                    },
                                    onPhotoClick = { item ->
                                        navController.navigate(Routes.viewer(item.id, "active"))
                                    },
                                    onToggleSelect = viewModel::toggleSelection,
                                    onSelectAll = { viewModel.selectAll(activeMedia.map { it.id }) },
                                    onClearSelection = viewModel::clearSelection,
                                    onOpenMemory = { memory ->
                                        navController.navigate(Routes.memory(memory.id))
                                    },
                                    onImportFromDevice = launchImportPicker,
                                    onTakePhoto = launchCameraCapture,
                                    onLoadStarterSamples = viewModel::importStarterSamples,
                                    onShareSelected = {
                                        val selectedItems = activeMedia.filter { it.id in selectedIds }
                                        shareMediaItems(context, viewModel, selectedItems)
                                        viewModel.clearSelection()
                                    },
                                    onFavoriteSelected = viewModel::favoriteSelected,
                                    onAddSelectedToAlbum = { albumId ->
                                        viewModel.addMediaToAlbum(albumId, selectedIds.toList())
                                    },
                                    onCreateAlbumWithSelected = { title ->
                                        viewModel.createAlbum(title, initialMediaIds = selectedIds.toList())
                                    },
                                    onLockSelected = { viewModel.lockItems(selectedIds.toList()) },
                                    onTrashSelected = { viewModel.moveToTrash(selectedIds.toList()) },
                                    onCreateEmptyAlbum = { title -> viewModel.createAlbum(title) }
                                )
                            }

                            composable(TopTab.COLLECTIONS.route) {
                                CollectionsScreen(
                                    favoritesCount = favorites.size,
                                    videosCount = videos.size,
                                    trashCount = trashedMedia.size,
                                    lockedCount = lockedMedia.size,
                                    albums = albumsWithDetails,
                                    onOpenFavorites = { navController.navigate(Routes.FAVORITES) },
                                    onOpenVideos = { navController.navigate(Routes.VIDEOS) },
                                    onOpenTrash = { navController.navigate(Routes.TRASH) },
                                    onOpenLockedFolder = { navController.navigate(Routes.LOCKED) },
                                    onOpenAlbum = { albumId ->
                                        navController.navigate(Routes.albumDetail(albumId))
                                    },
                                    onCreateAlbum = { title, desc ->
                                        viewModel.createAlbum(title, desc)
                                    }
                                )
                            }

                            composable(TopTab.SEARCH.route) {
                                SearchScreen(
                                    query = searchQuery,
                                    activeFilter = searchFilter,
                                    results = searchResults,
                                    allActiveMedia = activeMedia,
                                    gridColumns = gridColumns,
                                    onQueryChange = viewModel::setSearchQuery,
                                    onFilterChange = viewModel::setSearchFilter,
                                    onItemClick = { item ->
                                        navController.navigate(Routes.viewer(item.id, "active"))
                                    }
                                )
                            }

                            composable(TopTab.TOOLS.route) {
                                ToolsScreen(
                                    activePhotosOnly = activeMedia.filter { !it.isVideo },
                                    storageStats = storageStats,
                                    themeMode = themeMode,
                                    gridColumns = gridColumns,
                                    isBusy = isBusy,
                                    onSetThemeMode = viewModel::setThemeMode,
                                    onSetGridColumns = viewModel::setGridColumns,
                                    onEmptyTrash = viewModel::emptyTrash,
                                    onCreateCollage = { items, layout, darkBorder ->
                                        viewModel.createCollage(items, layout, darkBorder) { newId ->
                                            if (newId != null) {
                                                navController.navigate(Routes.viewer(newId, "active"))
                                            }
                                        }
                                    }
                                )
                            }

                            composable(Routes.FAVORITES) {
                                SimpleCollectionGridScreen(
                                    title = stringResource(R.string.favorites_title),
                                    emptyMessage = "Star any photo or video to see your favorites here.",
                                    items = favorites,
                                    gridColumns = gridColumns,
                                    onBack = { navController.popBackStack() },
                                    onItemClick = { item ->
                                        navController.navigate(Routes.viewer(item.id, "favorites"))
                                    }
                                )
                            }

                            composable(Routes.VIDEOS) {
                                SimpleCollectionGridScreen(
                                    title = stringResource(R.string.videos_title),
                                    emptyMessage = "Import videos from your device to play them offline.",
                                    items = videos,
                                    gridColumns = gridColumns,
                                    onBack = { navController.popBackStack() },
                                    onItemClick = { item ->
                                        navController.navigate(Routes.viewer(item.id, "videos"))
                                    }
                                )
                            }

                            composable(Routes.TRASH) {
                                TrashScreen(
                                    trashedMedia = trashedMedia,
                                    gridColumns = gridColumns,
                                    onBack = { navController.popBackStack() },
                                    onRestore = viewModel::restoreFromTrash,
                                    onDeleteForever = viewModel::permanentlyDelete,
                                    onEmptyTrash = viewModel::emptyTrash
                                )
                            }

                            composable(Routes.LOCKED) {
                                LockedFolderScreen(
                                    hasPin = hasLockedPin,
                                    isUnlocked = isLockedUnlocked,
                                    lockedMedia = lockedMedia,
                                    activeMedia = activeMedia,
                                    gridColumns = gridColumns,
                                    onBack = { navController.popBackStack() },
                                    onSetupPin = viewModel::setupLockedPin,
                                    onVerifyPin = viewModel::verifyLockedPin,
                                    onLockSession = viewModel::lockFolderSession,
                                    onAddItemsToLocked = viewModel::lockItems,
                                    onUnlockItems = viewModel::unlockItems,
                                    onTrashItems = viewModel::moveToTrash,
                                    onOpenPhoto = { item ->
                                        navController.navigate(Routes.viewer(item.id, "locked"))
                                    }
                                )
                            }

                            composable(
                                route = Routes.ALBUM_DETAIL,
                                arguments = listOf(navArgument("albumId") { type = NavType.LongType })
                            ) { entry ->
                                val albumId = entry.arguments?.getLong("albumId") ?: 0L
                                val album by viewModel.observeAlbumById(albumId)
                                    .collectAsStateWithLifecycle(initialValue = null)
                                val albumMedia by viewModel.observeAlbumMedia(albumId)
                                    .collectAsStateWithLifecycle(initialValue = emptyList())

                                AlbumDetailScreen(
                                    album = album,
                                    albumMedia = albumMedia,
                                    allActiveMedia = activeMedia,
                                    gridColumns = gridColumns,
                                    onBack = { navController.popBackStack() },
                                    onItemClick = { item ->
                                        navController.navigate(Routes.viewer(item.id, "album_$albumId"))
                                    },
                                    onAddPhotos = { ids -> viewModel.addMediaToAlbum(albumId, ids) },
                                    onRemoveFromAlbum = { ids -> viewModel.removeMediaFromAlbum(albumId, ids) },
                                    onRenameAlbum = { title, desc -> viewModel.renameAlbum(albumId, title, desc) },
                                    onDeleteAlbum = { viewModel.deleteAlbum(albumId) }
                                )
                            }

                            composable(
                                route = Routes.VIEWER,
                                arguments = listOf(
                                    navArgument("mediaId") { type = NavType.LongType },
                                    navArgument("source") {
                                        type = NavType.StringType
                                        defaultValue = "active"
                                    }
                                )
                            ) { entry ->
                                val mediaId = entry.arguments?.getLong("mediaId") ?: 0L
                                val source = entry.arguments?.getString("source") ?: "active"
                                val viewerItems = when {
                                    source == "favorites" -> favorites
                                    source == "videos" -> videos
                                    source == "locked" -> lockedMedia
                                    source.startsWith("album_") -> {
                                        val albumId = source.removePrefix("album_").toLongOrNull() ?: 0L
                                        val albumItems by viewModel.observeAlbumMedia(albumId)
                                            .collectAsStateWithLifecycle(initialValue = emptyList())
                                        albumItems.ifEmpty { activeMedia }
                                    }
                                    else -> activeMedia
                                }

                                PhotoViewerScreen(
                                    items = viewerItems,
                                    initialMediaId = mediaId,
                                    albums = albumsWithDetails,
                                    onBack = { navController.popBackStack() },
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onShare = { item -> shareMediaItems(context, viewModel, listOf(item)) },
                                    onEdit = { item -> navController.navigate(Routes.editor(item.id)) },
                                    onTrash = { item -> viewModel.moveToTrash(listOf(item.id)) },
                                    onLock = { item -> viewModel.lockItems(listOf(item.id)) },
                                    onAddToAlbum = { albumId, id -> viewModel.addMediaToAlbum(albumId, listOf(id)) },
                                    onCreateAlbumAndAdd = { title, id ->
                                        viewModel.createAlbum(title, initialMediaIds = listOf(id))
                                    },
                                    onUpdateCaptionAndTags = viewModel::updateCaptionAndTags
                                )
                            }

                            composable(
                                route = Routes.EDITOR,
                                arguments = listOf(navArgument("mediaId") { type = NavType.LongType })
                            ) { entry ->
                                val mediaId = entry.arguments?.getLong("mediaId") ?: 0L
                                val item by viewModel.observeMediaById(mediaId)
                                    .collectAsStateWithLifecycle(initialValue = null)

                                item?.let { media ->
                                    PhotoEditorScreen(
                                        item = media,
                                        isSaving = isBusy,
                                        onCancel = { navController.popBackStack() },
                                        onSave = { spec, saveAsCopy ->
                                            viewModel.saveEditedPhoto(media, spec, saveAsCopy) {
                                                navController.popBackStack()
                                            }
                                        }
                                    )
                                }
                            }

                            composable(
                                route = Routes.MEMORY,
                                arguments = listOf(navArgument("memoryId") { type = NavType.StringType })
                            ) { entry ->
                                val memoryId = entry.arguments?.getString("memoryId").orEmpty()
                                val memory = memories.find { it.id == memoryId }
                                if (memory != null) {
                                    MemoryStoryViewerScreen(
                                        memory = memory,
                                        onClose = { navController.popBackStack() },
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onOpenPhotoDetail = { mediaId ->
                                            navController.popBackStack()
                                            navController.navigate(Routes.viewer(mediaId, "active"))
                                        }
                                    )
                                } else {
                                    LaunchedEffect(Unit) { navController.popBackStack() }
                                }
                            }
                        }

                        if (isBusy) {
                            LinearProgressIndicator(
                                modifier = Modifier.align(Alignment.TopCenter)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun shareMediaItems(
    context: Context,
    viewModel: PhotosViewModel,
    items: List<MediaItemEntity>
) {
    if (items.isEmpty()) return
    val uris = ArrayList(items.mapNotNull { viewModel.getShareUri(it.filePath) })
    if (uris.isEmpty()) return

    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = items.first().mimeType
            putExtra(Intent.EXTRA_STREAM, uris.first())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    context.startActivity(Intent.createChooser(intent, "Share offline media"))
}
