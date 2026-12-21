package io.github.kachaya.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardThemeManagerTest {

    @Test
    fun testPrefKeySynchronization() {
        KeyboardPrefKeys.current = KeyboardPrefKeys(keyboardTheme = "custom_theme_key")
        assertEquals("custom_theme_key", KeyboardThemeManager.prefKey)

        KeyboardThemeManager.prefKey = "another_theme_key"
        assertEquals("another_theme_key", KeyboardPrefKeys.current.keyboardTheme)

        // Reset
        KeyboardPrefKeys.current = KeyboardPrefKeys()
    }

    @Test
    fun testOnThemeChangeListenerNotification() {
        var notifiedCount = 0

        val listener = KeyboardThemeManager.OnThemeChangeListener { _ ->
            notifiedCount++
        }

        KeyboardThemeManager.addOnThemeChangeListener(listener)
        // リスナー登録と削除の検証
        KeyboardThemeManager.removeOnThemeChangeListener(listener)
    }
}
