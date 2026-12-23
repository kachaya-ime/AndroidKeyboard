package io.github.kachaya.keyboard

import org.json.JSONException
import org.json.JSONObject
import java.util.Locale

/**
 * 1つのキーの定義（ラベルとウェイト）を保持するクラスです。
 * 通常・シフト・記号などの各レイアウトは、このオブジェクトの独立したリストとして構成されます。
 */
data class KeyConfig(
    var label: String = "",
    var weight: Float = 1.0f,
    var code: Int = CODE_NONE
) {

    /** 機能キーのコンストラクタ（ウェイト 1.0 / ウェイト指定） */
    constructor(code: Int, weight: Float = 1.0f) : this(getDefaultLabel(code), weight, code)

    /**
     * このキーが長押しによるリピート入力（連打）に対応しているかどうかを判定します。
     */
    val isRepeatable: Boolean
        get() = when (code) {
            CODE_BACKSPACE,
            CODE_LEFT,
            CODE_RIGHT,
            CODE_UP,
            CODE_DOWN -> true

            else -> false
        }

    override fun toString(): String {
        val obj = JSONObject()
        try {
            obj.put("label", label)
            if (weight != 1.0f) {
                obj.put("weight", weight.toDouble())
            }
            if (code != CODE_NONE) {
                obj.put("code", codeToString(code))
            }
        } catch (_: JSONException) {
        }
        return obj.toString()
    }

    companion object {
        // --- Functional Codes ---
        const val CODE_NONE = 0
        const val CODE_SHIFT = 1
        const val CODE_ENTER = 2
        const val CODE_BACKSPACE = 3
        const val CODE_SPACE = 4
        const val CODE_SYM = 5
        const val CODE_CTRL = 6
        const val CODE_TAB = 7
        const val CODE_LEFT = 8
        const val CODE_RIGHT = 9
        const val CODE_UP = 10
        const val CODE_DOWN = 11
        const val CODE_GAP = 12
        const val CODE_ABC = 13
        const val CODE_SHORTCUT = 14 // Graffitiのショートカット
        const val CODE_CANCEL = 15   // Graffitiのキャンセル、右下→左上
        const val CODE_8_2_8 = 16    // Graffitiでは未定義、左下→右上→左下
        const val CODE_10_4_10 = 17  // Graffitiでは未定義、左上→右下→左上
        const val CODE_ESC = 18
        const val CODE_MODE_0 = 19
        const val CODE_MODE_1 = 20
        const val CODE_MODE_2 = 21
        const val CODE_MODE_3 = 22
        const val CODE_MODE_4 = 23
        const val CODE_MODE_5 = 24
        const val CODE_MODE_6 = 25
        const val CODE_MODE_7 = 26
        const val CODE_MODE_8 = 27
        const val CODE_MODE_9 = 28
        const val CODE_MODE_10 = 29
        const val CODE_MODE_11 = 30
        const val CODE_MODE_12 = 31
        const val CODE_MODE_13 = 32
        const val CODE_MODE_14 = 33
        const val CODE_MODE_15 = 34
        const val CODE_SETTINGS = 35
        const val CODE_CLAUSE_SHRINK = 36
        const val CODE_CLAUSE_EXTEND = 37
        const val CODE_PREV_CLAUSE = 38
        const val CODE_NEXT_CLAUSE = 39
        const val CODE_PREV_CANDIDATE = 40
        const val CODE_NEXT_CANDIDATE = 41
        const val CODE_COMMIT_CANDIDATE = 42
        const val CODE_LANG = 43

        /** ファイル保存用の識別名に変換します */
        fun codeToString(code: Int): String? = when (code) {
            CODE_SHIFT -> "SHIFT"
            CODE_ENTER -> "ENTER"
            CODE_BACKSPACE -> "BACKSPACE"
            CODE_SPACE -> "SPACE"
            CODE_SYM -> "SYM"
            CODE_CTRL -> "CTRL"
            CODE_TAB -> "TAB"
            CODE_LEFT -> "LEFT"
            CODE_RIGHT -> "RIGHT"
            CODE_UP -> "UP"
            CODE_DOWN -> "DOWN"
            CODE_GAP -> "GAP"
            CODE_ABC -> "ABC"
            CODE_ESC -> "ESC"
            CODE_LANG -> "LANG"
            CODE_MODE_0 -> "S0"
            CODE_MODE_1 -> "S1"
            CODE_MODE_2 -> "S2"
            CODE_MODE_3 -> "S3"
            CODE_MODE_4 -> "S4"
            CODE_MODE_5 -> "S5"
            CODE_MODE_6 -> "S6"
            CODE_MODE_7 -> "S7"
            CODE_MODE_8 -> "S8"
            CODE_MODE_9 -> "S9"
            CODE_MODE_10 -> "S10"
            CODE_MODE_11 -> "S11"
            CODE_MODE_12 -> "S12"
            CODE_MODE_13 -> "S13"
            CODE_MODE_14 -> "S14"
            CODE_MODE_15 -> "S15"
            CODE_SETTINGS -> "SETTINGS"
            CODE_CLAUSE_SHRINK -> "CLAUSE_SHRINK"
            CODE_CLAUSE_EXTEND -> "CLAUSE_EXTEND"
            CODE_PREV_CLAUSE -> "PREV_CLAUSE"
            CODE_NEXT_CLAUSE -> "NEXT_CLAUSE"
            CODE_PREV_CANDIDATE -> "PREV_CANDIDATE"
            CODE_NEXT_CANDIDATE -> "NEXT_CANDIDATE"
            CODE_COMMIT_CANDIDATE -> "COMMIT_CANDIDATE"
            else -> null
        }

        /** 識別名からコードに変換します（大文字小文字を区別しません） */
        fun stringToCode(s: String?): Int {
            if (s.isNullOrEmpty()) return CODE_NONE
            return when (s.uppercase(Locale.ROOT)) {
                "SHIFT" -> CODE_SHIFT
                "ENTER" -> CODE_ENTER
                "BACKSPACE" -> CODE_BACKSPACE
                "SPACE" -> CODE_SPACE
                "SYM" -> CODE_SYM
                "CTRL" -> CODE_CTRL
                "TAB" -> CODE_TAB
                "LEFT" -> CODE_LEFT
                "RIGHT" -> CODE_RIGHT
                "UP" -> CODE_UP
                "DOWN" -> CODE_DOWN
                "GAP" -> CODE_GAP
                "ABC" -> CODE_ABC
                "ESC", "ESCAPE" -> CODE_ESC
                "L0", "TO_L0", "S0", "TO_S0" -> CODE_MODE_0
                "L1", "TO_L1", "S1", "TO_S1" -> CODE_MODE_1
                "L2", "TO_L2", "S2", "TO_S2" -> CODE_MODE_2
                "L3", "TO_L3", "S3", "TO_S3" -> CODE_MODE_3
                "L4", "TO_L4", "S4", "TO_S4" -> CODE_MODE_4
                "L5", "TO_L5", "S5", "TO_S5" -> CODE_MODE_5
                "L6", "TO_L6", "S6", "TO_S6" -> CODE_MODE_6
                "L7", "TO_L7", "S7", "TO_S7" -> CODE_MODE_7
                "L8", "TO_L8", "S8", "TO_S8" -> CODE_MODE_8
                "L9", "TO_L9", "S9", "TO_S9" -> CODE_MODE_9
                "L10", "TO_L10", "S10", "TO_S10" -> CODE_MODE_10
                "L11", "TO_L11", "S11", "TO_S11" -> CODE_MODE_11
                "L12", "TO_L12", "S12", "TO_S12" -> CODE_MODE_12
                "L13", "TO_L13", "S13", "TO_S13" -> CODE_MODE_13
                "L14", "TO_L14", "S14", "TO_S14" -> CODE_MODE_14
                "L15", "TO_L15", "S15", "TO_S15" -> CODE_MODE_15
                "SETTINGS" -> CODE_SETTINGS
                "CLAUSE_SHRINK" -> CODE_CLAUSE_SHRINK
                "CLAUSE_EXTEND" -> CODE_CLAUSE_EXTEND
                "PREV_CLAUSE" -> CODE_PREV_CLAUSE
                "NEXT_CLAUSE" -> CODE_NEXT_CLAUSE
                "PREV_CANDIDATE" -> CODE_PREV_CANDIDATE
                "NEXT_CANDIDATE" -> CODE_NEXT_CANDIDATE
                "COMMIT_CANDIDATE" -> CODE_COMMIT_CANDIDATE
                "LANG" -> CODE_LANG
                else -> CODE_NONE
            }
        }

        /** 各機能のデフォルトの表示ラベルを返します */
        fun getDefaultLabel(code: Int): String = when (code) {
            CODE_SPACE -> "⌴"
            CODE_ENTER -> "⏎"
            CODE_BACKSPACE -> "⌫"
            CODE_SHIFT -> "⇧"
            CODE_CTRL -> "Ctrl"
            CODE_TAB -> "Tab"
            CODE_ESC -> "Esc"
            CODE_LEFT -> "◂"
            CODE_UP -> "▴"
            CODE_DOWN -> "▾"
            CODE_RIGHT -> "▸"
            CODE_SYM -> "@!?"
            CODE_GAP -> "Gap"
            CODE_ABC -> "abc"
            CODE_LANG -> "あa"
            in CODE_MODE_0..CODE_MODE_15 -> "Set ${code - CODE_MODE_0}"
            CODE_SETTINGS -> "⚙"
            CODE_CLAUSE_SHRINK -> "◀短く"
            CODE_CLAUSE_EXTEND -> "長く▶"
            CODE_PREV_CLAUSE -> "◀文節"
            CODE_NEXT_CLAUSE -> "文節▶"
            CODE_PREV_CANDIDATE -> "▲前"
            CODE_NEXT_CANDIDATE -> "▼次"
            CODE_COMMIT_CANDIDATE -> "確定"
            else -> ""
        }

        /**
         * レイアウト（2次元配列）を JSON 形式の文字列に変換します。
         *
         * 各キーを 1 行に配置する人間が読みやすいインデント付きの形式で出力します。
         *
         * @param layout 変換対象のレイアウト配列
         * @return JSON 文字列
         */
        fun layoutToJsonString(layout: Array<Array<KeyConfig>>): String = buildString {
            append("[\n")
            layout.forEachIndexed { i, row ->
                append("    [\n")
                row.forEachIndexed { j, config ->
                    val escapedLabel = config.label.replace("\\", "\\\\").replace("\"", "\\\"")
                    append("      { \"label\": \"").append(escapedLabel).append("\"")
                    if (config.code != CODE_NONE) {
                        append(", \"code\": \"").append(codeToString(config.code)).append("\"")
                    }
                    if (config.weight != 1.0f) {
                        append(", \"weight\": ").append(config.weight)
                    }
                    append(" }")
                    if (j < row.lastIndex) append(",")
                    append("\n")
                }
                append("    ]")
                if (i < layout.lastIndex) append(",")
                append("\n")
            }
            append("  ]")
        }

        /**
         * 複数のレイアウト（通常・シフト・記号等）を含むマップを、バックアップ用の JSON 形式文字列に変換します。
         *
         * @param layouts 保存するレイアウトのマップ
         * @return JSON 文字列
         */
        fun backupToJsonString(layouts: Map<String, Array<Array<KeyConfig>>>): String = buildString {
            append("{\n")
            val entries = layouts.entries.toList()
            entries.forEachIndexed { i, (key, layout) ->
                append("  \"").append(key).append("\": ")
                append(layoutToJsonString(layout))
                if (i < entries.lastIndex) append(",")
                append("\n")
            }
            append("}")
        }

        /**
         * JSON 文字列から単一の KeyConfig を生成します。
         *
         * @param s 単一キーの JSON 文字列
         * @return KeyConfig インスタンス
         */
        fun fromString(s: String): KeyConfig = try {
            val obj = JSONObject(s)
            val label = obj.optString("label", "")
            val weight = obj.optDouble("weight", 1.0).toFloat()
            val code = if (obj.has("code")) stringToCode(obj.getString("code")) else CODE_NONE
            KeyConfig(label, weight, code)
        } catch (_: Exception) {
            KeyConfig("", 1.0f)
        }
    }
}
