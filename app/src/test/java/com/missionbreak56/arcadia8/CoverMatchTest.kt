package com.missionbreak56.arcadia8

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverMatchTest {
    @Test fun prefersExactHackAndSuggestsBase() {
        val exact = CoverMatch.rank("Super Metroid X-Fusion", "Super Metroid X-Fusion (USA)")
        val base = CoverMatch.rank("Super Metroid X-Fusion", "Super Metroid (USA)")
        assertNotNull(exact)
        assertNotNull(base)
        assertTrue(exact!! < base!!)
    }

    @Test fun rejectsUnrelatedGamesAndGenericPrefixes() {
        assertNull(CoverMatch.rank("Super Metroid X-Fusion", "Super Mario World"))
        assertNull(CoverMatch.rank("Super Metroid", "Super"))
        assertEquals(1, CoverMatch.rank("Metroid Fusion", "Metroid Fusion (USA)"))
    }

    @Test fun supportsHackMarkersAndRegionalNames() {
        assertTrue(CoverMatch.queries("Super Mario World Kaizo Hack").contains("super mario world kaizo"))
        assertTrue(CoverMatch.queries("Super Metroid X-Fusion").contains("super metroid"))
        assertNotNull(CoverMatch.rank("Pokemon Emerald", "Pokémon Emerald (USA)"))
        assertNotNull(CoverMatch.rank("Pokémon Unbound", "Pokémon FireRed (USA)"))
        assertTrue(CoverMatch.queries("Pokémon Unbound").contains("Pokemon FireRed"))
        assertNotNull(CoverMatch.rank("Kaizo Mario World", "Super Mario World (USA)"))
    }
}
