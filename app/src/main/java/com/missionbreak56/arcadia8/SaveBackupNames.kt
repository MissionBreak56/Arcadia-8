package com.missionbreak56.arcadia8

/** Names accepted from backup archives. No paths supplied by an archive are used directly. */
object SaveBackupNames {
    private val key = "(?:nes|gba|snes)_local_(?:nes|gba|snes)_(?:[a-f0-9]{8}|[a-f0-9]{64})"
    private val save = Regex("$key\\.srm")
    private val state = Regex("$key\\.(?:auto|slot[1-3])\\.state")
    private val image = Regex("$key\\.slot[1-3]\\.png")
    private val custom = Regex("(?:nes|gba|snes)_local_(?:nes|gba|snes)_[a-f0-9]{64}\\.(?:json|png)")

    fun isAllowed(path: String): Boolean {
        val parts = path.split('/')
        if (parts.size != 2) return false
        return when (parts[0]) {
            "saves" -> save.matches(parts[1])
            "states" -> state.matches(parts[1]) || image.matches(parts[1])
            "custom" -> custom.matches(parts[1])
            else -> false
        }
    }
}
