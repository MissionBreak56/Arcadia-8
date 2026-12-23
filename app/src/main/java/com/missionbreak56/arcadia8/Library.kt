package com.missionbreak56.arcadia8

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.security.MessageDigest
import java.util.zip.CRC32

/** Loads bundled per-console catalogs and scans the user ROM folders. Runs on a background thread. */
object Library {
    private const val TAG = "RetroLibrary"
    private const val MAX_ROM_BYTES = 64 * 1024 * 1024

    fun load(context: Context, canReadSdcard: Boolean): List<Game> {
        installBundledRoms(context)
        val catalog = emptyList<Game>()
        for (g in catalog) {
            val f = Paths.installedRom(context, g)
            if (f.isFile && f.length() > 0) g.romFile = f
        }
        val bySha = catalog.filter { it.sha256.isNotEmpty() }
            .associateBy { "${it.system.id}:${it.sha256}" }
        val local = ArrayList<Game>()
        val seen = HashSet<String>()
        for (file in scanUserRoms(context, canReadSdcard)) {
            val (sha, crc) = file.second
            val system = ConsoleSystem.fromFileName(file.first.name) ?: continue
            val match = bySha["${system.id}:$sha"]
            if (match != null) {
                if (match.romFile == null) match.romFile = file.first
                continue
            }
            val id = "local:" + system.id + ":" + sha
            if (!seen.add(id)) continue
            local.add(localGame(context, file.first, id, crc, system).also { it.romFile = file.first })
        }
        return (catalog + local).sortedBy { it.title.lowercase() }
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

    private fun readCatalog(context: Context): List<Game> = ConsoleSystem.entries.flatMap { system ->
        val text = try {
            context.assets.open("catalog/${system.id}.json").bufferedReader().use { it.readText() }
        } catch (_: Exception) { return@flatMap emptyList() }
        try {
            val root = JSONTokener(text).nextValue()
            val arr: JSONArray = when (root) {
                is JSONArray -> root
                is JSONObject -> root.optJSONArray("games") ?: JSONArray()
                else -> JSONArray()
            }
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { parseEntry(it, system) } }
        } catch (e: Exception) {
            Log.w(TAG, "bad ${system.id} catalog", e)
            emptyList()
        }
    }

    private fun parseEntry(o: JSONObject, catalogSystem: ConsoleSystem): Game? {
        val id = o.str("id")
        val title = o.str("title")
        val url = o.str("download_url")
        if (id.isEmpty() || title.isEmpty() || url.isEmpty()) return null
        return Game(
            id = id, title = title, author = o.str("author"), year = o.str("year"),
            genre = o.str("genre"), players = o.str("players"), description = o.str("description"),
            license = o.str("license"), sourcePage = o.str("source_page"), downloadUrl = url,
            zipEntry = o.str("zip_entry").ifEmpty { null }, sha256 = o.str("rom_sha256").lowercase(),
            crc32 = parseCrc(o.opt("rom_crc32")), mapper = o.str("mapper"), coverUrl = o.str("cover_url"),
            fromCatalog = true, system = ConsoleSystem.fromId(o.str("system").ifEmpty { catalogSystem.id }),
        )
    }

    private fun JSONObject.str(name: String): String {
        val v = opt(name)
        return if (v == null || v == JSONObject.NULL) "" else v.toString().trim()
    }

    private fun parseCrc(v: Any?): Long = when (v) {
        is Number -> v.toLong() and 0xFFFFFFFFL
        is String -> v.trim().removePrefix("0x").removePrefix("0X").toLongOrNull(16) ?: 0L
        else -> 0L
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