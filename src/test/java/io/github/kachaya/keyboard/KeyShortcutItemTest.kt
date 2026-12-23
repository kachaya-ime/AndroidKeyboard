package io.github.kachaya.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class KeyShortcutItemTest {

    @Test
    fun testDefaultKeyShortcutsMapping() {
        val defaults = KeyShortcutItem.getDefaultList().associateBy { it.shortcutKey }

        // SKK標準ショートカットの確認
        assertEquals("line_end", defaults["e"]?.actionId)
        assertEquals("completion", defaults["i"]?.actionId)
        assertEquals("skk_kana_mode", defaults["j"]?.actionId)
        assertEquals("kill_line", defaults["k"]?.actionId)
        assertEquals("convert_prev_word", defaults["l"]?.actionId)
        assertEquals("toggle_kana", defaults["q"]?.actionId)
        assertEquals("reconvert", defaults["u"]?.actionId)
        assertEquals("kill_word_backward", defaults["w"]?.actionId)
        assertEquals("none", defaults["y"]?.actionId)
        assertEquals("none", defaults["o"]?.actionId)
        assertEquals("none", defaults["p"]?.actionId)
        assertEquals("none", defaults["s"]?.actionId)

        // カーソル移動 (Ctrl + FB)
        assertEquals("cursor_left", defaults["b"]?.actionId)
        assertEquals("cursor_right", defaults["f"]?.actionId)

        // 予約フラグの確認 (ユーザー変更可能)
        assertFalse(defaults["b"]!!.isReserved)
        assertFalse(defaults["f"]!!.isReserved)
        assertFalse(defaults["p"]!!.isReserved)
    }

    @Test
    fun testReservedKeyCannotBeOverriddenInFromJsonString() {
        // Ctrl+A ("a") は isReserved = true
        // ユーザー設定 JSON で "clause_next" に上書きを試みる
        val userJson = """
            [
                {"key": "a", "action": "clause_next"},
                {"key": "b", "action": "hiragana"}
            ]
        """.trimIndent()

        val loaded = KeyShortcutItem.fromJsonString(userJson)
        val map = loaded.associateBy { it.shortcutKey }

        // Reserved なキー ("a") は上書きされず "select_all" のまま
        assertEquals("select_all", map["a"]?.actionId)
        // Reserved でないキー ("b") はユーザー指定のアクション ("hiragana") に上書きされる
        assertEquals("hiragana", map["b"]?.actionId)
    }
}
