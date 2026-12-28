package com.missionbreak56.arcadia8

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Cover art is cached on disk and decoded only near its display size.
 * One low-priority worker and a bounded LRU keep memory use predictable on 1 GB Android TVs.
 */
class Covers(context: Context) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val pool = Executors.newSingleThreadExecutor { r ->
        Thread(r, "arcadia-covers").apply { priority = Thread.MIN_PRIORITY }
    }
    private val pending = HashMap<String, MutableList<(Bitmap?) -> Unit>>()
    private val failed = HashSet<String>()
    private val memory = object : LruCache<String, Bitmap>(5 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun cached(game: Game, w: Int, h: Int): Bitmap? = memory.get(memKey(game, w, h))

    /** Drop stale artwork after metadata changes. */
    fun invalidate(game: Game) {
        val prefix = game.key + "@"
        memory.snapshot().keys.filter { it.startsWith(prefix) }.forEach { memory.remove(it) }
        failed.removeAll { it.startsWith(prefix) }
        File(Paths.covers(app), game.key + ".img").delete()
        File(Paths.covers(app), game.key + ".url").delete()
    }

    /** Calls back with the decoded bitmap, or null when no usable cover exists. */
    fun load(game: Game, w: Int, h: Int, callback: (Bitmap?) -> Unit) {
        if (!game.coverUrl.startsWith("https://") && !game.coverUrl.startsWith("custom:")) {
            callback(null)
            return
        }
        val mk = memKey(game, w, h)
        memory.get(mk)?.let { callback(it); return }
        if (mk in failed) {
            callback(null)
            return
        }
        pending[mk]?.let { it.add(callback); return }
        pending[mk] = mutableListOf(callback)
        pool.execute {
            val bmp = try {
                fetchAndDecode(game, w.coerceAtLeast(1), h.coerceAtLeast(1))
            } catch (_: Exception) {
                null
            }
            if (bmp != null && game.ambient == 0) game.ambient = vividColor(bmp)
            main.post {
                if (bmp != null) memory.put(mk, bmp) else failed.add(mk)
                pending.remove(mk)?.forEach { it(bmp) }
            }
        }
    }

    fun close() {
        pool.shutdownNow()
        pending.clear()
    }

    private fun memKey(game: Game, w: Int, h: Int) =
        game.key + "@" + w + "x" + h + ":" + game.coverUrl.hashCode()

    private fun fetchAndDecode(game: Game, w: Int, h: Int): Bitmap? {
        if (game.coverUrl.startsWith("custom:")) {
            return decodeFile(GameEdits.imageFile(app, game.key), w, h)
        }
        val dir = Paths.covers(app)
        if (!dir.exists() && !dir.mkdirs()) return null
        val file = File(dir, game.key + ".img")
        val marker = File(dir, game.key + ".url")
        val cachedUrl = runCatching { marker.readText() }.getOrNull()
        if (cachedUrl != game.coverUrl) {
            file.delete()
            marker.delete()
        }
        if (!file.isFile || file.length() == 0L) {
            val part = File(dir, game.key + ".img.part")
            try {
                downloadCover(game.coverUrl, part)
                if (!part.isFile || part.length() == 0L || !part.renameTo(file)) return null
                marker.writeText(game.coverUrl)
            } finally {
                part.delete()
            }
        }

        return decodeFile(file, w, h).also { bitmap ->
            // A corrupt remote cache must be removed so the next request can download it again.
            if (bitmap == null) {
                file.delete()
                marker.delete()
            }
        }
    }

    private fun decodeFile(file: File, w: Int, h: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null
        }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= w && bounds.outHeight / (sample * 2) >= h) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeFile(file.absolutePath, options)
    }

    /**
     * Downloads HTTPS artwork with bounded size and timeouts.
     * Redirects are accepted only when the final URL remains HTTPS.
     */
    private fun downloadCover(url: String, target: File) {
        require(url.startsWith("https://", ignoreCase = true)) { "Cover URL must use HTTPS" }
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 4_500
            readTimeout = 8_000
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("Accept", "image/*")
            setRequestProperty("User-Agent", "Arcadia8/1.0")
        }
        try {
            val status = connection.responseCode
            require(status in 200..299) { "Cover request failed with HTTP $status" }
            require(connection.url.protocol.equals("https", ignoreCase = true)) {
                "Refusing non-HTTPS cover redirect"
            }
            val length = connection.contentLengthLong
            require(length <= MAX_COVER_BYTES) { "Cover image exceeds size limit" }
            connection.inputStream.buffered().use { input ->
                target.outputStream().buffered().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_COVER_BYTES) { "Cover image exceeds size limit" }
                        output.write(buffer, 0, count)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val MAX_COVER_BYTES = 4L * 1024 * 1024

        /** A vivid colour sampled from a tiny thumbnail, not from a full-size bitmap. */
        fun vividColor(src: Bitmap): Int {
            val sample = Bitmap.createScaledBitmap(src, 12, 12, true)
            val hsv = FloatArray(3)
            var best = 0xFF444444.toInt()
            var bestScore = -1f
            var red = 0L
            var green = 0L
            var blue = 0L
            for (y in 0 until 12) for (x in 0 until 12) {
                val pixel = sample.getPixel(x, y)
                red += Color.red(pixel)
                green += Color.green(pixel)
                blue += Color.blue(pixel)
                Color.colorToHSV(pixel, hsv)
                val score = hsv[1] * minOf(1f, hsv[2] * 1.4f)
                if (score > bestScore) {
                    bestScore = score
                    best = pixel
                }
            }
            if (sample !== src) sample.recycle()
            if (bestScore < 0.25f) {
                val average = Color.rgb(
                    (red / 144).toInt(),
                    (green / 144).toInt(),
                    (blue / 144).toInt(),
                )
                Color.colorToHSV(average, hsv)
                hsv[2] = maxOf(hsv[2], 0.55f)
                return Color.HSVToColor(hsv)
            }
            Color.colorToHSV(best, hsv)
            hsv[1] = minOf(1f, hsv[1] * 1.1f)
            hsv[2] = maxOf(0.5f, hsv[2])
            return Color.HSVToColor(hsv)
        }
    }
}
