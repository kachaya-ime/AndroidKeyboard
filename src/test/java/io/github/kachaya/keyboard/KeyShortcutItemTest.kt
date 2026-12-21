package io.github.kachaya.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class KeyShortcutItemTest {

    @Test
    fun testDefaultKeyShortcutsMapping() {
        val defaults = KeyShortcutItem.getDefaultList().associateBy { it.shortcutKey }

        // 文字種変換 (Ctrl + YUIOP)
        assertEquals("hiragana", defaults["y"]?.actionId)
        assertEquals("katakana", defaults["u"]?.actionId)
        assertEquals("hankaku_katakana", defaults["i"]?.actionId)
        assertEquals("zenkaku_alpha", defaults["o"]?.actionId)
        assertEquals("hankaku_alpha", defaults["p"]?.actionId)

        // 文節伸縮 (Ctrl + KL)
        assertEquals("clause_extend", defaults["k"]?.actionId)
        assertEquals("clause_shrink", defaults["l"]?.actionId)

        // 文節移動 (Ctrl + FB)
        assertEquals("clause_prev", defaults["b"]?.actionId)
        assertEquals("clause_next", defaults["f"]?.actionId)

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
