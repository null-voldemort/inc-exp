package com.example.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class AppThemeModeTest {
    @Test
    fun allServerThemeIdsAreRecognized() {
        assertEquals(
            setOf("light", "dark", "cream-blue", "midnight-blue", "obsidian-amber", "mulberry", "neumorphic"),
            AppThemeMode.entries.map { it.wireId }.toSet(),
        )
        AppThemeMode.entries.forEach { mode ->
            assertEquals(mode, AppThemeMode.fromWire(mode.wireId, systemDark = false))
        }
    }

    @Test
    fun unknownThemeFallsBackToSystemAppearance() {
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromWire("unknown", systemDark = true))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromWire(null, systemDark = false))
    }
}
