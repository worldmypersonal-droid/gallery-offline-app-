package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AlbumEntity
import com.example.data.local.AlbumWithDetails
import com.example.data.local.CollageLayout
import com.example.data.local.EditTransformSpec
import com.example.data.local.LocalMediaStorageManager
import com.example.data.local.LocalPhotosDatabase
import com.example.data.local.MediaItemEntity
import com.example.data.local.PhotosRepository
import com.example.data.local.PreferencesRepository
import com.example.data.local.StorageStats
import com.example.ui.theme.AppThemeMode
import com.example.ui.util.FormatUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class DatePhotoGroup(
    val header: String,
    val items: List<MediaItemEntity>
)

data class MemoryCollection(
    val id: String,
    val title: String,
    val subtitle: String,
    val items: List<MediaItemEntity>
)

enum class SearchFilter(val label: String) {
    ALL("All"),
    FAVORITES("Favorites"),
    VIDEOS("Videos"),
    EDITED("Edited"),
    CAMERA("Camera"),
    COLLAGES("Collages")
}

data class SnackbarEvent(
    val message: String,
    val undoTrashIds: List<Long>? = null
)

class PhotosViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: PhotosRepository = PhotosRepository(
        dao = LocalPhotosDatabase.getInstance(application).mediaDao(),
        storage = LocalMediaStorageManager(application),
        prefs = PreferencesRepository(application)
    )

    init {
        viewModelScope.launch {
            repository.purgeExpiredTrash(30)
        }
    }

    val activeMedia: StateFlow<List<MediaItemEntity>> = repository.activeMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val groupedMedia: StateFlow<List<DatePhotoGroup>> = activeMedia
        .map { list ->
            list.groupBy { FormatUtils.formatDateHeader(it.dateTakenMillis) }
                .map { (header, items) -> DatePhotoGroup(header, items) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<MediaItemEntity>> = repository.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videos: StateFlow<List<MediaItemEntity>> = repository.videos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashedMedia: StateFlow<List<MediaItemEntity>> = repository.trashedMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lockedMedia: StateFlow<List<MediaItemEntity>> = repository.lockedMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albumsWithDetails: StateFlow<List<AlbumWithDetails>> = repository.albumsWithDetails
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val storageStats: StateFlow<StorageStats> = repository.storageStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StorageStats())

    val themeMode: StateFlow<AppThemeMode> = repository.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppThemeMode.SYSTEM)

    val gridColumns: StateFlow<Int> = repository.gridColumns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 3)

    val hasLockedPin: StateFlow<Boolean> = repository.hasLockedPin
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val memories: StateFlow<List<MemoryCollection>> = combine(
        activeMedia,
        favorites
    ) { all, favs ->
        buildList {
            if (all.isNotEmpty()) {
                add(
                    MemoryCollection(
                        id = "recent_highlights",
                        title = "Recent Highlights",
                        subtitle = "${all.take(10).size} on-device moments",
                        items = all.take(10)
                    )
                )
            }
            if (favs.size >= 2) {
                add(
                    MemoryCollection(
                        id = "favorites_mix",
                        title = "Best of Favorites",
                        subtitle = "${favs.size} starred memories",
                        items = favs.take(12)
                    )
                )
            }
            val editedItems = all.filter { it.isEdited || it.sourceCategory == "Collage" }
            if (editedItems.isNotEmpty()) {
                add(
                    MemoryCollection(
                        id = "creations",
                        title = "Creative Studio",
                        subtitle = "${editedItems.size} edits & collages",
                        items = editedItems.take(10)
                    )
                )
            }
            val byMonth = all.groupBy { FormatUtils.formatMonthYear(it.dateTakenMillis) }
            byMonth.entries.take(3).forEach { (month, items) ->
                if (items.size >= 2) {
                    add(
                        MemoryCollection(
                            id = "month_$month",
                            title = month,
                            subtitle = "${items.size} photos & videos",
                            items = items.take(12)
                        )
                    )
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Multi-select state
    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()

    // Search state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchFilter = MutableStateFlow(SearchFilter.ALL)
    val searchFilter: StateFlow<SearchFilter> = _searchFilter.asStateFlow()

    val searchResults: StateFlow<List<MediaItemEntity>> = combine(
        activeMedia,
        _searchQuery,
        _searchFilter
    ) { items, query, filter ->
        val trimmed = query.trim().lowercase()
        items.filter { item ->
            val matchesFilter = when (filter) {
                SearchFilter.ALL -> true
                SearchFilter.FAVORITES -> item.isFavorite
                SearchFilter.VIDEOS -> item.isVideo
                SearchFilter.EDITED -> item.isEdited
                SearchFilter.CAMERA -> item.sourceCategory.equals("Camera", ignoreCase = true)
                SearchFilter.COLLAGES -> item.sourceCategory.equals("Collage", ignoreCase = true)
            }
            if (!matchesFilter) return@filter false
            if (trimmed.isEmpty()) return@filter true

            val monthText = FormatUtils.formatMonthYear(item.dateTakenMillis).lowercase()
            val dateText = FormatUtils.formatDateHeader(item.dateTakenMillis).lowercase()
            item.fileName.lowercase().contains(trimmed) ||
                item.caption.lowercase().contains(trimmed) ||
                item.tags.lowercase().contains(trimmed) ||
                (item.cameraModel?.lowercase()?.contains(trimmed) == true) ||
                item.sourceCategory.lowercase().contains(trimmed) ||
                monthText.contains(trimmed) ||
                dateText.contains(trimmed)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Locked Folder session unlock
    private val _isLockedFolderUnlocked = MutableStateFlow(false)
    val isLockedFolderUnlocked: StateFlow<Boolean> = _isLockedFolderUnlocked.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<SnackbarEvent>()
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    fun observeMediaById(id: Long): Flow<MediaItemEntity?> = repository.observeMediaById(id)
    fun observeAlbumById(albumId: Long): Flow<AlbumEntity?> = repository.observeAlbumById(albumId)
    fun observeAlbumMedia(albumId: Long): Flow<List<MediaItemEntity>> = repository.observeAlbumMedia(albumId)
    fun observeAlbumsForMedia(mediaId: Long): Flow<List<AlbumEntity>> = repository.observeAlbumsForMedia(mediaId)

    fun createCameraCaptureTarget(): Pair<File, Uri> = repository.createCameraCaptureTarget()
    fun getShareUri(filePath: String): Uri? = repository.getShareUri(filePath)

    fun toggleSelection(mediaId: Long) {
        _selectedIds.value = _selectedIds.value.let { current ->
            if (mediaId in current) current - mediaId else current + mediaId
        }
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun selectAll(ids: List<Long>) {
        _selectedIds.value = ids.toSet()
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSearchFilter(filter: SearchFilter) {
        _searchFilter.value = filter
    }

    fun importFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            val count = repository.importFromUris(uris)
            _isBusy.value = false
            if (count > 0) {
                emitMessage("Imported $count item${if (count == 1) "" else "s"} to offline library")
            } else {
                emitMessage("Could not import selected media")
            }
        }
    }

    fun importCapturedPhoto(tempFile: File) {
        viewModelScope.launch {
            _isBusy.value = true
            val ok = repository.importCapturedPhoto(tempFile)
            _isBusy.value = false
            if (ok) {
                emitMessage("Photo saved to offline library")
            }
        }
    }

    fun importStarterSamples() {
        viewModelScope.launch {
            _isBusy.value = true
            val count = repository.importStarterSamples()
            _isBusy.value = false
            if (count > 0) {
                emitMessage("Added $count starter photos to test offline features")
            }
        }
    }

    fun toggleFavorite(item: MediaItemEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(item)
        }
    }

    fun favoriteSelected() {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.setFavoriteAll(ids)
            clearSelection()
            emitMessage("Added ${ids.size} item${if (ids.size == 1) "" else "s"} to Favorites")
        }
    }

    fun moveToTrash(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.moveToTrash(ids)
            clearSelection()
            _snackbarEvents.emit(
                SnackbarEvent(
                    message = "Moved ${ids.size} item${if (ids.size == 1) "" else "s"} to Trash",
                    undoTrashIds = ids
                )
            )
        }
    }

    fun restoreFromTrash(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.restoreFromTrash(ids)
            emitMessage("Restored ${ids.size} item${if (ids.size == 1) "" else "s"}")
        }
    }

    fun permanentlyDelete(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.permanentlyDelete(ids)
            emitMessage("Permanently deleted ${ids.size} item${if (ids.size == 1) "" else "s"}")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val count = repository.emptyTrash()
            if (count > 0) {
                emitMessage("Emptied Trash ($count item${if (count == 1) "" else "s"} removed)")
            }
        }
    }

    fun lockItems(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.setLocked(ids, locked = true)
            clearSelection()
            emitMessage("Moved ${ids.size} item${if (ids.size == 1) "" else "s"} to Locked Folder")
        }
    }

    fun unlockItems(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.setLocked(ids, locked = false)
            emitMessage("Moved ${ids.size} item${if (ids.size == 1) "" else "s"} back to Photos")
        }
    }

    fun updateCaptionAndTags(mediaId: Long, caption: String, tags: String) {
        viewModelScope.launch {
            repository.updateCaptionAndTags(mediaId, caption, tags)
            emitMessage("Updated photo details")
        }
    }

    fun saveEditedPhoto(
        sourceItem: MediaItemEntity,
        spec: EditTransformSpec,
        saveAsCopy: Boolean,
        onDone: (Long?) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val resultId = repository.saveEditedPhoto(sourceItem, spec, saveAsCopy)
            _isBusy.value = false
            if (resultId != null) {
                emitMessage(if (saveAsCopy) "Saved edited copy" else "Saved changes")
            } else {
                emitMessage("Failed to save edited photo")
            }
            onDone(resultId)
        }
    }

    fun createCollage(
        items: List<MediaItemEntity>,
        layout: CollageLayout,
        darkBorder: Boolean,
        onDone: (Long?) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val resultId = repository.createCollage(items, layout, darkBorder)
            _isBusy.value = false
            if (resultId != null) {
                emitMessage("Saved collage to Photos")
            } else {
                emitMessage("Could not create collage")
            }
            onDone(resultId)
        }
    }

    fun createAlbum(title: String, description: String = "", initialMediaIds: List<Long> = emptyList()) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.createAlbum(title, description, initialMediaIds)
            clearSelection()
            emitMessage("Created album \"$title\"")
        }
    }

    fun renameAlbum(albumId: Long, title: String, description: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.renameAlbum(albumId, title, description)
            emitMessage("Updated album")
        }
    }

    fun deleteAlbum(albumId: Long) {
        viewModelScope.launch {
            repository.deleteAlbum(albumId)
            emitMessage("Deleted album (photos kept in library)")
        }
    }

    fun addMediaToAlbum(albumId: Long, mediaIds: List<Long>) {
        if (mediaIds.isEmpty()) return
        viewModelScope.launch {
            repository.addMediaToAlbum(albumId, mediaIds)
            clearSelection()
            emitMessage("Added ${mediaIds.size} item${if (mediaIds.size == 1) "" else "s"} to album")
        }
    }

    fun removeMediaFromAlbum(albumId: Long, mediaIds: List<Long>) {
        if (mediaIds.isEmpty()) return
        viewModelScope.launch {
            repository.removeMediaFromAlbum(albumId, mediaIds)
            emitMessage("Removed from album")
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setGridColumns(columns: Int) {
        viewModelScope.launch { repository.setGridColumns(columns) }
    }

    fun setupLockedPin(pin: String) {
        viewModelScope.launch {
            repository.setLockedPin(pin)
            _isLockedFolderUnlocked.value = true
            emitMessage("Locked Folder PIN saved locally")
        }
    }

    fun verifyLockedPin(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repository.verifyLockedPin(pin)
            if (ok) {
                _isLockedFolderUnlocked.value = true
            }
            onResult(ok)
        }
    }

    fun lockFolderSession() {
        _isLockedFolderUnlocked.value = false
    }

    private fun emitMessage(message: String) {
        viewModelScope.launch {
            _snackbarEvents.emit(SnackbarEvent(message))
        }
    }
}
