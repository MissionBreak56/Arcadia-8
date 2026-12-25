package com.missionbreak56.arcadia8

import android.content.Context
import android.util.AtomicFile
import java.io.FileOutputStream
import android.os.Environment
import java.io.File

object Paths {
    fun importedRoms(c: Context) = dir(File(c.filesDir, "imported-roms"))
    fun saves(c: Context) = dir(File(c.filesDir, "saves"))
    fun states(c: Context) = dir(File(c.filesDir, "states"))
    fun system(c: Context) = dir(File(c.filesDir, "system"))
    fun covers(c: Context) = dir(File(c.cacheDir, "covers"))
    fun sram(c: Context, key: String) = File(saves(c), "$key.srm")
    fun autoState(c: Context, key: String) = File(states(c), "$key.auto.state")
    fun slotState(c: Context, key: String, slot: Int = 1) = File(states(c), "$key.slot${slot.coerceIn(1, 3)}.state")

    @Suppress("DEPRECATION")
    fun userRoms(system: ConsoleSystem): File =
        File(Environment.getExternalStorageDirectory(), "Roms/${system.id.uppercase()}")

    private fun dir(f: File): File {
        if (!f.isDirectory) f.mkdirs()
        return f
    }

    fun writeAtomic(target: File, bytes: ByteArray): Boolean {
        val atomic = AtomicFile(target)
        var stream: FileOutputStream? = null
        return try {
            stream = atomic.startWrite()
            stream.write(bytes)
            atomic.finishWrite(stream)
            true
        } catch (e: Exception) {
            stream?.let { output -> runCatching { atomic.failWrite(output) } }
            false
        }
    }

    /** Preserve battery and save states created by the previous CRC32-based local game IDs. */
    fun migrateLegacyGameFiles(context: Context, oldKey: String, newKey: String) {
        if (oldKey == newKey) return
        val candidates = buildList {
            add(File(saves(context), "$oldKey.srm") to File(saves(context), "$newKey.srm"))
            add(File(states(context), "$oldKey.auto.state") to File(states(context), "$newKey.auto.state"))
            for (slot in 1..3) {
                add(
                    File(states(context), "$oldKey.slot$slot.state") to
                        File(states(context), "$newKey.slot$slot.state")
                )
            }
        }
        for ((legacy, current) in candidates) {
            if (!legacy.isFile || current.exists()) continue
            runCatching {
                if (legacy.renameTo(current)) return@runCatching
                if (copyAtomic(legacy, current)) legacy.delete()
            }
        }
    }

    /** Copy a legacy save without exposing a partially written destination after interruption. */
    private fun copyAtomic(source: File, target: File): Boolean {
        val atomic = AtomicFile(target)
        var stream: FileOutputStream? = null
        return try {
            val output = atomic.startWrite()
            stream = output
            val copied = source.inputStream().buffered().use { it.copyTo(output) }
            if (copied != source.length()) throw java.io.IOException("Incomplete legacy save copy")
            atomic.finishWrite(output)
            stream = null
            true
        } catch (e: Exception) {
            stream?.let { output -> runCatching { atomic.failWrite(output) } }
            false
        }
    }
}
