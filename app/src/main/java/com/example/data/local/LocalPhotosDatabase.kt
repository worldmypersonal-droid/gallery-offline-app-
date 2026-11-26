package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MediaItemEntity::class,
        AlbumEntity::class,
        AlbumMediaCrossRef::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LocalPhotosDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao

    companion object {
        @Volatile
        private var INSTANCE: LocalPhotosDatabase? = null

        fun getInstance(context: Context): LocalPhotosDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalPhotosDatabase::class.java,
                    "local_photos_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
