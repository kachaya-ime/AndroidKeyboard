package io.github.kachaya.keyboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * ユーザー定義のキーショートカット設定項目を表すデータモデル
 */
data class KeyShortcutItem(
    val shortcutKey: String,     // キー識別子 ("a", "b", "k", "space_ctrl", "space_shift")
    val displayKeyCombo: String, // 画面表示用 ("Ctrl + A", "Ctrl + B", "Ctrl + Space" 等)
    val actionId: String,        // 割当アクションID ("select_all", "cursor_left", "katakana", "none" 等)
    val isReserved: Boolean = false // Androidシステム標準予約ショートカット (変更不可)
) {

    // ---------------------------------------------------------------------------------------------
    // Region: Default Shortcuts & JSON Serialization
    // ---------------------------------------------------------------------------------------------

    companion object {
        const val DEFAULT_ASSET_FILENAME = "default_key_shortcuts.json"

        /**
         * assets からデフォルトのキーショートカット設定を読み込みます。
         * [context] が null の場合やファイル読み込み失敗時はフォールバックリストを返します。
         */
        fun getDefaultList(context: Context? = null, filename: String = DEFAULT_ASSET_FILENAME): List<KeyShortcutItem> {
            if (context != null) {
                try {
                    val jsonString = context.assets.open(filename).bufferedReader().use { it.readText() }
                    val array = JSONArray(jsonString)
                    val list = mutableListOf<KeyShortcutItem>()
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val key = obj.getString("key")
                        val display = obj.optString("display", "Ctrl + ${key.uppercase(Locale.ROOT)}")
                        val action = obj.getString("action")
                        val isReserved = obj.optBoolean("isReserved", false)
                        list.add(KeyShortcutItem(key, display, action, isReserved))
                    }
                    if (list.isNotEmpty()) return list
                } catch (_: Exception) {
                    // Fallback to hardcoded defaults
                }
            }
            return getFallbackDefaultList()
        }

        private fun getFallbackDefaultList(): List<KeyShortcutItem> = listOf(
            KeyShortcutItem("a", "Ctrl + A", "select_all", isReserved = true),
            KeyShortcutItem("b", "Ctrl + B", "cursor_left"),
            KeyShortcutItem("c", "Ctrl + C", "copy", isReserved = true),
            KeyShortcutItem("d", "Ctrl + D", "forward_delete"),
            KeyShortcutItem("e", "Ctrl + E", "line_end"),
            KeyShortcutItem("f", "Ctrl + F", "cursor_right"),
            KeyShortcutItem("g", "Ctrl + G", "cancel"),
            KeyShortcutItem("h", "Ctrl + H", "backspace"),
            KeyShortcutItem("i", "Ctrl + I", "completion"),
            KeyShortcutItem("j", "Ctrl + J", "skk_kana_mode", isReserved = true),
            KeyShortcutItem("k", "Ctrl + K", "kill_line"),
            KeyShortcutItem("l", "Ctrl + L", "convert_prev_word"),
            KeyShortcutItem("m", "Ctrl + M", "commit"),
            KeyShortcutItem("n", "Ctrl + N", "next_candidate", isReserved = true),
            KeyShortcutItem("o", "Ctrl + O", "none"),
            KeyShortcutItem("p", "Ctrl + P", "none"),
            KeyShortcutItem("q", "Ctrl + Q", "toggle_kana", isReserved = true),
            KeyShortcutItem("r", "Ctrl + R", "convert_prev_word"),
            KeyShortcutItem("s", "Ctrl + S", "none"),
            KeyShortcutItem("t", "Ctrl + T", "none"),
            KeyShortcutItem("u", "Ctrl + U", "reconvert"),
            KeyShortcutItem("v", "Ctrl + V", "paste", isReserved = true),
            KeyShortcutItem("w", "Ctrl + W", "kill_word_backward"),
            KeyShortcutItem("x", "Ctrl + X", "cut", isReserved = true),
            KeyShortcutItem("y", "Ctrl + Y", "none"),
            KeyShortcutItem("z", "Ctrl + Z", "undo", isReserved = true),
            KeyShortcutItem("shift_enter", "Shift + Enter", "insert_newline"),
            KeyShortcutItem("shift_space", "Shift + Space", "full_width_space"),
            KeyShortcutItem("shift_tab", "Shift + Tab", "clause_shrink"),
            KeyShortcutItem("shift_backspace", "Shift + Backspace", "forward_delete"),
            KeyShortcutItem("ctrl_space", "Ctrl + Space", "toggle_language_mode"),
            KeyShortcutItem("ctrl_enter", "Ctrl + Enter", "commit")
        )

        fun toJsonString(items: List<KeyShortcutItem>): String {
            val array = JSONArray()
            for (item in items) {
                val obj = JSONObject()
                obj.put("key", item.shortcutKey)
                obj.put("action", item.actionId)
                array.put(obj)
            }
            return array.toString()
        }

        fun fromJsonString(json: String?, context: Context? = null): List<KeyShortcutItem> {
            val defaults = getDefaultList(context)
            if (json.isNullOrBlank()) return defaults

            return try {
                val array = JSONArray(json)
                val map = mutableMapOf<String, String>()
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val k = obj.getString("key")
                    var act = obj.getString("action")
                    if (k == "l" && (act == "clause_shrink" || act == "none")) {
                        act = "convert_prev_word"
                    }
                    if (k == "r" && (act == "convert_next_word" || act == "reconvert" || act == "none" || act == "clause_shrink")) {
                        act = "convert_prev_word"
                    }
                    map[k] = act
                }
                defaults.map { item ->
                    if (item.isReserved) {
                        item
                    } else {
                        val customAction = map[item.shortcutKey]
                        if (customAction != null && customAction in configurableActionIds) {
                            item.copy(actionId = customAction)
                        } else {
                            item
                        }
                    }
                }
            } catch (_: Exception) {
                defaults
            }
        }

        // -----------------------------------------------------------------------------------------
        // Region: Action ID & Label Registry
        // -----------------------------------------------------------------------------------------

        fun getActionLabel(actionId: String): String = ShortcutActionRegistry.getActionLabel(actionId)

        val configurableActionIds: List<String>
            get() = ShortcutAction.configurableActionIds
    }
}
