package com.nuvio.app.core.ui

import com.nuvio.app.core.storage.DesktopStorage
import com.nuvio.app.features.settings.normalizeSkipButtonSeconds
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class SkipDurationPersistenceTest {
    @Test
    fun skipSecondsSurviveReloadingTheStoreFile() {
        val file = Files.createTempFile("nuvio-theme-settings", ".properties")
        try {
            DesktopStorage.Store(file).putString("skip_button_seconds", "15")
            val reloaded = DesktopStorage.Store(file).getString("skip_button_seconds")?.toIntOrNull()
            assertEquals(15, normalizeSkipButtonSeconds(reloaded))
        } finally {
            Files.deleteIfExists(file)
        }
    }
}
