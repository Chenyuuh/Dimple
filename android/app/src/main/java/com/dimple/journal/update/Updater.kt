package com.dimple.journal.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * 从 GitHub Releases 取最新一版。
 * 约定：tag 形如 v1.0.2-3（3 是 versionCode），APK 资产名形如 dimple-1.0.2-3.apk。
 * Release 说明里可以放一行 sha256: <64 位十六进制>，有就校验。
 */
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val sizeBytes: Long,
    val sha256: String?,
)

object Updater {
    private const val LATEST =
        "https://api.github.com/repos/Chenyuuh/Dimple/releases/latest"

    private val TAG = Regex("""^v?(\d+(?:\.\d+)*)-(\d+)$""")
    private val ASSET = Regex("""dimple-(\d+(?:\.\d+)*)-(\d+)\.apk""")
    private val SHA = Regex("""sha256:\s*([0-9a-fA-F]{64})""")

    suspend fun check(currentVersionCode: Int): UpdateInfo? = withContext(Dispatchers.IO) {
        val conn = connect(LATEST)
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name")
            var name = ""
            var code = 0
            TAG.find(tag)?.let {
                name = it.groupValues[1]
                code = it.groupValues[2].toIntOrNull() ?: 0
            }
            val assets = json.optJSONArray("assets") ?: return@withContext null
            var apkUrl: String? = null
            var size = 0L
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val match = ASSET.find(asset.optString("name")) ?: continue
                val assetName = match.groupValues[1]
                val assetCode = match.groupValues[2].toIntOrNull() ?: continue
                if (code == 0) {
                    name = assetName
                    code = assetCode
                }
                if (assetCode != code) continue
                apkUrl = asset.optString("browser_download_url")
                size = asset.optLong("size")
                break
            }
            val url = apkUrl ?: return@withContext null
            if (code <= currentVersionCode) return@withContext null
            val text = json.optString("body")
            UpdateInfo(
                versionCode = code,
                versionName = name,
                notes = text.trim(),
                apkUrl = url,
                sizeBytes = size,
                sha256 = SHA.find(text)?.groupValues?.get(1),
            )
        } finally {
            conn.disconnect()
        }
    }

    suspend fun download(
        context: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, "dimple-${info.versionCode}.apk")
        val part = File(dir, "dimple-${info.versionCode}.part")
        val conn = connect(info.apkUrl)
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("下载失败（HTTP ${conn.responseCode}）")
            }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.sizeBytes
            part.outputStream().use { output ->
                conn.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    var lastPercent = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        written += read
                        if (total > 0) {
                            val percent = (written * 100 / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                withContext(Dispatchers.Main.immediate) { onProgress(percent) }
                            }
                        }
                    }
                }
            }
            if (part.length() < 1024) throw IllegalStateException("下载到的文件不完整")
            val expected = info.sha256
            if (expected != null) {
                val actual = sha256(part)
                if (!actual.equals(expected, ignoreCase = true)) {
                    part.delete()
                    throw IllegalStateException("文件校验没通过，请再试一次")
                }
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            target
        } finally {
            conn.disconnect()
        }
    }

    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun connect(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Dimple-Android")
            setRequestProperty("Accept", "application/vnd.github+json")
        }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
