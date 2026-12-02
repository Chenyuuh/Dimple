package com.dimple.journal.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * 小尺寸解码 + 位图缓存。时间轴里同一张图会反复进出屏幕，
 * 每次都全尺寸解码会明显卡顿，所以按目标宽度采样后缓存。
 */
object PhotoLoader {

    private const val MAX_CACHE_KB = 48 * 1024

    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
        override fun entryRemoved(
            evicted: Boolean,
            key: String,
            oldValue: Bitmap,
            newValue: Bitmap?,
        ) {
            if (evicted && oldValue !== newValue) oldValue.recycle()
        }
    }

    suspend fun load(file: File, targetPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        if (!file.isFile) return@withContext null
        val key = "${file.absolutePath}@$targetPx"
        cache.get(key)?.let { return@withContext it }
        val bitmap = decode(file, targetPx) ?: return@withContext null
        cache.put(key, bitmap)
        bitmap
    }

    private fun decode(file: File, targetPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > targetPx * 2) sample *= 2

        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }.getOrNull()
    }
}

@Composable
fun rememberPhotoBitmap(name: String, targetPx: Int): ImageBitmap? {
    val context = LocalContext.current
    val state = produceState<ImageBitmap?>(initialValue = null, name, targetPx) {
        val file = File(File(context.filesDir, "photos"), name)
        value = PhotoLoader.load(file, targetPx)?.asImageBitmap()
    }
    return state.value
}
