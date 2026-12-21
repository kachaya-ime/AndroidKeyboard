package io.github.kachaya.keyboard

import org.junit.Assert.assertEquals
import org.junit.Test

class ShortcutActionRegistryTest {

    @Test
    fun testDefaultActionLabels() {
        assertEquals(
            "カーソル左 / 注目文節を左へ移動 (←)",
            ShortcutActionRegistry.getActionLabel("clause_prev")
        )
        assertEquals(
            "カーソル右 / 注目文節を右へ移動 (→)",
            ShortcutActionRegistry.getActionLabel("clause_next")
        )
        assertEquals(
            "次候補 / カーソル下移動 (↓)",
            ShortcutActionRegistry.getActionLabel("next_candidate")
        )
    }

    @Test
    fun testCustomActionLabelOverride() {
        ShortcutActionRegistry.customActionLabels = mapOf(
            "skk_kana_mode" to "SKKかなモード切り替え",
            "clause_prev" to "SKKカスタム文節左移動"
        )

        assertEquals("SKKかなモード切り替え", ShortcutActionRegistry.getActionLabel("skk_kana_mode"))
        assertEquals("SKKカスタム文節左移動", ShortcutActionRegistry.getActionLabel("clause_prev"))

        // クリーンアップ
        ShortcutActionRegistry.customActionLabels = emptyMap()
    }
}
