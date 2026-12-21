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
            KeyShortcutItem("b", "Ctrl + B", "clause_prev"),
            KeyShortcutItem("c", "Ctrl + C", "copy", isReserved = true),
            KeyShortcutItem("d", "Ctrl + D", "none"),
            KeyShortcutItem("e", "Ctrl + E", "toggle_emoji_palette"),
            KeyShortcutItem("f", "Ctrl + F", "clause_next"),
            KeyShortcutItem("g", "Ctrl + G", "escape"),
            KeyShortcutItem("h", "Ctrl + H", "backspace"),
            KeyShortcutItem("i", "Ctrl + I", "hankaku_katakana"),
            KeyShortcutItem("j", "Ctrl + J", "none"),
            KeyShortcutItem("k", "Ctrl + K", "clause_extend"),
            KeyShortcutItem("l", "Ctrl + L", "clause_shrink"),
            KeyShortcutItem("m", "Ctrl + M", "commit"),
            KeyShortcutItem("n", "Ctrl + N", "next_candidate", isReserved = true),
            KeyShortcutItem("o", "Ctrl + O", "zenkaku_alpha"),
            KeyShortcutItem("p", "Ctrl + P", "hankaku_alpha"),
            KeyShortcutItem("q", "Ctrl + Q", "none"),
            KeyShortcutItem("r", "Ctrl + R", "none"),
            KeyShortcutItem("s", "Ctrl + S", "none"),
            KeyShortcutItem("t", "Ctrl + T", "none"),
            KeyShortcutItem("u", "Ctrl + U", "katakana"),
            KeyShortcutItem("v", "Ctrl + V", "paste", isReserved = true),
            KeyShortcutItem("w", "Ctrl + W", "none"),
            KeyShortcutItem("x", "Ctrl + X", "cut", isReserved = true),
            KeyShortcutItem("y", "Ctrl + Y", "hiragana"),
            KeyShortcutItem("z", "Ctrl + Z", "undo", isReserved = true)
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
                    map[obj.getString("key")] = obj.getString("action")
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
