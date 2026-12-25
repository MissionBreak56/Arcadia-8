package com.missionbreak56.arcadia8

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConsoleSystemTest {
    @Test
    fun recognizesSupportedExtensionsWithoutCaseSensitivity() {
        assertEquals(ConsoleSystem.NES, ConsoleSystem.fromFileName("game.NES"))
        assertEquals(ConsoleSystem.GBA, ConsoleSystem.fromFileName("game.gba"))
        assertEquals(ConsoleSystem.SNES, ConsoleSystem.fromFileName("game.sfc"))
        assertEquals(ConsoleSystem.SNES, ConsoleSystem.fromFileName("game.SMC"))
    }

    @Test
    fun rejectsUnsupportedExtensions() {
        assertNull(ConsoleSystem.fromFileName("game.zip"))
        assertNull(ConsoleSystem.fromFileName("game.iso"))
        assertNull(ConsoleSystem.fromFileName("game"))
    }

    @Test
    fun resolvesSystemIdsCaseInsensitively() {
        assertEquals(ConsoleSystem.NES, ConsoleSystem.fromId("NES"))
        assertEquals(ConsoleSystem.GBA, ConsoleSystem.fromId("GBA"))
        assertEquals(ConsoleSystem.SNES, ConsoleSystem.fromId("SNES"))
    }
}
