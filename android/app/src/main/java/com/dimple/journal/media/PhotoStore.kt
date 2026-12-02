package com.dimple.journal.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 照片只存在应用私有目录里。
 * 从相册拿到的图先复制进来、按 EXIF 转正、缩到长边 2000px 再落盘，
 * 这样删掉原图、拔掉 SD 卡、系统清理相册缓存都不会让时间轴变空。
 */
class PhotoStore(private val context: Context) {

    data class Imported(
        val file: File,
        val width: Int,
        val height: Int,
        val takenAt: Long,
    )

    private val dir: File
        get() = File(context.filesDir, "photos").also { if (!it.exists()) it.mkdirs() }

    private val authority: String = "${context.packageName}.fileprovider"

    fun createCaptureFile(now: Long = System.currentTimeMillis()): File =
        File(dir, "p_${now}_${(100..999).random()}.jpg")

    fun fileOf(name: String): File = File(dir, name)

    fun exists(name: String): Boolean = fileOf(name).isFile

    fun uriFor(file: File): Uri = FileProvider.getUriForFile(context, authority, file)

    suspend fun normalizeCapture(file: File): Imported? = withContext(Dispatchers.IO) {
        if (!file.isFile || file.length() == 0L) {
            file.delete()
            return@withContext null
        }
        val takenAt = readExifMillis(file) ?: file.lastModified()
        val dims = runCatching { writeScaled(file) }.getOrNull() ?: return@withContext null
        Imported(file, dims.first, dims.second, takenAt)
    }

    suspend fun importUri(uri: Uri): Imported? = withContext(Dispatchers.IO) {
        runCatching {
            val target = createCaptureFile()
            val opened = context.contentResolver.openInputStream(uri)
                ?: return@runCatching null
            opened.use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
            if (target.length() == 0L) {
                target.delete()
                return@runCatching null
            }
            val takenAt = readExifMillis(target) ?: System.currentTimeMillis()
            val dims = writeScaled(target) ?: run {
                target.delete()
                return@runCatching null
            }
            Imported(target, dims.first, dims.second, takenAt)
        }.getOrNull()
    }

    fun delete(name: String) {
        runCatching { fileOf(name).delete() }
    }

    fun totalBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

    fun fileCount(): Int = dir.listFiles()?.count { it.isFile } ?: 0

    /** 备份导入：把 zip 里的图片按原文件名放回来。 */
    suspend fun importBackupPhoto(name: String, bytes: ByteArray): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val target = File(dir, name)
                target.outputStream().use { it.write(bytes) }
                target.length() > 0L
            }.getOrDefault(false)
        }

    fun reset() {
        dir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    /** 备份恢复后，只留下备份里出现过的文件。 */
    fun keepOnly(names: Set<String>) {
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in names) runCatching { file.delete() }
        }
    }

    // ---------------------------------------------------------------------
    // 解码 / 转正 / 缩图
    // ---------------------------------------------------------------------

    private fun writeScaled(file: File): Pair<Int, Int>? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_EDGE) sample *= 2

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bitmap = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        bitmap = rotateForExif(bitmap, orientationOf(file))

        val longEdge = max(bitmap.width, bitmap.height)
        if (longEdge > MAX_EDGE) {
            val scale = MAX_EDGE.toFloat() / longEdge
            val scaled = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).roundToInt().coerceAtLeast(1),
                (bitmap.height * scale).roundToInt().coerceAtLeast(1),
                true,
            )
            if (scaled !== bitmap) bitmap.recycle()
            bitmap = scaled
        }

        val width = bitmap.width
        val height = bitmap.height
        val tmp = File(file.parentFile, file.name + ".tmp")
        val written = runCatching {
            FileOutputStream(tmp).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
        }.isSuccess
        bitmap.recycle()

        if (!written || tmp.length() == 0L) {
            tmp.delete()
            return null
        }
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
        return width to height
    }

    private fun orientationOf(file: File): Int = runCatching {
        ExifInterface(file.absolutePath)
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun rotateForExif(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            else -> return source
        }
        return runCatching {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
                .also { if (it !== source) source.recycle() }
        }.getOrDefault(source)
    }

    private fun readExifMillis(file: File): Long? {
        val exif = runCatching { ExifInterface(file.absolutePath) }.getOrNull() ?: return null
        val raw = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
            ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
            ?: return null
        val format = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
        val millis = runCatching { format.parse(raw)?.time }.getOrNull() ?: return null
        // 相机没设时钟、或时区写错时会得到离谱的时间，宁可退回文件时间。
        if (millis < MIN_VALID || millis > System.currentTimeMillis() + 86_400_000L) return null
        return millis
    }

    private companion object {
        const val MAX_EDGE = 2000
        const val MIN_VALID = 946_684_800_000L // 2000-01-01
    }
}
