package com.missionbreak56.arcadia8

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveBackupNamesTest {
    private val key = "nes_local_nes_" + "a".repeat(64)

    @Test fun acceptsOnlyKnownSaveFiles() {
        assertTrue(SaveBackupNames.isAllowed("saves/$key.srm"))
        assertTrue(SaveBackupNames.isAllowed("states/$key.auto.state"))
        assertTrue(SaveBackupNames.isAllowed("states/$key.slot3.state"))
        assertTrue(SaveBackupNames.isAllowed("states/$key.slot1.png"))
        assertTrue(SaveBackupNames.isAllowed("custom/$key.json"))
        assertTrue(SaveBackupNames.isAllowed("custom/$key.png"))
        assertFalse(SaveBackupNames.isAllowed("custom/../$key.json"))
        assertFalse(SaveBackupNames.isAllowed("custom/password.json"))
        assertFalse(SaveBackupNames.isAllowed("states/$key.slot4.state"))
        assertFalse(SaveBackupNames.isAllowed("states/../saves/$key.srm"))
        assertFalse(SaveBackupNames.isAllowed("saves/../../file"))
        assertFalse(SaveBackupNames.isAllowed("saves/$key.srm/extra"))
        assertFalse(SaveBackupNames.isAllowed("states/$key.auto.state.bak"))
        assertFalse(SaveBackupNames.isAllowed("saves/password.txt"))
    }
}
