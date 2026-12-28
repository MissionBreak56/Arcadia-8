package com.missionbreak56.arcadia8

import java.text.Normalizer
import java.util.Locale

/** Conservative title matching for ROM hacks. Lower ranks are better. */
object CoverMatch {
    private val generic = setOf("the", "super", "world", "game", "hack", "rom", "version", "edition")
    private val knownBases = mapOf(
        "pokemon unbound" to "Pokemon FireRed",
        "pokemon radical red" to "Pokemon FireRed",
        "pokemon gaia" to "Pokemon FireRed",
        "pokemon emerald kaizo" to "Pokemon Emerald",
        "pokemon crystal clear" to "Pokemon Crystal"
    )

    private fun knownBase(query: String): String? {
        val title = normalize(query)
        return knownBases.entries.firstOrNull { title.contains(it.key) }?.value
    }

    fun normalize(value: String): String = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), " ").trim()

    fun core(value: String): String = normalize(value.replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " "))

    /** Null means too weak to show. A base match is always presented as a suggestion. */
    fun rank(query: String, candidate: String): Int? {
        val q = core(query).ifBlank { normalize(query) }
        val c = core(candidate).ifBlank { normalize(candidate) }
        if (q.isBlank() || c.isBlank()) return null
        if (normalize(query) == normalize(candidate)) return 0
        if (q == c) return 1
        knownBase(query)?.let { if (normalize(it) == c) return 15 }
        val qw = q.split(' ')
        val cw = c.split(' ')
        if (qw.size > cw.size && qw.take(cw.size) == cw &&
            (cw.size >= 2 || (c.length >= 5 && c !in generic))) return 10 + (qw.size - cw.size).coerceAtMost(5)
        if (cw.size > qw.size && cw.take(qw.size) == qw &&
            (qw.size >= 2 || (q.length >= 5 && q !in generic))) return 20 + (cw.size - qw.size).coerceAtMost(5)
        val common = qw.zip(cw).takeWhile { it.first == it.second }.size
        if (common >= 2 && common * 2 >= minOf(qw.size, cw.size)) return 30 + (maxOf(qw.size, cw.size) - common)
        // Some hack names place the original game's words after a modifier such as Kaizo.
        for (size in minOf(qw.size, cw.size) downTo 2) {
            val fragments = qw.windowed(size).toSet()
            if (cw.windowed(size).any { it in fragments && it.any { word -> word !in generic } })
                return 35 + (maxOf(qw.size, cw.size) - size)
        }
        if (q.length in 5..64 && c.length in 5..64 && kotlin.math.abs(q.length - c.length) <= 3) {
            val distance = distance(q, c)
            if (distance <= 2 && distance * 5 <= maxOf(q.length, c.length)) return 40 + distance
        }
        return null
    }

    /** Prefixes are used only for explicit base-game suggestions in online searches. */
    fun queries(query: String): List<String> {
        val words = core(query).split(' ').filter { it.isNotBlank() }
        val result = mutableListOf(query.trim())
        knownBase(query)?.let { result.add(it) }
        val marker = words.indexOfFirst { it in setOf("hack", "hacks", "romhack", "remix", "redux", "mod", "edition") }
        if (marker > 0) {
            val prefix = words.take(marker).joinToString(" ")
            if (prefix.length >= 5 && prefix !in generic) result.add(prefix)
        }
        for (size in words.size - 1 downTo 1) {
            val prefix = words.take(size).joinToString(" ")
            if (prefix.length >= 5 && prefix !in generic) result.add(prefix)
            if (result.size >= 3) break
        }
        if (words.size > 2) {
            val prefix = words.take(2).joinToString(" ")
            if (prefix.length >= 5) result.add(prefix)
        }
        return result.distinctBy(::normalize)
    }

    private fun distance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val next = IntArray(b.length + 1)
            next[0] = i + 1
            for (j in b.indices) next[j + 1] = minOf(next[j] + 1, previous[j + 1] + 1,
                previous[j] + if (a[i] == b[j]) 0 else 1)
            previous = next
        }
        return previous[b.length]
    }
}
