package com.missionbreak56.arcadia8

import android.graphics.Color
import java.io.File

/** A catalog entry or a user-owned ROM file from /sdcard/Roms/<console>. */
class Game(
    val id: String,
    var title: String,
    var author: String,
    var year: String,
    var genre: String,
    val players: String,
    var description: String,
    val license: String,
    val sourcePage: String,
    val downloadUrl: String,
    val zipEntry: String?,
    val sha256: String,
    val crc32: Long,
    val mapper: String,
    var coverUrl: String,
    val fromCatalog: Boolean,
    val system: ConsoleSystem = ConsoleSystem.NES,
) {
    @Volatile var romFile: File? = null
    var progress = -1f
    var error: String? = null
    var ambient = 0
    val key: String = (system.id + "_" + id).replace(Regex("[^A-Za-z0-9._-]"), "_")
    val installed: Boolean get() = romFile != null
    val manualOnly: Boolean = fromCatalog && downloadUrl.substringBefore('?').endsWith(".rar", ignoreCase = true)
    val downloading: Boolean get() = progress >= 0f
    val baseColor: Int by lazy {
        val seed = if (crc32 != 0L) crc32 else id.hashCode().toLong() and 0xFFFFFFFFL
        val hue = (seed % 360L).toFloat()
        val sat = 0.45f + ((seed shr 9) % 30L) / 100f
        Color.HSVToColor(floatArrayOf(hue, sat, 0.62f))
    }
}`n