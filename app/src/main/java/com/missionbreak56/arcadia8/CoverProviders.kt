package com.missionbreak56.arcadia8

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Public artwork catalogs. No account or API key is embedded in the app. */
object CoverProviders {
    data class Art(val title: String, val url: String, val source: String)
    enum class Provider(val label: String) {
        HACKS("ROM hacks"), LIBRETRO("Libretro"), WIKIPEDIA("Wikipedia")
    }
    private const val WEEK = 7L * 24 * 60 * 60 * 1000
    private fun systemName(system: ConsoleSystem) = when (system) {
        ConsoleSystem.NES -> "Nintendo - Nintendo Entertainment System"
        ConsoleSystem.GBA -> "Nintendo - Game Boy Advance"
        ConsoleSystem.SNES -> "Nintendo - Super Nintendo Entertainment System"
    }

    fun search(context: Context, provider: Provider, system: ConsoleSystem, query: String): List<Art> {
        if (query.isBlank()) return emptyList()
        return when (provider) {
            Provider.HACKS -> HackCatalog.search(query).mapNotNull { entry ->
                val platform = when {
                    entry.page.endsWith("-snes") -> ConsoleSystem.SNES
                    entry.page.endsWith("-gba") -> ConsoleSystem.GBA
                    entry.page.endsWith("-nes") -> ConsoleSystem.NES
                    else -> null
                }
                if (platform != null && platform != system) return@mapNotNull null
                val rank = CoverMatch.rank(query, entry.title) ?: return@mapNotNull null
                if (entry.image.isBlank()) return@mapNotNull null
                val label = if (entry.source == "Omega Metroid") "Omega Metroid · imagem editorial" else entry.source
                Art(entry.title, entry.image, label) to rank
            }.sortedWith(compareBy<Pair<Art, Int>> { it.second }
                .thenBy { if (it.first.title.contains("Reviews", ignoreCase = true)) 1 else 0 })
                .take(24).map { it.first }
            Provider.LIBRETRO -> {
                val systemName = systemName(system)
                val repo = systemName.replace(" ", "_")
                val names = index(context, repo)
                names.asSequence().mapNotNull { name ->
                    CoverMatch.rank(query, name.substringBeforeLast('.'))?.let { rank -> name to rank }
                }.sortedWith(compareBy<Pair<String, Int>> { it.second }.thenBy { it.first })
                    .groupBy { CoverMatch.core(it.first.substringBeforeLast('.')) }
                    .values.asSequence().flatMap { it.take(8).asSequence() }
                    .sortedBy { it.second }.take(48).map { (name, rank) ->
                        Art(name.substringBeforeLast('.'),
                            "https://raw.githubusercontent.com/libretro-thumbnails/$repo/master/Named_Boxarts/${Uri.encode(name)}",
                            if (rank < 10) "Libretro" else "Libretro · sugestão de jogo-base")
                    }.toList()
            }
            Provider.WIKIPEDIA -> CoverMatch.queries(query).take(3).flatMap { term ->
                runCatching { wikipedia(term) }.getOrElse { if (term == query) throw it else emptyList() }
            }.distinctBy { it.url }.mapNotNull { art ->
                CoverMatch.rank(query, art.title)?.let { rank ->
                    (if (rank < 10) art else art.copy(source = "Wikipedia · sugestão de jogo-base")) to rank
                }
            }.sortedBy { it.second }.take(40).map { it.first }
        }
    }

    private fun index(context: Context, repo: String): List<String> {
        val file = File(context.cacheDir, "art-index-$repo.txt")
        if (file.isFile && System.currentTimeMillis() - file.lastModified() < WEEK) {
            return file.readLines()
        }
        return try {
            val root = JSONObject(get("https://api.github.com/repos/libretro-thumbnails/$repo/git/trees/HEAD", 1024 * 1024))
            val tree = root.getJSONArray("tree")
            val sha = (0 until tree.length()).asSequence().map { tree.getJSONObject(it) }
                .first { it.optString("path") == "Named_Boxarts" }.getString("sha")
            val data = JSONObject(get("https://api.github.com/repos/libretro-thumbnails/$repo/git/trees/$sha?recursive=1", 12 * 1024 * 1024))
            if (data.optBoolean("truncated")) throw IOException("Catálogo incompleto.")
            val entries = data.getJSONArray("tree")
            val names = (0 until entries.length()).asSequence().map { entries.getJSONObject(it) }
                .filter { it.optString("type") == "blob" }
                .map { it.getString("path") }.filter { it.endsWith(".png", true) && '/' !in it }.toList()
            if (names.isEmpty()) throw IOException("Catálogo vazio.")
            Paths.writeAtomic(file, names.joinToString("\n").toByteArray(Charsets.UTF_8))
            names
        } catch (error: Exception) {
            if (file.isFile) file.readLines() else throw error
        }
    }

    private fun wikipedia(query: String): List<Art> {
        val url = "https://en.wikipedia.org/w/api.php?action=query&format=json&generator=search" +
            "&gsrsearch=${Uri.encode("\"$query\" video game")}&gsrlimit=20&prop=pageimages" +
            "&piprop=thumbnail&pithumbsize=512"
        val pages = JSONObject(get(url, 2 * 1024 * 1024)).optJSONObject("query")
            ?.optJSONObject("pages") ?: return emptyList()
        return pages.keys().asSequence().mapNotNull { id ->
            val page = pages.optJSONObject(id) ?: return@mapNotNull null
            val src = page.optJSONObject("thumbnail")?.optString("source").orEmpty()
            if (!src.startsWith("https://")) null else page.optInt("index", 9999) to Art(page.optString("title"), src, "Wikipedia")
        }.sortedBy { it.first }.map { it.second }.toList()
    }

    fun get(url: String, limit: Int): String = bytes(url, limit).toString(Charsets.UTF_8)
    fun bytes(url: String, limit: Int): ByteArray {
        require(url.startsWith("https://"))
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 12000
            setRequestProperty("User-Agent", "Arcadia8/1.0 (Android game library)")
        }
        return try {
            if (connection.responseCode !in 200..299 || connection.url.protocol != "https") throw IOException("Falha na consulta.")
            connection.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (out.size() + n > limit) throw IOException("Arquivo muito grande.")
                    out.write(buffer, 0, n)
                }
                out.toByteArray()
            }
        } finally { connection.disconnect() }
    }
}
