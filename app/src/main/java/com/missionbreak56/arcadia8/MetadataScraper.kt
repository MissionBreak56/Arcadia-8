package com.missionbreak56.arcadia8

import android.content.Context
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
            val description = data.optString("description").trim()
            val descriptionKey = normalize(description)
            val hasGameContext = descriptionKey.contains("video game") ||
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
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!force && game.description.isNotBlank() && game.coverUrl.isNotBlank()) return false
        val checkedKey = game.key + "#checked"
        val now = System.currentTimeMillis()
        if (!force && now - prefs.getLong(checkedKey, 0L) < RETRY_AFTER_MS) return false
        prefs.edit().putLong(checkedKey, now).apply()

        val title = cleanRomTitle(game.title)
        if (title.isBlank()) return false

        val pt = search("pt.wikipedia.org", title, game.system.displayName)
        val result = if (pt != null && pt.score >= 78 &&
            (pt.description.isNotBlank() || pt.cover.isNotBlank())) {
            pt
        } else {
            val en = search("en.wikipedia.org", title, game.system.displayName)
            listOfNotNull(pt, en).maxByOrNull { it.score }
        } ?: return false

        if (result.score < 68 || (result.description.isBlank() && result.cover.isBlank())) return false
        if (result.title.isNotBlank() && result.score >= 82) game.title = result.title
        if (result.description.isNotBlank()) game.description = result.description
        if (result.cover.startsWith("https://")) game.coverUrl = result.cover

        prefs.edit()
            .putString(game.key, JSONObject().apply {
                put("title", game.title)
                put("description", game.description)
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
        val query = URLEncoder.encode(gameTitle, "UTF-8")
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
            return candidates.firstOrNull()
        } catch (e: Exception) {
            Log.w(TAG, "Metadata search failed on $host for $gameTitle", e)
            return null
        } finally {
            connection.disconnect()
        }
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
            descriptionText.contains("video games") || descriptionText.contains("jogo eletronico")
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
