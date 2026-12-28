package com.missionbreak56.arcadia8

import android.net.Uri
import android.text.Html
import org.json.JSONArray

/** Public catalog pages and editorial images. These are never treated as verified box art. */
object HackCatalog {
    data class Entry(val title: String, val image: String, val page: String, val source: String, val summary: String = "")

    private fun plain(html: String): String = Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY)
        .toString().replace(Regex("\\s+"), " ").trim()

    fun search(query: String): List<Entry> {
        if (query.isBlank()) return emptyList()
        val plaza = runCatching { plaza(query) }
        val editorial = runCatching {
            if (CoverMatch.normalize(query).contains("metroid")) omega(query) else emptyList()
        }
        if (plaza.isFailure && editorial.isFailure) throw plaza.exceptionOrNull()!!
        return (plaza.getOrDefault(emptyList()) + editorial.getOrDefault(emptyList())).distinctBy { it.page }
    }

    private fun plaza(query: String): List<Entry> {
        val html = CoverProviders.get("https://romhackplaza.org/index.php/database?s=${Uri.encode(query)}", 2 * 1024 * 1024)
        val card = Regex("""<div class="entry-card">([\s\S]*?)(?=<div class="entry-card">|$)""")
        val title = Regex("""<a href="(https://romhackplaza\.org/index\.php/(?:romhacks|translations)/[^"]+)" class="entry-card-title">([^<]+)</a>""")
        val image = Regex("""<img src="([^"]+)"""")
        return card.findAll(html).mapNotNull { match ->
            val block = match.groupValues[1]
            val link = title.find(block) ?: return@mapNotNull null
            val rawImage = image.find(block)?.groupValues?.get(1).orEmpty()
            val url = when {
                rawImage.startsWith("/") -> "https://romhackplaza.org$rawImage"
                rawImage.startsWith("https://romhackplaza.org/") -> rawImage
                else -> ""
            }
            Entry(plain(link.groupValues[2]), url, link.groupValues[1], "Romhack Plaza")
        }.take(24).toList()
    }

    private fun omega(query: String): List<Entry> {
        val url = "https://omegametroid.com/wp-json/wp/v2/posts?search=${Uri.encode(query)}&per_page=8&_embed=wp:featuredmedia"
        val posts = JSONArray(CoverProviders.get(url, 4 * 1024 * 1024))
        val target = CoverMatch.normalize(query)
        return (0 until posts.length()).mapNotNull { i ->
            val post = posts.optJSONObject(i) ?: return@mapNotNull null
            val title = plain(post.optJSONObject("title")?.optString("rendered").orEmpty())
            if (!CoverMatch.normalize(title).contains(target)) return@mapNotNull null
            val media = post.optJSONObject("_embedded")?.optJSONArray("wp:featuredmedia")?.optJSONObject(0)
            val image = media?.optString("source_url").orEmpty()
            val page = post.optString("link")
            if (!page.startsWith("https://omegametroid.com/")) return@mapNotNull null
            val excerpt = post.optJSONObject("excerpt")?.optString("rendered").orEmpty()
            val paragraph = Regex("""<p[^>]*>([\s\S]*?)</p>""").find(excerpt)?.groupValues?.get(1) ?: excerpt
            Entry(title, image.takeIf { it.startsWith("https://") }.orEmpty(), page, "Omega Metroid",
                plain(paragraph).take(700))
        }
    }

    fun description(entry: Entry): String {
        if (entry.summary.isNotBlank()) return entry.summary.take(1200)
        if (!entry.page.startsWith("https://romhackplaza.org/index.php/")) return ""
        val html = CoverProviders.get(entry.page, 2 * 1024 * 1024)
        val section = Regex("""<div class="entry-description">([\s\S]*?)</div>""").find(html)
            ?.groupValues?.get(1) ?: return ""
        val first = Regex("""<p[^>]*>([\s\S]*?)</p>""").find(section)?.groupValues?.get(1) ?: section
        return plain(first).take(1200)
    }
}
