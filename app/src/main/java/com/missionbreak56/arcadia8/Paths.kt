package com.missionbreak56.arcadia8

import android.content.Context
import android.util.AtomicFile
import java.io.FileOutputStream
import android.os.Environment
import java.io.File

object Paths {
    private const val MAX_SAVE_BYTES = 64 * 1024 * 1024
    fun importedRoms(c: Context) = dir(File(c.filesDir, "imported-roms"))
    fun saves(c: Context) = dir(File(c.filesDir, "saves"))
    fun states(c: Context) = dir(File(c.filesDir, "states"))
    fun system(c: Context) = dir(File(c.filesDir, "system"))
    fun covers(c: Context) = dir(File(c.cacheDir, "covers"))
    fun sram(c: Context, key: String) = File(saves(c), "$key.srm")
    fun autoState(c: Context, key: String) = File(states(c), "$key.auto.state")
    fun slotState(c: Context, key: String, slot: Int = 1) = File(states(c), "$key.slot${slot.coerceIn(1, 3)}.state")
    fun slotImage(c: Context, key: String, slot: Int) = File(states(c), "$key.slot${slot.coerceIn(1, 3)}.png")

    @Suppress("DEPRECATION")
    fun userRoms(system: ConsoleSystem): File =
        File(Environment.getExternalStorageDirectory(), "Roms/${system.id.uppercase()}")

    private fun dir(f: File): File {
        if (!f.isDirectory) f.mkdirs()
        return f
    }

    /**
     * Read through AtomicFile so an interrupted write can recover its previous backup.
     * The bounded stream prevents corrupt or unexpected files from exhausting memory.
     */
    fun readAtomic(target: File, maxBytes: Int = MAX_SAVE_BYTES): ByteArray? {
        if (!target.exists() && !File(target.path + ".bak").exists()) return null
        val atomic = AtomicFile(target)
        return runCatching {
            atomic.openRead().use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (count == 0) continue
                    total += count
                    if (total > maxBytes) throw java.io.IOException("Save file exceeds $maxBytes bytes")
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        }.getOrNull()
    }

    fun hasAtomicFile(target: File): Boolean =
        target.isFile || File(target.path + ".bak").isFile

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
