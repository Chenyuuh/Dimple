package com.dimple.journal.data

import android.content.Context
import android.net.Uri
import com.dimple.journal.domain.Clock
import com.dimple.journal.media.PhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 备份是一个 zip：
 *   dimple.json   全部文字（天、照片索引、留言、愿望）
 *   photos/       原样搬走的照片
 *
 * 恢复是「整包替换」：先清空，再写回。这样不会出现半新半旧的时间轴。
 */
class BackupService(
    private val context: Context,
    private val db: DimpleDatabase,
    private val photoStore: PhotoStore,
) {

    data class Summary(
        val days: Int,
        val photos: Int,
        val notes: Int,
        val wishes: Int,
    )

    suspend fun export(uri: Uri): Summary = withContext(Dispatchers.IO) {
        val days = db.dayDao().all()
        val photos = db.photoDao().all()
        val notes = db.noteDao().all()
        val wishes = db.wishDao().all()

        val root = JSONObject()
            .put("app", "Dimple")
            .put("schema", SCHEMA)
            .put("exportedAt", Clock.now())

        root.put("days", JSONArray().apply {
            days.forEach { day ->
                put(JSONObject().apply {
                    put("epochDay", day.epochDay)
                    put("quoteIndex", day.quoteIndex)
                    put("quoteText", day.quoteText)
                    put("createdAt", day.createdAt)
                })
            }
        })

        root.put("photos", JSONArray().apply {
            photos.forEach { photo ->
                put(JSONObject().apply {
                    put("epochDay", photo.epochDay)
                    put("takenAt", photo.takenAt)
                    put("path", photo.path)
                    put("caption", photo.caption)
                    put("width", photo.width)
                    put("height", photo.height)
                })
            }
        })

        root.put("notes", JSONArray().apply {
            notes.forEach { note ->
                put(JSONObject().apply {
                    put("photoPath", note.photoId?.let { id -> photos.firstOrNull { it.id == id }?.path } ?: JSONObject.NULL)
                    put("epochDay", note.epochDay)
                    put("text", note.text)
                    put("createdAt", note.createdAt)
                })
            }
        })

        root.put("wishes", JSONArray().apply {
            wishes.forEach { wish ->
                put(JSONObject().apply {
                    put("text", wish.text)
                    put("count", wish.count)
                    put("pinned", wish.pinned)
                    put("achieved", wish.achieved)
                    put("tint", wish.tint)
                    put("createdAt", wish.createdAt)
                    put("lastWishedAt", wish.lastWishedAt)
                })
            }
        })

        val output = context.contentResolver.openOutputStream(uri)
            ?: error("写不进这个位置，换个文件夹试试。")
        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            val json = root.toString().toByteArray(Charsets.UTF_8)
            zip.putNextEntry(ZipEntry(JSON_ENTRY))
            zip.write(json)
            zip.closeEntry()

            photos.forEach { photo ->
                val file = photoStore.fileOf(photo.path)
                if (!file.isFile) return@forEach
                zip.putNextEntry(ZipEntry("$PHOTO_DIR/${photo.path}"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }

        Summary(days.size, photos.size, notes.size, wishes.size)
    }

    suspend fun restore(uri: Uri): Summary = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri)
            ?: error("打不开这个文件。")

        var payload: JSONObject? = null
        val photoNames = linkedSetOf<String>()

        ZipInputStream(BufferedInputStream(input)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                if (name == JSON_ENTRY) {
                    val bytes = zip.readBytes()
                    payload = JSONObject(String(bytes, Charsets.UTF_8))
                } else if (!entry.isDirectory && name.startsWith("$PHOTO_DIR/")) {
                    val photoName = name.removePrefix("$PHOTO_DIR/")
                    if (photoName.isNotBlank() && !photoName.contains('/') && !photoName.contains('\\')) {
                        val bytes = zip.readBytes()
                        if (photoStore.importBackupPhoto(photoName, bytes)) {
                            photoNames += photoName
                        }
                    }
                }
                zip.closeEntry()
            }
        }

        val root = payload ?: error("这个压缩包里没有 dimple.json。")
        val schema = root.optInt("schema", -1)
        if (schema != SCHEMA) {
            error("备份格式版本不匹配（$schema）。")
        }

        val dayArray = root.optJSONArray("days") ?: JSONArray()
        val photoArray = root.optJSONArray("photos") ?: JSONArray()
        val noteArray = root.optJSONArray("notes") ?: JSONArray()
        val wishArray = root.optJSONArray("wishes") ?: JSONArray()

        photoStore.keepOnly(photoNames)
        db.clearAllTables()

        var days = 0
        for (i in 0 until dayArray.length()) {
            val obj = dayArray.optJSONObject(i) ?: continue
            val epochDay = obj.optLong("epochDay")
            if (epochDay <= 0L) continue
            val index = obj.optInt("quoteIndex", 0)
            db.dayDao().insertIgnore(
                DayMeta(
                    epochDay = epochDay,
                    quoteIndex = index,
                    quoteText = obj.optString("quoteText", ""),
                    createdAt = obj.optLong("createdAt", Clock.now()),
                ),
            )
            days++
        }

        val idByPath = mutableMapOf<String, Long>()
        var photos = 0
        for (i in 0 until photoArray.length()) {
            val obj = photoArray.optJSONObject(i) ?: continue
            val path = obj.optString("path", "")
            if (path.isBlank()) continue
            val newId = db.photoDao().insert(
                Photo(
                    epochDay = obj.optLong("epochDay"),
                    takenAt = obj.optLong("takenAt", Clock.now()),
                    path = path,
                    caption = obj.optString("caption", ""),
                    width = obj.optInt("width", 0),
                    height = obj.optInt("height", 0),
                ),
            )
            idByPath[path] = newId
            photos++
        }

        var notes = 0
        for (i in 0 until noteArray.length()) {
            val obj = noteArray.optJSONObject(i) ?: continue
            val text = obj.optString("text", "")
            if (text.isBlank()) continue
            val photoPath = if (obj.isNull("photoPath")) null else obj.optString("photoPath", "")
            db.noteDao().insert(
                Note(
                    photoId = photoPath?.let { idByPath[it] },
                    epochDay = obj.optLong("epochDay"),
                    text = text,
                    createdAt = obj.optLong("createdAt", Clock.now()),
                ),
            )
            notes++
        }

        var wishes = 0
        for (i in 0 until wishArray.length()) {
            val obj = wishArray.optJSONObject(i) ?: continue
            val text = obj.optString("text", "").trim()
            if (text.isBlank()) continue
            db.wishDao().insert(
                Wish(
                    text = text,
                    count = obj.optInt("count", 1).coerceAtLeast(1),
                    pinned = obj.optBoolean("pinned", false),
                    achieved = obj.optBoolean("achieved", false),
                    tint = obj.optInt("tint", 0),
                    createdAt = obj.optLong("createdAt", Clock.now()),
                    lastWishedAt = obj.optLong("lastWishedAt", Clock.now()),
                ),
            )
            wishes++
        }

        Summary(days, photos, notes, wishes)
    }

    /** 给「导出」建议一个文件名。 */
    fun suggestedFileName(): String {
        val day = Clock.todayEpochDay()
        val raw = Clock.monthDotDay(day).replace('.', '-')
        return "Dimple-$raw.zip"
    }

    companion object {
        private const val SCHEMA = 1
        private const val JSON_ENTRY = "dimple.json"
        private const val PHOTO_DIR = "photos"
    }
}
