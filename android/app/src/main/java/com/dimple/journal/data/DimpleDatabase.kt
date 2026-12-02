package com.dimple.journal.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DayMeta::class, Photo::class, Note::class, Wish::class],
    version = 1,
    exportSchema = true,
)
abstract class DimpleDatabase : RoomDatabase() {
    abstract fun dayDao(): DayDao
    abstract fun photoDao(): PhotoDao
    abstract fun noteDao(): NoteDao
    abstract fun wishDao(): WishDao

    companion object {
        @Volatile
        private var instance: DimpleDatabase? = null

        fun get(context: Context): DimpleDatabase =
            instance ?: synchronized(this) {
                instance ?: create(context.applicationContext).also { instance = it }
            }

        fun create(context: Context): DimpleDatabase =
            Room.databaseBuilder(context, DimpleDatabase::class.java, "dimple.db")
                // 升级即清库是绝对禁止的：照片和留言在这里，清了就找不回来。
                // 以后加表/加列时写 Migration 并加进这里。
                .build()
    }
}
