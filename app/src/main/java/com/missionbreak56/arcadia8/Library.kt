package com.missionbreak56.arcadia8

import android.content.Context
import android.util.Log
import java.io.File
import java.security.MessageDigest
import java.util.zip.CRC32

/** Scans user-provided ROM folders. Runs on a background thread. */
object Library {
    private const val TAG = "RetroLibrary"
    private const val MAX_ROM_BYTES = 64 * 1024 * 1024

    fun load(context: Context, canReadSdcard: Boolean): List<Game> {
        installBundledRoms(context)
        val local = ArrayList<Game>()
        val seen = HashSet<String>()
        for (file in scanUserRoms(context, canReadSdcard)) {
            val (sha, crc) = file.second
            val system = ConsoleSystem.fromFileName(file.first.name) ?: continue
            val id = "local:" + system.id + ":" + sha
            if (!seen.add(id)) continue
            local.add(localGame(context, file.first, id, crc, system).also { it.romFile = file.first })
        }
        return local.sortedBy { it.title.lowercase() }
    }

    private fun installBundledRoms(context: Context) {
        val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
        if (prefs.getBoolean("bundled_roms_installed", false)) return
        val defaults = listOf(
            "Metroid Fusion (BR) (www.romsportugues.com).gba" to ConsoleSystem.GBA,
            "Super Mario World (USA) (PT-BR).sfc" to ConsoleSystem.SNES,
        )
        for ((name, system) in defaults) {
            val target = File(Paths.importedRoms(context), name)
            if (target.isFile && target.length() > 16) continue
            try {
                context.assets.open("roms/$name").use { input -> target.outputStream().use { input.copyTo(it) } }
            } catch (e: Exception) { Log.e(TAG, "Could not install bundled ROM $name", e) }
        }
        prefs.edit().putBoolean("bundled_roms_installed", true).apply()
    }

    /** (file, (sha256, crc32)) for readable ROMs in all supported console folders. */
    private fun scanUserRoms(context: Context, canReadSdcard: Boolean): List<Pair<File, Pair<String, Long>>> {
        val files = ConsoleSystem.entries.flatMap { system ->
            val imported = Paths.importedRoms(context).listFiles { f ->
                f.isFile && ConsoleSystem.fromFileName(f.name) == system
            }?.toList().orEmpty()
            val external = if (canReadSdcard) Paths.userRoms(system).listFiles { f ->
                f.isFile && ConsoleSystem.fromFileName(f.name) == system
            }?.toList().orEmpty() else emptyList()
            imported + external
        }
        if (files.isEmpty()) return emptyList()
        val cache = context.getSharedPreferences("scan", Context.MODE_PRIVATE)
        val edit = cache.edit()
        val out = ArrayList<Pair<File, Pair<String, Long>>>()
        val keep = HashSet<String>()
        for (f in files) {
            if (f.length() <= 16 || f.length() > MAX_ROM_BYTES) continue
            val stamp = "${f.length()}:${f.lastModified()}"
            keep.add(f.absolutePath)
            val cached = cache.getString(f.absolutePath, null)?.split('|')
            if (cached != null && cached.size == 3 && cached[0] == stamp) {
                out.add(f to (cached[1] to cached[2].toLong()))
                continue
            }
            try {
                // Stream large ROMs through a small buffer instead of allocating up to 64 MB.
                val (sha, crc) = fingerprint(f)
                edit.putString(f.absolutePath, "$stamp|$sha|$crc")
                out.add(f to (sha to crc))
            } catch (e: Exception) {
                Log.w(TAG, "cannot read $f", e)
            }
        }
        for (k in cache.all.keys) if (k !in keep) edit.remove(k)
        edit.apply()
        return out
    }

    private fun localGame(context: Context, file: File, id: String, crc: Long, system: ConsoleSystem): Game {
        val title = MetadataScraper.cleanRomTitle(file.nameWithoutExtension)
        val game = Game(
            id = id, title = title, author = "", year = "", genre = "", players = "",
            description = "", license = "", sourcePage = "", downloadUrl = "", zipEntry = null,
            sha256 = "", crc32 = crc, mapper = "", coverUrl = "", fromCatalog = false, system = system,
        )
        // Older builds used CRC32 IDs. Move their battery/save-state files and library links once.
        val legacyId = "local:${system.id}:${"%08x".format(crc)}"
        val legacyKey = (system.id + "_" + legacyId).replace(Regex("[^A-Za-z0-9._-]"), "_")
        Prefs(context).migrateLegacyId(legacyId, game.id)
        Paths.migrateLegacyGameFiles(context, legacyKey, game.key)
        MetadataScraper.applyCached(context, game)
        return game
    }

    private fun fingerprint(file: File): Pair<String, Long> {
        val digest = MessageDigest.getInstance("SHA-256")
        val crc = CRC32()
        file.inputStream().buffered(64 * 1024).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
                crc.update(buffer, 0, count)
            }
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        return hash to crc.value
    }

    fun sha256File(file: File): String = fingerprint(file).first

    fun sha256Hex(bytes: ByteArray): String {
        val d = MessageDigest.getInstance("SHA-256").digest(bytes)
        return d.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }
}`n