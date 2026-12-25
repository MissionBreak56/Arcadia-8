package com.missionbreak56.arcadia8

/**
 * Keeps ROM hashing off the hot path while periodically detecting content changes that preserve
 * both file size and modification time. Old cache entries are deliberately rehashed once.
 */
internal object RomFingerprintCache {
    private const val RECHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L

    fun encode(
        length: Long,
        lastModified: Long,
        sha256: String,
        crc32: Long,
        verifiedAt: Long,
    ): String = "$length:$lastModified|$sha256|$crc32|$verifiedAt"

    fun read(
        value: String,
        length: Long,
        lastModified: Long,
        now: Long,
    ): Pair<String, Long>? {
        val fields = value.split('|')
        if (fields.size != 4 || fields[0] != "$length:$lastModified") return null
        val sha = fields[1]
        if (!sha.matches(Regex("[a-fA-F0-9]{64}"))) return null
        val crc = fields[2].toLongOrNull()?.takeIf { it in 0..0xFFFF_FFFFL } ?: return null
        val verifiedAt = fields[3].toLongOrNull() ?: return null
        if (verifiedAt <= 0L || now < verifiedAt || now - verifiedAt >= RECHECK_INTERVAL_MS) return null
        return sha.lowercase() to crc
    }
}
