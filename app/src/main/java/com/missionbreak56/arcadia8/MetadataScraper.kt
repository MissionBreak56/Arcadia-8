package com.missionbreak56.arcadia8

import android.content.Context
import android.text.Html
import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import java.text.Normalizer
import java.util.Locale

/**
 * Finds metadata on Wikipedia, but only accepts pages whose title/category closely match the ROM.
 * A weak match is deliberately ignored instead of displaying the wrong game's cover.
 */
object MetadataScraper {
    private const val TAG = "RetroMetadata"
    private const val PREFS = "game_metadata"
    private const val CONNECT_TIMEOUT_MS = 4_500
    private const val READ_TIMEOUT_MS = 6_500
    private const val RETRY_AFTER_MS = 6L * 60L * 60L * 1000L

    fun cleanRomTitle(fileName: String): String {
        return fileName
            .replace('_', ' ')
            .replace(Regex("(?i)\\s*[\\(\\[][^\\)\\]]*[\\)\\]]"), " ")
            .replace(Regex("(?i)\\b(rev(ision)?|version|ver|disc|disk)\\s*[-._ ]?\\d+\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim(' ', '-', '.', '_')
            .ifEmpty { fileName.trim() }
    }

    fun applyCached(context: Context, game: Game) {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(game.key, null) ?: return
        try {
            val data = JSONObject(raw)
            val source = data.optString("source").trim()
            val target = normalize(cleanRomTitle(game.title))
            val slug = normalize(
                source.substringAfterLast("/wiki/", "").substringBefore('?').replace('_', ' ')
            )
            val description = if (data.optInt("synopsis_version") >= 1) data.optString("description").trim() else ""
            val descriptionKey = normalize(description)
            val hasGameContext = data.optInt("synopsis_version") >= 1 || descriptionKey.contains("video game") ||
                descriptionKey.contains("video games") || descriptionKey.contains("jogo eletronico")
            val inferredScore = if (slug.isNotEmpty() &&
                (slug == target || slug.startsWith("$target ") || slug.contains(target)) &&
                (target.contains(' ') || hasGameContext)) 82 else 0
            val cachedScore = data.optInt("match_score", inferredScore)
            // Ignore metadata cached by the previous loose search when the page title doesn't identify this ROM.
            if (slug.isEmpty() || inferredScore < 68 || cachedScore < 68) return
            val title = data.optString("title").trim()
            if (title.isNotEmpty() && cachedScore >= 82) game.title = title
            val cover = data.optString("cover").trim()
            if (description.isNotEmpty()) game.description = description
            if (cover.startsWith("https://")) game.coverUrl = cover
            val author = data.optString("author").trim()
            val year = data.optString("year").trim()
            if (author.isNotEmpty()) game.author = author
            if (year.isNotEmpty()) game.year = year
        } catch (e: Exception) {
            Log.w(TAG, "Invalid cached metadata for ${game.title}", e)
        }
    }

    @Synchronized
    fun refresh(context: Context, game: Game, force: Boolean = false): Boolean {
        if (!GameEdits.exists(context, game.key)) return refreshAutomatic(context, game, force)
        // Search using the ROM name and cached automatic data, then reapply manual fields.
        val original = Game(game.id, cleanRomTitle(game.romFile?.nameWithoutExtension ?: game.title),
            "", "", "", "", "", game.crc32, "", game.system)
        MetadataScraper.applyCached(context, original)
        val changed = refreshAutomatic(context, original, force)
        if (changed) {
            game.title = original.title
            game.description = original.description
            game.author = original.author
            game.year = original.year
            game.genre = original.genre
            game.players = original.players
            game.coverUrl = original.coverUrl
            GameEdits.apply(context, game)
        }
        return changed
    }

    private fun refreshAutomatic(context: Context, game: Game, force: Boolean): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!force && game.description.isNotBlank() && game.coverUrl.isNotBlank()) return false
        val checkedKey = game.key + "#checked"
        val now = System.currentTimeMillis()
        val oldCache = prefs.getString(game.key, null)?.let {
            runCatching { JSONObject(it).optInt("synopsis_version") < 1 }.getOrDefault(true)
        } ?: false
        val needsUpgrade = oldCache && prefs.getInt(game.key + "#synopsis_checked", 0) < 1
        if (!force && !needsUpgrade && now - prefs.getLong(checkedKey, 0L) < RETRY_AFTER_MS) return false
        prefs.edit().putLong(checkedKey, now).putInt(game.key + "#synopsis_checked", 1).apply()

        val title = cleanRomTitle(game.title)
        if (title.isBlank()) return false

        val pt = search("pt.wikipedia.org", title, game.system.displayName)
        val result = if (pt != null && pt.score >= 78 && pt.description.isNotBlank()) {
            pt
        } else {
            val en = search("en.wikipedia.org", title, game.system.displayName)
            val es = if (en == null || en.score < 78 || en.description.isBlank())
                search("es.wikipedia.org", title, game.system.displayName) else null
            val best = listOfNotNull(pt, en, es).filter { it.score >= 68 }
                .maxByOrNull { it.score + if (it.description.isNotBlank()) 40 else 0 }
            if (best != null && best.cover.isBlank() && pt != null && pt.score >= 78) best.copy(cover = pt.cover) else best
        } ?: return false

        if (result.score < 68 || (result.description.isBlank() && result.cover.isBlank())) return false
        if (result.title.isNotBlank() && result.score >= 82) game.title = result.title
        if (result.description.isNotBlank()) game.description = result.description
        if (result.cover.startsWith("https://")) game.coverUrl = result.cover

        prefs.edit()
            .putString(game.key, JSONObject().apply {
                put("title", game.title)
                put("description", game.description)
                put("synopsis_version", 1)
                put("cover", game.coverUrl)
                put("author", game.author)
                put("year", game.year)
                put("source", result.source)
                put("match_score", result.score)
            }.toString()).apply()
        return true
    }

    private data class Result(
        val title: String,
        val description: String,
        val cover: String,
        val source: String,
        val score: Int,
    )

    private fun search(host: String, gameTitle: String, systemName: String): Result? {
        val first = searchPages(host, gameTitle, systemName, gameTitle)
        if (first != null && first.description.isNotBlank()) return first
        val qualifier = when (host) {
            "pt.wikipedia.org" -> "jogo eletrônico"
            "es.wikipedia.org" -> "videojuego"
            else -> "video game"
        }
        val second = searchPages(host, gameTitle, systemName, "$gameTitle $qualifier")
        return listOfNotNull(first, second).maxByOrNull {
            it.score + if (it.description.isNotBlank()) 40 else 0
        }
    }

    private fun searchPages(host: String, gameTitle: String, systemName: String, searchTerm: String): Result? {
        val query = URLEncoder.encode(searchTerm, "UTF-8")
        val endpoint = "https://$host/w/api.php?action=query&generator=search&gsrsearch=$query" +
            "&gsrlimit=8&prop=pageimages%7Cextracts%7Ccategories&piprop=thumbnail&pithumbsize=480" +
            "&exintro=1&explaintext=1&exchars=520&cllimit=18&clshow=!hidden&format=json"
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.setRequestProperty("User-Agent", "Arcadia8/1.1 (Android TV game library)")
            connection.setRequestProperty("Accept", "application/json")
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val pages = JSONObject(body).optJSONObject("query")?.optJSONObject("pages") ?: return null
            val target = normalize(gameTitle)
            if (target.isEmpty()) return null
            val candidates = pages.keys().asSequence().mapNotNull { pages.optJSONObject(it) }
                .mapNotNull { page ->
                    val pageTitle = page.optString("title").trim()
                    if (pageTitle.isEmpty()) return@mapNotNull null
                    val description = page.optString("extract").trim()
                    val cover = page.optJSONObject("thumbnail")?.optString("source").orEmpty()
                    val score = score(target, pageTitle, description, page.optJSONArray("categories"), systemName)
                    Result(
                        title = cleanPageTitle(pageTitle, gameTitle),
                        description = description.take(520),
                        cover = cover,
                        source = "https://$host/wiki/" + URLEncoder.encode(pageTitle.replace(' ', '_'), "UTF-8"),
                        score = score,
                    )
                }
                .sortedByDescending { it.score }
                .toList()
            val best = candidates.firstOrNull() ?: return null
            if (best.score < 68) return best.copy(description = "")
            // Try other closely matched pages when the first result lacks a plot section.
            for (candidate in candidates.filter { it.score >= 78 }.take(3)) {
                val plot = synopsis(host, candidate.source.substringAfter("/wiki/"))
                if (plot.isNotBlank()) return candidate.copy(description = plot)
            }
            return best.copy(description = "")
        } catch (e: Exception) {
            Log.w(TAG, "Metadata search failed on $host for $gameTitle", e)
            return null
        } finally {
            connection.disconnect()
        }
    }

    /** Read an actual plot section, avoiding the encyclopedic introduction. */
    internal fun synopsis(host: String, encodedTitle: String): String = runCatching {
        fun request(parameters: String): JSONObject {
            val connection = URL("https://$host/w/api.php?$parameters&format=json").openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.setRequestProperty("User-Agent", "Arcadia8/1.1 (Android TV game library)")
                if (connection.responseCode !in 200..299) return JSONObject()
                return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            } finally { connection.disconnect() }
        }
        val title = java.net.URLDecoder.decode(encodedTitle.replace('_', ' '), "UTF-8")
        val page = URLEncoder.encode(title, "UTF-8")
        val sections = request("action=parse&page=$page&prop=sections")
            .optJSONObject("parse")?.optJSONArray("sections") ?: return@runCatching ""
        val section = (0 until sections.length()).asSequence().mapNotNull { sections.optJSONObject(it) }
            .map { it to synopsisHeadingRank(Html.fromHtml(it.optString("line"), Html.FROM_HTML_MODE_LEGACY).toString()) }
            .filter { it.second < Int.MAX_VALUE }
            .minByOrNull { it.second }?.first
            ?: return@runCatching ""
        val html = request("action=parse&page=$page&prop=text&section=${section.optString("index")}&disableeditsection=1")
            .optJSONObject("parse")?.optJSONObject("text")?.optString("*").orEmpty()
        @Suppress("DEPRECATION")
        val content = html.replace(Regex("(?is)<h[1-6][^>]*>.*?</h[1-6]>"), "")
        val plain = Html.fromHtml(content, Html.FROM_HTML_MODE_LEGACY).toString()
            .replace(Regex("\\[[0-9]+]"), "")
            .replace(Regex("\\s+"), " ").trim()
        plain.take(1200).let { if (plain.length > 1200) it.substringBeforeLast(' ').trimEnd() + "…" else it }
    }.getOrDefault("")

    /** Accept plot headings in Portuguese, English and Spanish, including common combined headings. */
    internal fun synopsisHeadingRank(heading: String): Int {
        val normalized = normalize(heading)
        val exact = listOf("sinopse", "enredo", "historia", "plot", "synopsis", "story", "premise", "premissa",
            "sinopsis", "trama", "argumento", "narrativa", "narrative", "storyline",
            "intrigue", "scenario", "synopse", "sinossi", "storia", "sceneggiatura")
        val index = exact.indexOf(normalized)
        if (index >= 0) return index
        val combined = listOf("resumo do enredo", "plot summary", "story summary", "story and setting",
            "setting and plot", "plot and setting", "historia e ambientacao", "enredo e ambientacao",
            "sinopse e enredo", "background and plot", "argumento y ambientacion",
            "historia y personajes", "trama y ambientacion", "resumen de la trama")
        val combinedIndex = combined.indexOf(normalized)
        return if (combinedIndex >= 0) exact.size + combinedIndex else Int.MAX_VALUE
    }

    private fun score(
        target: String,
        pageTitle: String,
        description: String,
        categories: org.json.JSONArray?,
        systemName: String,
    ): Int {
        val candidate = normalize(pageTitle)
        if (candidate.isEmpty()) return 0
        val words = target.split(' ').filter { it.isNotBlank() }
        val hasGameCategory = categories?.let { list ->
            (0 until list.length()).any { index ->
                val category = normalize(list.optJSONObject(index)?.optString("title").orEmpty())
                category.contains("video game") || category.contains("video games") ||
                    category.contains("jogo eletronico") || category.contains("jogos eletronicos")
            }
        } ?: false
        val descriptionText = normalize(description)
        val hasGameContext = descriptionText.contains("video game") ||
            descriptionText.contains("video games") || descriptionText.contains("jogo eletronico") ||
            descriptionText.contains("videojuego") || descriptionText.contains("juego de video")
        val isGamePage = hasGameCategory || hasGameContext
        // Single-word ROM names are ambiguous (for example, "Mario" can be a character or a franchise).
        // Even an exact one-word title must identify itself as a video game.
        val score = when {
            candidate == target && (words.size >= 2 || isGamePage) -> 100
            words.size == 1 && candidate.startsWith("$target ") && isGamePage -> 82
            words.size >= 2 && candidate.startsWith("$target ") -> 92
            words.size >= 2 && candidate.contains(target) -> 86
            else -> 0
        }
        var bonus = 0
        if (hasGameCategory) bonus += 18
        if (hasGameContext) bonus += 5
        if (normalize(pageTitle).contains(normalize(systemName))) bonus += 2
        return (score + bonus).coerceAtMost(100)
    }

    private fun cleanPageTitle(pageTitle: String, originalTitle: String): String {
        val title = pageTitle.replace(Regex("\\s*\\([^)]*(?:video game|video games|jogo eletronico)[^)]*\\)$", RegexOption.IGNORE_CASE), "").trim()
        return if (title.isNotEmpty() && scoreTitle(normalize(title), normalize(originalTitle)) >= 82) title else originalTitle
    }

    private fun scoreTitle(candidate: String, target: String): Int = when {
        candidate == target -> 100
        candidate.startsWith("$target ") || candidate.contains(target) -> 86
        else -> 0
    }

    private fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()
}
