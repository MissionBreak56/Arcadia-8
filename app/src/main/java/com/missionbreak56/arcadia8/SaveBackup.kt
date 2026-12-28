package com.missionbreak56.arcadia8

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Saves only. ROMs, credentials and account tokens are never included. */
object SaveBackup {
    private const val MAX_FILE = 64L * 1024 * 1024
    private const val MAX_TOTAL = 256L * 1024 * 1024
    private const val MAX_ENTRIES = 4096

    fun export(context: Context, uri: Uri): Int {
        val files = listOf("saves" to Paths.saves(context), "states" to Paths.states(context),
            "custom" to GameEdits.directory(context))
            .flatMap { (folder, dir) ->
                dir.listFiles().orEmpty().map { it.name.removeSuffix(".bak") }.distinct()
                    .filter { SaveBackupNames.isAllowed("$folder/$it") }
                    .map { "$folder/$it" to File(dir, it) }
            }
        val stream = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw IOException("Não foi possível abrir o destino.")
        ZipOutputStream(stream.buffered()).use { zip ->
            var total = 0L
            for ((name, file) in files) {
                if (file.length() > MAX_FILE) throw IOException("Save muito grande.")
                val input = AtomicFile(file).openRead()
                zip.putNextEntry(ZipEntry(name).apply { time = file.lastModified() })
                input.use { total += copyBounded(it, zip, MAX_FILE) }
                if (total > MAX_TOTAL) throw IOException("Backup muito grande.")
                zip.closeEntry()
            }
        }
        return files.size
    }

    /** Stage and validate the entire archive before touching any live save. */
    fun restore(context: Context, uri: Uri): Int {
        val stage = File.createTempFile("save-restore-", ".tmp", context.cacheDir)
        if (!stage.delete() || !stage.mkdirs()) throw IOException("Não foi possível preparar a restauração.")
        val incoming = File(stage, "incoming").apply { mkdirs() }
        val previous = File(stage, "previous").apply { mkdirs() }
        val names = mutableListOf<String>()
        val applied = mutableListOf<String>()
        try {
            val source = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Não foi possível abrir o backup.")
            ZipInputStream(source.buffered()).use { zip ->
                var total = 0L
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name
                    if (entry.isDirectory || !SaveBackupNames.isAllowed(name) || name in names ||
                        names.size >= MAX_ENTRIES) throw IOException("Backup inválido.")
                    val file = File(incoming, name)
                    file.parentFile?.mkdirs()
                    val limit = when {
                        name.startsWith("custom/") && name.endsWith(".png") -> 3L * 1024 * 1024
                        name.startsWith("custom/") -> 64L * 1024
                        name.endsWith(".png") -> 1024L * 1024
                        else -> MAX_FILE
                    }
                    file.outputStream().use { total += copyBounded(zip, it, limit) }
                    if (entry.time > 0) file.setLastModified(entry.time)
                    if (file.length() == 0L || total > MAX_TOTAL) throw IOException("Backup inválido ou muito grande.")
                    names.add(name)
                    zip.closeEntry()
                }
            }
            if (names.isEmpty()) throw IOException("O backup não contém saves válidos.")
            for (name in names) {
                val destination = destination(context, name)
                val backup = File(previous, name)
                if (Paths.hasAtomicFile(destination)) {
                    backup.parentFile?.mkdirs()
                    AtomicFile(destination).openRead().use { input -> backup.outputStream().use { input.copyTo(it) } }
                    backup.setLastModified(destination.lastModified())
                }
                writeFrom(File(incoming, name), destination)
                applied.add(name)
            }
            return names.size
        } catch (error: Exception) {
            for (name in applied.asReversed()) {
                val destination = destination(context, name)
                val backup = File(previous, name)
                if (backup.isFile) runCatching { writeFrom(backup, destination) }
                else AtomicFile(destination).delete()
            }
            throw error
        } finally {
            stage.deleteRecursively()
        }
    }

    private fun destination(context: Context, name: String): File {
        val folder = when {
            name.startsWith("saves/") -> Paths.saves(context)
            name.startsWith("custom/") -> GameEdits.directory(context)
            else -> Paths.states(context)
        }
        return File(folder, name.substringAfter('/'))
    }

    private fun writeFrom(source: File, target: File) {
        val atomic = AtomicFile(target)
        val output = atomic.startWrite()
        try {
            source.inputStream().use { it.copyTo(output) }
            atomic.finishWrite(output)
            target.setLastModified(source.lastModified())
        } catch (error: Exception) {
            atomic.failWrite(output)
            throw error
        }
    }

    private fun copyBounded(input: InputStream, output: OutputStream, limit: Long): Long {
        val buffer = ByteArray(16 * 1024)
        var count = 0L
        while (true) {
            val size = input.read(buffer)
            if (size < 0) return count
            if (size == 0) continue
            count += size
            if (count > limit) throw IOException("Arquivo muito grande.")
            output.write(buffer, 0, size)
        }
    }
}
