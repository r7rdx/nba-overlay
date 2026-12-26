package br.com.placarflutuante.nba

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object LogoLoader {
    private val memoryCache = object : LruCache<String, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun load(context: Context, url: String): Bitmap? {
        if (url.isBlank()) return null
        memoryCache.get(url)?.let { return it }

        val dir = File(context.cacheDir, "team_logos").apply { mkdirs() }
        val file = File(dir, "${sha256(url)}.png")
        if (file.exists()) {
            BitmapFactory.decodeFile(file.absolutePath)?.let {
                memoryCache.put(url, it)
                return it
            }
        }

        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
            conn.disconnect()
            if (bmp != null) {
                file.outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
                memoryCache.put(url, bmp)
            }
            bmp
        } catch (_: Exception) {
            null
        }
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
