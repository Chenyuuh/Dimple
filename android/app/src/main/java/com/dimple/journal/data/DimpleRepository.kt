package com.dimple.journal.data

import com.dimple.journal.domain.Clock
import com.dimple.journal.domain.Quotes
import com.dimple.journal.domain.WishWeight
import com.dimple.journal.media.PhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * 唯一的数据入口。UI 只跟它说话，不直接碰 DAO / 文件。
 */
class DimpleRepository(
    private val db: DimpleDatabase,
    private val photoStore: PhotoStore,
) {

    private val dayDao = db.dayDao()
    private val photoDao = db.photoDao()
    private val noteDao = db.noteDao()
    private val wishDao = db.wishDao()

    data class LibraryStats(
        val photos: Int = 0,
        val days: Int = 0,
        val bytes: Long = 0L,
        val wishes: Int = 0,
    )

    // ------------------------------------------------------------------ 今天

    fun observeDay(day: Long): Flow<DayMeta?> = dayDao.observe(day)

    fun observePhotosOfDay(day: Long): Flow<List<Photo>> = photoDao.observeDay(day)

    suspend fun ensureDay(day: Long): DayMeta {
        dayDao.get(day)?.let { return it }
        val index = Quotes.indexFor(day)
        val meta = DayMeta(
            epochDay = day,
            quoteIndex = index,
            quoteText = Quotes.all[index],
            createdAt = Clock.now(),
        )
        val id = dayDao.insertIgnore(meta)
        if (id > 0L) return meta.copy(id = id)
        return dayDao.get(day) ?: meta
    }

    suspend fun rerollQuote(day: Long): DayMeta {
        val current = ensureDay(day)
        val next = Quotes.nextIndex(current.quoteIndex)
        val updated = current.copy(quoteIndex = next, quoteText = Quotes.all[next])
        dayDao.update(updated)
        return updated
    }

    // ------------------------------------------------------------------ 照片

    fun observeAllPhotos(): Flow<List<Photo>> = photoDao.observeAll()

    suspend fun allPhotos(): List<Photo> = photoDao.all()

    suspend fun photoById(id: Long): Photo? = photoDao.byId(id)

    /** 把刚复制进来的照片登记进数据库。返回真正落库的张数。 */
    suspend fun recordPhotos(day: Long, imported: List<PhotoStore.Imported>): Int {
        if (imported.isEmpty()) return 0
        val now = Clock.now()
        var recorded = 0
        imported.forEach { item ->
            if (!item.file.isFile) return@forEach
            val takenAt = item.takenAt.takeIf { it in 1..(now + 86_400_000L) } ?: now
            photoDao.insert(
                Photo(
                    epochDay = day,
                    takenAt = takenAt,
                    path = item.file.name,
                    width = item.width,
                    height = item.height,
                ),
            )
            recorded++
        }
        return recorded
    }

    suspend fun setCaption(photoId: Long, caption: String) {
        val photo = photoDao.byId(photoId) ?: return
        photoDao.update(photo.copy(caption = caption.trim().take(80)))
    }

    suspend fun deletePhoto(photo: Photo) = withContext(Dispatchers.IO) {
        noteDao.deleteForPhoto(photo.id)
        photoDao.delete(photo.id)
        photoStore.delete(photo.path)
    }

    // ------------------------------------------------------------------ 留言

    fun observeAllNotes(): Flow<List<Note>> = noteDao.observeAll()

    suspend fun addNote(epochDay: Long, photoId: Long?, text: String): Boolean {
        val clean = text.trim()
        if (clean.isEmpty()) return false
        noteDao.insert(
            Note(
                photoId = photoId,
                epochDay = epochDay,
                text = clean.take(280),
                createdAt = Clock.now(),
            ),
        )
        return true
    }

    suspend fun deleteNote(note: Note) {
        noteDao.delete(note.id)
    }

    // ------------------------------------------------------------------ 愿望

    fun observeWishes(): Flow<List<Wish>> = wishDao.observeActive()

    suspend fun allWishes(): List<Wish> = wishDao.all()

    /**
     * 同一个愿望再写一次时不再新建圆，而是让它长大一点。
     * 这正是「最近输入最多」的来源。
     */
    suspend fun addWish(raw: String): Wish? {
        val clean = raw.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return null
        val now = Clock.now()
        val existing = wishDao.findByText(clean)
        if (existing != null) {
            val revived = existing.copy(
                count = existing.count + 1,
                achieved = false,
                lastWishedAt = now,
            )
            wishDao.update(revived)
            return revived
        }
        val wish = Wish(
            text = clean.take(80),
            count = 1,
            pinned = false,
            achieved = false,
            tint = wishDao.count() % WishWeight.tints,
            createdAt = now,
            lastWishedAt = now,
        )
        val id = wishDao.insert(wish)
        return wish.copy(id = id)
    }

    suspend fun wishAgain(wishId: Long): Wish? {
        val wish = wishDao.byId(wishId) ?: return null
        val updated = wish.copy(count = wish.count + 1, lastWishedAt = Clock.now())
        wishDao.update(updated)
        return updated
    }

    suspend fun setPinned(wishId: Long, pinned: Boolean) {
        val wish = wishDao.byId(wishId) ?: return
        wishDao.update(wish.copy(pinned = pinned))
    }

    suspend fun setAchieved(wishId: Long, achieved: Boolean) {
        val wish = wishDao.byId(wishId) ?: return
        wishDao.update(wish.copy(achieved = achieved))
    }

    suspend fun deleteWish(wishId: Long) {
        wishDao.delete(wishId)
    }

    // ------------------------------------------------------------------ 统计

    suspend fun stats(): LibraryStats = withContext(Dispatchers.IO) {
        val photos = photoDao.all()
        LibraryStats(
            photos = photos.size,
            days = photos.map { it.epochDay }.distinct().size,
            bytes = photoStore.totalBytes(),
            wishes = wishDao.count(),
        )
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        db.clearAllTables()
        photoStore.reset()
    }
}
