package com.missionbreak56.arcadia8

import android.net.Uri
import org.json.JSONObject
import java.net.URLEncoder

object SynopsisSearch {
    data class Choice(val title: String, val text: String, val source: String, val kind: String, val url: String)
    val hosts = listOf("pt.wikipedia.org", "en.wikipedia.org", "es.wikipedia.org",
        "fr.wikipedia.org", "it.wikipedia.org")

    fun wiki(host: String, query: String): List<Choice> {
        require(host in hosts)
        fun pages(term: String): List<Choice> {
            val url = "https://$host/w/api.php?action=query&format=json&generator=search" +
                "&gsrsearch=${Uri.encode("\"$term\"")}&gsrlimit=6&prop=extracts" +
                "&exintro=1&explaintext=1&exchars=900"
            val pages = JSONObject(CoverProviders.get(url, 1024 * 1024))
                .optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
            return pages.keys().asSequence().mapNotNull { pages.optJSONObject(it) }.mapNotNull { page ->
                val title = page.optString("title")
                val qualifier = title.substringAfter('(', "").substringBefore(')')
                if (qualifier.isNotBlank() && !listOf("game", "jogo", "jeu", "videogioco", "videojuego")
                        .any { CoverMatch.normalize(qualifier).contains(it) }) return@mapNotNull null
                val rank = CoverMatch.rank(query, title) ?: return@mapNotNull null
                val intro = page.optString("extract").trim()
                val context = CoverMatch.normalize(intro + " " + title)
                val game = listOf("video game", "jogo eletronico", "jogo de video", "videojuego",
                    "juego de video", "jeu video", "videogioco", "gioco elettronico", "action adventure game",
                    "platform game", "platformer", "role playing game", "game developed", "jogo de acao",
                    "jeu d action", "jeu de plates formes", "gioco d azione").any { context.contains(it) }
                if (!game || rank > 25 || intro.isBlank()) return@mapNotNull null
                Triple(title, intro, rank)
            }.sortedBy { it.third }.take(2).map { (title, intro, rank) ->
                val encoded = URLEncoder.encode(title.replace(' ', '_'), "UTF-8")
                val plot = MetadataScraper.synopsis(host, encoded)
                val language = host.substringBefore('.').uppercase()
                Choice(title, (plot.ifBlank { intro }).take(1200), "Wikipedia $language",
                    (if (plot.isBlank()) "Apresentação" else "Enredo") + if (rank >= 10) " · jogo-base" else "",
                    "https://$host/wiki/$encoded")
            }.toList()
        }
        for (term in CoverMatch.queries(query).take(4)) {
            val found = pages(term)
            if (found.isNotEmpty()) return found
        }
        return emptyList()
    }

    fun hacks(query: String): List<Choice> = HackCatalog.search(query)
        .mapNotNull { entry -> CoverMatch.rank(query, entry.title)?.let { entry to it } }
        .sortedBy { it.second }.take(5).mapNotNull { (entry, rank) ->
            val text = runCatching { HackCatalog.description(entry) }.getOrDefault("")
            if (text.isBlank()) null else Choice(entry.title, text, entry.source,
                (if (entry.source == "Omega Metroid") "Resumo editorial" else "Descrição do hack") +
                    if (rank >= 10 && !CoverMatch.normalize(entry.title).contains(CoverMatch.normalize(query)))
                        " · jogo-base ou relacionado" else "", entry.page)
        }
}
