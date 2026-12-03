package com.example

import com.example.data.AppStorageBreakdown
import com.example.model.AppGeneralSettings
import com.example.ui.screens.SettingsSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsPersistenceAndStorageTest {

    @Test
    fun storageBreakdownCalculatesTotalAndFormatsHumanReadableSizes() {
        val zero = AppStorageBreakdown()
        assertEquals(0L, zero.totalBytes)
        assertEquals("0 KB", zero.formattedTotal())

        val kb = AppStorageBreakdown(cacheBytes = 512L, mediaBytes = 0L, settingsAndDataBytes = 0L)
        assertEquals("1 KB", kb.formattedCache())

        val mb = AppStorageBreakdown(
            cacheBytes = 2L * 1024L * 1024L,
            mediaBytes = 3L * 1024L * 1024L,
            settingsAndDataBytes = 512L * 1024L
        )
        assertEquals(5L * 1024L * 1024L + 512L * 1024L, mb.totalBytes)
        assertTrue(mb.formattedTotal().endsWith("MB"))
        assertEquals("2.00 MB", mb.formattedCache())
        assertEquals("3.00 MB", mb.formattedMedia())
    }

    @Test
    fun userSettingsIncludesCodexVersionSecurityAndLanguageDefaults() {
        val defaults = AppGeneralSettings.DEFAULT
        assertEquals("Codex v2 (Fast Reasoning)", defaults.codexVersionMode)
        assertTrue(defaults.keepSignedInAcrossRestarts)
        assertTrue(defaults.loginVerificationAlerts)
        assertEquals("English (US)", defaults.appLanguageTag)
    }

    @Test
    fun settingsHubExposesRequiredSections() {
        val titles = SettingsSection.entries.map { it.title }
        assertTrue(titles.contains("General & Language"))
        assertTrue(titles.contains("Voice"))
        assertTrue(titles.contains("Security and login"))
        assertTrue(titles.contains("Codex"))
        assertTrue(titles.contains("Storage"))
        assertTrue(titles.contains("Appearance"))
    }
}
