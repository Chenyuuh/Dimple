package com.dimple.journal.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DayDao {
    @Query("SELECT * FROM day_meta WHERE epochDay = :day LIMIT 1")
    suspend fun get(day: Long): DayMeta?

    @Query("SELECT * FROM day_meta WHERE epochDay = :day LIMIT 1")
    fun observe(day: Long): Flow<DayMeta?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(meta: DayMeta): Long

    @Update
    suspend fun update(meta: DayMeta)

    @Query("SELECT * FROM day_meta")
    suspend fun all(): List<DayMeta>

    @Query("DELETE FROM day_meta")
    suspend fun clear()
}

@Dao
interface PhotoDao {
    @Query("SELECT * FROM photos ORDER BY epochDay DESC, takenAt ASC, id ASC")
    fun observeAll(): Flow<List<Photo>>

    @Query("SELECT * FROM photos WHERE epochDay = :day ORDER BY takenAt ASC, id ASC")
    fun observeDay(day: Long): Flow<List<Photo>>

    @Query("SELECT * FROM photos WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): Photo?

    @Query("SELECT * FROM photos ORDER BY epochDay DESC, takenAt ASC")
    suspend fun all(): List<Photo>

    @Query("SELECT * FROM photos WHERE epochDay = :day ORDER BY takenAt ASC")
    suspend fun day(day: Long): List<Photo>

    @Insert
    suspend fun insert(photo: Photo): Long

    @Update
    suspend fun update(photo: Photo)

    @Query("DELETE FROM photos WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM photos")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM photos WHERE epochDay = :day")
    suspend fun countOfDay(day: Long): Int

    @Query("DELETE FROM photos")
    suspend fun clear()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<Note>>

    @Query("SELECT * FROM notes ORDER BY createdAt ASC")
    suspend fun all(): List<Note>

    @Insert
    suspend fun insert(note: Note): Long

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM notes WHERE photoId = :photoId")
    suspend fun deleteForPhoto(photoId: Long)

    @Query("DELETE FROM notes")
    suspend fun clear()
}

@Dao
interface WishDao {
    @Query("SELECT * FROM wishes WHERE achieved = 0")
    fun observeActive(): Flow<List<Wish>>

    @Query("SELECT * FROM wishes ORDER BY createdAt ASC")
    suspend fun all(): List<Wish>

    @Query("SELECT * FROM wishes WHERE text = :text LIMIT 1")
    suspend fun findByText(text: String): Wish?

    @Query("SELECT * FROM wishes WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): Wish?

    @Query("SELECT COUNT(*) FROM wishes")
    suspend fun count(): Int

    @Insert
    suspend fun insert(wish: Wish): Long

    @Update
    suspend fun update(wish: Wish)

    @Query("DELETE FROM wishes WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM wishes")
    suspend fun clear()
}
