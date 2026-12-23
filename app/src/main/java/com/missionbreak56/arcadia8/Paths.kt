package com.missionbreak56.arcadia8

import android.content.Context
import android.os.Environment
import java.io.File

object Paths {
    fun roms(c: Context) = dir(File(c.filesDir, "roms"))
    fun importedRoms(c: Context) = dir(File(c.filesDir, "imported-roms"))
    fun saves(c: Context) = dir(File(c.filesDir, "saves"))
    fun states(c: Context) = dir(File(c.filesDir, "states"))
    fun system(c: Context) = dir(File(c.filesDir, "system"))
    fun covers(c: Context) = dir(File(c.cacheDir, "covers"))
    fun installedRom(c: Context, g: Game) = File(roms(c), g.key + "." + g.system.romExtension)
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
        val tmp = File(target.parentFile, target.name + ".tmp")
        return try {
            tmp.outputStream().use { it.write(bytes) }
            tmp.renameTo(target) || run { target.delete(); tmp.renameTo(target) }
        } catch (e: Exception) {
            tmp.delete()
            false
        }
    }

    /** Stream a staged file into place without allocating its contents in memory. */
    fun writeAtomic(target: File, source: File): Boolean {
        val tmp = File(target.parentFile, target.name + ".tmp")
        return try {
            source.inputStream().use { input ->
                tmp.outputStream().buffered(64 * 1024).use { output ->
                    input.copyTo(output, 64 * 1024)
                }
            }
            tmp.renameTo(target) || run { target.delete(); tmp.renameTo(target) }
        } catch (e: Exception) {
            tmp.delete()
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
                if (!legacy.renameTo(current)) {
                    legacy.copyTo(current, overwrite = false)
                    if (current.length() == legacy.length()) legacy.delete()
                    else current.delete()
                }
            }
        }
    }
}`n