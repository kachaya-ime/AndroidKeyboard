package io.github.kachaya.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class KeyboardLayoutConfigTest {

    private val config = DefaultKeyboardLayoutConfig

    @Test
    fun normalizeLayoutName_returnsCorrectLayoutIds() {
        assertEquals("builtin", config.normalizeLayoutName("custom_builtin_layout"))
        assertEquals("builtin", config.normalizeLayoutName("builtin"))
        assertEquals("tablet", config.normalizeLayoutName("custom_tablet_layout"))
        assertEquals("tablet", config.normalizeLayoutName("tablet"))
        assertEquals("qwerty", config.normalizeLayoutName("custom_qwerty_layout"))
        assertEquals("qwerty", config.normalizeLayoutName("qwerty"))
        assertEquals("qwerty", config.normalizeLayoutName("unknown_pref_key"))
    }
}
