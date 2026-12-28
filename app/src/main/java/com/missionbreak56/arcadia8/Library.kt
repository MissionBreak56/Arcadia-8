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
        val cache = context.getSharedPreferences("scan", Context.MODE_PRIVATE)
        if (files.isEmpty()) {
            cache.edit().clear().apply()
            return emptyList()
        }
        val edit = cache.edit()
        val out = ArrayList<Pair<File, Pair<String, Long>>>()
        val keep = HashSet<String>()
        for (f in files) {
            // Keep only cache entries for files that are still valid ROM candidates.
            if (f.length() <= 16 || f.length() > MAX_ROM_BYTES) continue
            keep.add(f.absolutePath)
            val length = f.length()
            val modified = f.lastModified()
            val now = System.currentTimeMillis()
            val cached = cache.getString(f.absolutePath, null)
                ?.let { RomFingerprintCache.read(it, length, modified, now) }
            if (cached != null) {
                out.add(f to cached)
                continue
            }
            try {
                // Stream large ROMs through a small buffer instead of allocating up to 64 MB.
                val (sha, crc) = fingerprint(f)
                // Do not cache a fingerprint if the file changed while it was being read.
                if (f.length() != length || f.lastModified() != modified) {
                    edit.remove(f.absolutePath)
                    continue
                }
                edit.putString(
                    f.absolutePath,
                    RomFingerprintCache.encode(length, modified, sha, crc, now)
                )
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
            description = "", crc32 = crc, coverUrl = "", system = system,
        )
        // Older builds used CRC32 IDs. Move their battery/save-state files and library links once.
        val legacyId = "local:" + system.id + ":" + String.format("%08x", crc)
        val legacyKey = (system.id + "_" + legacyId).replace(Regex("[^A-Za-z0-9._-]"), "_")
        Prefs(context).migrateLegacyId(legacyId, game.id)
        Paths.migrateLegacyGameFiles(context, legacyKey, game.key)
        MetadataScraper.applyCached(context, game)
        GameEdits.apply(context, game)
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
}
