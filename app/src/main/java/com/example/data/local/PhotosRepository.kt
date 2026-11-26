package com.example.data.local

import android.net.Uri
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.io.File

class PhotosRepository(
    private val dao: MediaDao,
    private val storage: LocalMediaStorageManager,
    private val prefs: PreferencesRepository
) {
    val activeMedia: Flow<List<MediaItemEntity>> = dao.observeActiveMedia()
    val favorites: Flow<List<MediaItemEntity>> = dao.observeFavorites()
    val videos: Flow<List<MediaItemEntity>> = dao.observeVideos()
    val trashedMedia: Flow<List<MediaItemEntity>> = dao.observeTrashedMedia()
    val lockedMedia: Flow<List<MediaItemEntity>> = dao.observeLockedMedia()

    val themeMode: Flow<AppThemeMode> = prefs.themeMode
    val gridColumns: Flow<Int> = prefs.gridColumns
    val hasLockedPin: Flow<Boolean> = prefs.hasLockedPin

    val albumsWithDetails: Flow<List<AlbumWithDetails>> = combine(
        dao.observeAllAlbums(),
        dao.observeAllAlbumCrossRefs(),
        dao.observeActiveMedia()
    ) { albums, refs, mediaList ->
        val mediaById = mediaList.associateBy { it.id }
        val refsByAlbum = refs.groupBy { it.albumId }
        albums.map { album ->
            val albumMedia = refsByAlbum[album.id]
                .orEmpty()
                .mapNotNull { mediaById[it.mediaId] }
                .sortedByDescending { it.dateTakenMillis }
            val coverItem = album.coverMediaId?.let { mediaById[it] } ?: albumMedia.firstOrNull()
            AlbumWithDetails(
                album = album,
                coverPath = coverItem?.displayThumbnailPath,
                itemCount = albumMedia.size
            )
        }
    }

    val storageStats: Flow<StorageStats> = combine(
        dao.observeActiveMedia(),
        dao.observeTrashedMedia(),
        dao.observeLockedMedia()
    ) { active, trash, locked ->
        val visibleAndLocked = active + locked
        StorageStats(
            totalMediaCount = visibleAndLocked.size,
            photoCount = visibleAndLocked.count { !it.isVideo },
            videoCount = visibleAndLocked.count { it.isVideo },
            trashCount = trash.size,
            lockedCount = locked.size,
            activeBytes = visibleAndLocked.sumOf { it.sizeBytes },
            trashBytes = trash.sumOf { it.sizeBytes }
        )
    }

    fun observeMediaById(id: Long): Flow<MediaItemEntity?> = dao.observeMediaById(id)
    fun observeAlbumById(albumId: Long): Flow<AlbumEntity?> = dao.observeAlbumById(albumId)
    fun observeAlbumMedia(albumId: Long): Flow<List<MediaItemEntity>> = dao.observeAlbumMedia(albumId)
    fun observeAlbumsForMedia(mediaId: Long): Flow<List<AlbumEntity>> = dao.observeAlbumsForMedia(mediaId)

    fun createCameraCaptureTarget(): Pair<File, Uri> = storage.createCameraCaptureTarget()
    fun getShareUri(filePath: String): Uri? = storage.getShareUri(filePath)

    suspend fun importFromUris(uris: List<Uri>): Int {
        val items = storage.importFromUris(uris)
        if (items.isNotEmpty()) {
            dao.insertMediaList(items)
        }
        return items.size
    }

    suspend fun importCapturedPhoto(tempFile: File): Boolean {
        val item = storage.importCapturedPhoto(tempFile) ?: return false
        dao.insertMedia(item)
        return true
    }

    suspend fun importStarterSamples(): Int {
        val samples = storage.importStarterSamples()
        if (samples.isNotEmpty()) {
            dao.insertMediaList(samples)
        }
        return samples.size
    }

    suspend fun toggleFavorite(item: MediaItemEntity) {
        dao.setFavorite(item.id, !item.isFavorite)
    }

    suspend fun setFavoriteAll(ids: List<Long>) {
        if (ids.isNotEmpty()) dao.setFavoriteAll(ids)
    }

    suspend fun moveToTrash(ids: List<Long>) {
        if (ids.isNotEmpty()) dao.moveToTrash(ids, System.currentTimeMillis())
    }

    suspend fun restoreFromTrash(ids: List<Long>) {
        if (ids.isNotEmpty()) dao.restoreFromTrash(ids)
    }

    suspend fun permanentlyDelete(ids: List<Long>) {
        if (ids.isEmpty()) return
        val items = dao.getMediaByIds(ids)
        items.forEach { storage.deletePhysicalFiles(it) }
        dao.deleteByIds(ids)
    }

    suspend fun emptyTrash(): Int {
        val trashed = dao.getAllTrashedMediaOnce()
        if (trashed.isEmpty()) return 0
        trashed.forEach { storage.deletePhysicalFiles(it) }
        dao.deleteByIds(trashed.map { it.id })
        return trashed.size
    }

    suspend fun purgeExpiredTrash(retentionDays: Int = 30) {
        val cutoff = System.currentTimeMillis() - retentionDays * 24L * 60L * 60L * 1000L
        val expired = dao.getExpiredTrashedMediaOnce(cutoff)
        if (expired.isNotEmpty()) {
            expired.forEach { storage.deletePhysicalFiles(it) }
            dao.deleteByIds(expired.map { it.id })
        }
    }

    suspend fun setLocked(ids: List<Long>, locked: Boolean) {
        if (ids.isNotEmpty()) dao.setLocked(ids, locked)
    }

    suspend fun updateCaptionAndTags(mediaId: Long, caption: String, tags: String) {
        dao.updateCaptionAndTags(mediaId, caption.trim(), tags.trim())
    }

    suspend fun saveEditedPhoto(
        sourceItem: MediaItemEntity,
        spec: EditTransformSpec,
        saveAsCopy: Boolean
    ): Long? {
        val edited = storage.renderAndSaveEditedImage(sourceItem, spec, saveAsCopy) ?: return null
        return if (saveAsCopy) {
            dao.insertMedia(edited)
        } else {
            dao.updateMedia(edited)
            edited.id
        }
    }

    suspend fun createCollage(
        items: List<MediaItemEntity>,
        layout: CollageLayout,
        darkBorder: Boolean
    ): Long? {
        val collage = storage.createAndSaveCollage(items, layout, darkBorder) ?: return null
        return dao.insertMedia(collage)
    }

    suspend fun createAlbum(title: String, description: String = "", initialMediaIds: List<Long> = emptyList()): Long {
        val albumId = dao.insertAlbum(
            AlbumEntity(
                title = title.trim(),
                description = description.trim(),
                coverMediaId = initialMediaIds.firstOrNull()
            )
        )
        if (initialMediaIds.isNotEmpty()) {
            dao.insertAlbumMediaCrossRefs(
                initialMediaIds.map { AlbumMediaCrossRef(albumId = albumId, mediaId = it) }
            )
        }
        return albumId
    }

    suspend fun renameAlbum(albumId: Long, title: String, description: String) {
        dao.updateAlbumDetails(albumId, title.trim(), description.trim())
    }

    suspend fun deleteAlbum(albumId: Long) {
        dao.deleteAlbum(albumId)
    }

    suspend fun addMediaToAlbum(albumId: Long, mediaIds: List<Long>) {
        if (mediaIds.isEmpty()) return
        dao.insertAlbumMediaCrossRefs(
            mediaIds.map { AlbumMediaCrossRef(albumId = albumId, mediaId = it) }
        )
    }

    suspend fun removeMediaFromAlbum(albumId: Long, mediaIds: List<Long>) {
        if (mediaIds.isNotEmpty()) {
            dao.removeMediaFromAlbum(albumId, mediaIds)
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) = prefs.setThemeMode(mode)
    suspend fun setGridColumns(columns: Int) = prefs.setGridColumns(columns)
    suspend fun setLockedPin(pin: String) = prefs.setLockedPin(pin)
    suspend fun verifyLockedPin(pin: String): Boolean = prefs.verifyLockedPin(pin)
}
