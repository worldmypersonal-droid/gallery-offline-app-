package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Query(
        "SELECT * FROM media_items WHERE isTrashed = 0 AND isLocked = 0 ORDER BY dateTakenMillis DESC, id DESC"
    )
    fun observeActiveMedia(): Flow<List<MediaItemEntity>>

    @Query(
        "SELECT * FROM media_items WHERE isFavorite = 1 AND isTrashed = 0 AND isLocked = 0 ORDER BY dateTakenMillis DESC"
    )
    fun observeFavorites(): Flow<List<MediaItemEntity>>

    @Query(
        "SELECT * FROM media_items WHERE isVideo = 1 AND isTrashed = 0 AND isLocked = 0 ORDER BY dateTakenMillis DESC"
    )
    fun observeVideos(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE isTrashed = 1 ORDER BY trashedAtMillis DESC, id DESC")
    fun observeTrashedMedia(): Flow<List<MediaItemEntity>>

    @Query(
        "SELECT * FROM media_items WHERE isLocked = 1 AND isTrashed = 0 ORDER BY dateTakenMillis DESC, id DESC"
    )
    fun observeLockedMedia(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE id = :id")
    suspend fun getMediaById(id: Long): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE id = :id")
    fun observeMediaById(id: Long): Flow<MediaItemEntity?>

    @Query("SELECT * FROM media_items WHERE id IN (:ids)")
    suspend fun getMediaByIds(ids: List<Long>): List<MediaItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedia(item: MediaItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMediaList(items: List<MediaItemEntity>): List<Long>

    @Update
    suspend fun updateMedia(item: MediaItemEntity)

    @Query("UPDATE media_items SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE media_items SET isFavorite = 1 WHERE id IN (:ids)")
    suspend fun setFavoriteAll(ids: List<Long>)

    @Query("UPDATE media_items SET isTrashed = 1, trashedAtMillis = :timestamp WHERE id IN (:ids)")
    suspend fun moveToTrash(ids: List<Long>, timestamp: Long)

    @Query("UPDATE media_items SET isTrashed = 0, trashedAtMillis = NULL WHERE id IN (:ids)")
    suspend fun restoreFromTrash(ids: List<Long>)

    @Query("UPDATE media_items SET isLocked = :locked WHERE id IN (:ids)")
    suspend fun setLocked(ids: List<Long>, locked: Boolean)

    @Query("UPDATE media_items SET caption = :caption, tags = :tags WHERE id = :id")
    suspend fun updateCaptionAndTags(id: Long, caption: String, tags: String)

    @Query("DELETE FROM media_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT * FROM media_items WHERE isTrashed = 1")
    suspend fun getAllTrashedMediaOnce(): List<MediaItemEntity>

    @Query("SELECT * FROM media_items WHERE isTrashed = 1 AND trashedAtMillis IS NOT NULL AND trashedAtMillis < :cutoffMillis")
    suspend fun getExpiredTrashedMediaOnce(cutoffMillis: Long): List<MediaItemEntity>

    // Albums
    @Query("SELECT * FROM albums ORDER BY createdAtMillis DESC")
    fun observeAllAlbums(): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM albums WHERE id = :albumId")
    fun observeAlbumById(albumId: Long): Flow<AlbumEntity?>

    @Query("SELECT * FROM album_media_cross_ref")
    fun observeAllAlbumCrossRefs(): Flow<List<AlbumMediaCrossRef>>

    @Query(
        """
        SELECT m.* FROM media_items m
        INNER JOIN album_media_cross_ref c ON m.id = c.mediaId
        WHERE c.albumId = :albumId AND m.isTrashed = 0 AND m.isLocked = 0
        ORDER BY m.dateTakenMillis DESC, m.id DESC
        """
    )
    fun observeAlbumMedia(albumId: Long): Flow<List<MediaItemEntity>>

    @Query(
        """
        SELECT a.* FROM albums a
        INNER JOIN album_media_cross_ref c ON a.id = c.albumId
        WHERE c.mediaId = :mediaId
        ORDER BY a.title ASC
        """
    )
    fun observeAlbumsForMedia(mediaId: Long): Flow<List<AlbumEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlbum(album: AlbumEntity): Long

    @Query("UPDATE albums SET title = :title, description = :description WHERE id = :albumId")
    suspend fun updateAlbumDetails(albumId: Long, title: String, description: String)

    @Query("UPDATE albums SET coverMediaId = :mediaId WHERE id = :albumId")
    suspend fun updateAlbumCover(albumId: Long, mediaId: Long?)

    @Query("DELETE FROM albums WHERE id = :albumId")
    suspend fun deleteAlbum(albumId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlbumMediaCrossRefs(refs: List<AlbumMediaCrossRef>)

    @Query("DELETE FROM album_media_cross_ref WHERE albumId = :albumId AND mediaId IN (:mediaIds)")
    suspend fun removeMediaFromAlbum(albumId: Long, mediaIds: List<Long>)
}
