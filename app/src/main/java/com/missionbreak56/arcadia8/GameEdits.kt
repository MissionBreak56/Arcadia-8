package com.missionbreak56.arcadia8

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Manual metadata is separate from the automatic cache and keyed by ROM fingerprint. */
object GameEdits {
    private val keyPattern = Regex("(?:nes|gba|snes)_local_(?:nes|gba|snes)_[a-f0-9]{64}")
    fun validKey(key: String) = keyPattern.matches(key)
    fun directory(c: Context) = File(c.filesDir, "custom-games").apply { mkdirs() }
    fun dataFile(c: Context, key: String): File {
        require(validKey(key))
        return File(directory(c), "$key.json")
    }
    fun imageFile(c: Context, key: String): File {
        require(validKey(key))
        return File(directory(c), "$key.png")
    }
    fun exists(c: Context, key: String) = validKey(key) && dataFile(c, key).isFile
    fun apply(c: Context, game: Game) {
        if (!exists(c, game.key)) return
        runCatching {
            val obj = JSONObject(dataFile(c, game.key).readText())
            if (obj.has("title")) game.title = obj.getString("title")
            if (obj.has("description")) game.description = obj.getString("description")
            if (obj.has("author")) game.author = obj.getString("author")
            if (obj.has("year")) game.year = obj.getString("year")
            if (obj.has("genre")) game.genre = obj.getString("genre")
            if (obj.has("players")) game.players = obj.getString("players")
            if (obj.has("cover")) {
                val cover = obj.getString("cover")
                if (!cover.startsWith("custom:") || imageFile(c, game.key).isFile) game.coverUrl = cover
            }
        }
    }
    fun clear(c: Context, key: String) {
        dataFile(c, key).delete()
        imageFile(c, key).delete()
    }
    fun save(c: Context, key: String, obj: JSONObject, image: ByteArray?): Boolean {
        if (image != null && !Paths.writeAtomic(imageFile(c, key), image)) return false
        return Paths.writeAtomic(dataFile(c, key), obj.toString().toByteArray(Charsets.UTF_8))
    }
    fun snapshot(game: Game) = JSONObject().apply {
        put("title", game.title); put("description", game.description)
        put("author", game.author); put("year", game.year); put("genre", game.genre)
        put("players", game.players); put("cover", game.coverUrl)
    }
}
