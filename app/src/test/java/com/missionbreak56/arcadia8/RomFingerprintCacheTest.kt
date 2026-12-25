package com.missionbreak56.arcadia8

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RomFingerprintCacheTest {
    private val sha = "a".repeat(64)
    private val length = 1024L
    private val modified = 1_700_000_000_000L
    private val verified = 1_700_000_100_000L

    @Test
    fun reusesRecentFingerprintWhenFileMetadataMatches() {
        val encoded = RomFingerprintCache.encode(length, modified, sha, 1234L, verified)
        assertEquals(
            sha to 1234L,
            RomFingerprintCache.read(encoded, length, modified, verified + 60_000L)
        )
    }

    @Test
    fun invalidatesWhenSizeOrModificationTimeChanges() {
        val encoded = RomFingerprintCache.encode(length, modified, sha, 1234L, verified)
        assertNull(RomFingerprintCache.read(encoded, length + 1, modified, verified + 1))
        assertNull(RomFingerprintCache.read(encoded, length, modified + 1, verified + 1))
    }

    @Test
    fun rechecksExpiredOrFutureDatedEntries() {
        val encoded = RomFingerprintCache.encode(length, modified, sha, 1234L, verified)
        assertNull(RomFingerprintCache.read(encoded, length, modified, verified + 6L * 60L * 60L * 1000L))
        assertNull(RomFingerprintCache.read(encoded, length, modified, verified - 1))
    }

    @Test
    fun rejectsLegacyAndMalformedEntries() {
        assertNull(RomFingerprintCache.read("$length:$modified|$sha|1234", length, modified, verified + 1))
        assertNull(RomFingerprintCache.read("broken", length, modified, verified + 1))
        val invalidCrc = RomFingerprintCache.encode(length, modified, sha, -1L, verified)
        assertNull(RomFingerprintCache.read(invalidCrc, length, modified, verified + 1))
    }
}
