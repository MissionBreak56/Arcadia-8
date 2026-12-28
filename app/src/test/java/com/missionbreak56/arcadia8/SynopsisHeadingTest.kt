package com.missionbreak56.arcadia8

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SynopsisHeadingTest {
    @Test fun recognizesPlotHeadingsAcrossLanguages() {
        listOf("Sinopse", "História", "Plot", "Story and setting", "Sinopsis",
            "Argumento y ambientación", "Resumen de la trama").forEach {
            assertTrue(it, MetadataScraper.synopsisHeadingRank(it) < Int.MAX_VALUE)
        }
    }

    @Test fun excludesUnrelatedSections() {
        listOf("Gameplay", "Desenvolvimento", "Reception", "References").forEach {
            assertEquals(it, Int.MAX_VALUE, MetadataScraper.synopsisHeadingRank(it))
        }
    }
}
