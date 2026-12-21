package io.github.kachaya.keyboard

import android.view.KeyEvent

/**
 * 従来の [KeyConfig] から新しい [InputEvent] への変換マッピングを行うオブジェクト。
 * 画面キーボードの旧レイアウト資産を活用しつつ、InputEvent 統一アーキテクチャへと繋ぎます。
 */
object KeyConfigActionMapper {

    /**
     * KeyConfig と現在の修飾キー状態から [InputEvent] を生成します。
     */
    fun map(
        config: KeyConfig,
        keyboardView: KeyboardView?,
        isControl: Boolean = false,
        isShifted: Boolean = false
    ): InputEvent? {
        if (config.code != KeyConfig.CODE_NONE) {
            return when (config.code) {
                KeyConfig.CODE_TAB -> if (isControl) InputEvent.ControlKey(KeyEvent.KEYCODE_TAB) else InputEvent.FunctionalKey(KeyEvent.KEYCODE_TAB, isShifted)
                KeyConfig.CODE_ESC -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_ESCAPE, isShifted)
                KeyConfig.CODE_LEFT -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_LEFT, isShifted)
                KeyConfig.CODE_RIGHT -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_RIGHT, isShifted)
                KeyConfig.CODE_UP -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_UP, isShifted)
                KeyConfig.CODE_DOWN -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_DOWN, isShifted)
                KeyConfig.CODE_BACKSPACE -> if (isControl) InputEvent.ControlKey(KeyEvent.KEYCODE_DEL) else InputEvent.FunctionalKey(KeyEvent.KEYCODE_DEL, isShifted)
                KeyConfig.CODE_ENTER -> if (isControl) InputEvent.ControlKey(KeyEvent.KEYCODE_ENTER) else InputEvent.FunctionalKey(KeyEvent.KEYCODE_ENTER, isShifted)
                KeyConfig.CODE_SPACE -> if (isControl) InputEvent.ControlKey(KeyEvent.KEYCODE_SPACE) else InputEvent.FunctionalKey(KeyEvent.KEYCODE_SPACE, isShifted)
                KeyConfig.CODE_SETTINGS -> InputEvent.Command(InputEvent.CommandType.LAUNCH_SETTINGS)
                KeyConfig.CODE_CLAUSE_SHRINK -> InputEvent.Command(InputEvent.CommandType.CLAUSE_SHRINK)
                KeyConfig.CODE_CLAUSE_EXTEND -> InputEvent.Command(InputEvent.CommandType.CLAUSE_EXTEND)
                KeyConfig.CODE_PREV_CLAUSE -> InputEvent.Command(InputEvent.CommandType.PREV_CLAUSE)
                KeyConfig.CODE_NEXT_CLAUSE -> InputEvent.Command(InputEvent.CommandType.NEXT_CLAUSE)
                KeyConfig.CODE_PREV_CANDIDATE -> InputEvent.Command(InputEvent.CommandType.PREV_CANDIDATE)
                KeyConfig.CODE_NEXT_CANDIDATE -> InputEvent.Command(InputEvent.CommandType.NEXT_CANDIDATE)
                KeyConfig.CODE_COMMIT_CANDIDATE -> InputEvent.Command(InputEvent.CommandType.COMMIT_CANDIDATE)
                else -> null
            }
        }

        val key = config.label
        if (key.isEmpty()) return null

        return if (key.length == 1) {
            if (isControl) {
                val keyCode = getKeyCode(key[0])
                if (keyCode != KeyEvent.KEYCODE_UNKNOWN) {
                    InputEvent.ControlKey(keyCode)
                } else null
            } else {
                InputEvent.Character(key[0].code)
            }
        } else {
            InputEvent.Text(key)
        }
    }

    private fun getKeyCode(c: Char): Int {
        val lower = c.lowercaseChar()
        return when (lower) {
            in 'a'..'z' -> KeyEvent.KEYCODE_A + (lower - 'a')
            '[' -> KeyEvent.KEYCODE_LEFT_BRACKET
            ']' -> KeyEvent.KEYCODE_RIGHT_BRACKET
            '\\' -> KeyEvent.KEYCODE_BACKSLASH
            '/' -> KeyEvent.KEYCODE_SLASH
            ',' -> KeyEvent.KEYCODE_COMMA
            '.' -> KeyEvent.KEYCODE_PERIOD
            else -> KeyEvent.KEYCODE_UNKNOWN
        }
    }

    fun mapKeyTypeToCode(type: KeyType): Int = when (type) {
        KeyType.SHIFT -> KeyConfig.CODE_SHIFT
        KeyType.CTRL -> KeyConfig.CODE_CTRL
        KeyType.SYMBOL -> KeyConfig.CODE_SYM
        KeyType.NORMAL -> KeyConfig.CODE_ABC
        KeyType.ENTER -> KeyConfig.CODE_ENTER
        KeyType.BACKSPACE -> KeyConfig.CODE_BACKSPACE
        KeyType.SPACE -> KeyConfig.CODE_SPACE
        KeyType.TAB -> KeyConfig.CODE_TAB
        KeyType.ESC -> KeyConfig.CODE_ESC
        KeyType.DPAD_LEFT -> KeyConfig.CODE_LEFT
        KeyType.DPAD_RIGHT -> KeyConfig.CODE_RIGHT
        KeyType.DPAD_UP -> KeyConfig.CODE_UP
        KeyType.DPAD_DOWN -> KeyConfig.CODE_DOWN
        KeyType.GAP -> KeyConfig.CODE_GAP
        KeyType.TO_S0 -> KeyConfig.CODE_MODE_0
        KeyType.TO_S1 -> KeyConfig.CODE_MODE_1
        KeyType.TO_S2 -> KeyConfig.CODE_MODE_2
        KeyType.TO_S3 -> KeyConfig.CODE_MODE_3
        KeyType.TO_S4 -> KeyConfig.CODE_MODE_4
        KeyType.TO_S5 -> KeyConfig.CODE_MODE_5
        KeyType.TO_S6 -> KeyConfig.CODE_MODE_6
        KeyType.TO_S7 -> KeyConfig.CODE_MODE_7
        KeyType.TO_S8 -> KeyConfig.CODE_MODE_8
        KeyType.TO_S9 -> KeyConfig.CODE_MODE_9
        KeyType.TO_S10 -> KeyConfig.CODE_MODE_10
        KeyType.TO_S11 -> KeyConfig.CODE_MODE_11
        KeyType.TO_S12 -> KeyConfig.CODE_MODE_12
        KeyType.TO_S13 -> KeyConfig.CODE_MODE_13
        KeyType.TO_S14 -> KeyConfig.CODE_MODE_14
        KeyType.TO_S15 -> KeyConfig.CODE_MODE_15
        KeyType.SETTINGS -> KeyConfig.CODE_SETTINGS
        else -> KeyConfig.CODE_NONE
    }

    fun mapCodeToKeyType(code: Int): KeyType = when (code) {
        KeyConfig.CODE_SHIFT -> KeyType.SHIFT
        KeyConfig.CODE_CTRL -> KeyType.CTRL
        KeyConfig.CODE_SYM -> KeyType.SYMBOL
        KeyConfig.CODE_ABC -> KeyType.NORMAL
        KeyConfig.CODE_ENTER -> KeyType.ENTER
        KeyConfig.CODE_BACKSPACE -> KeyType.BACKSPACE
        KeyConfig.CODE_SPACE -> KeyType.SPACE
        KeyConfig.CODE_TAB -> KeyType.TAB
        KeyConfig.CODE_ESC -> KeyType.ESC
        KeyConfig.CODE_LEFT -> KeyType.DPAD_LEFT
        KeyConfig.CODE_RIGHT -> KeyType.DPAD_RIGHT
        KeyConfig.CODE_UP -> KeyType.DPAD_UP
        KeyConfig.CODE_DOWN -> KeyType.DPAD_DOWN
        KeyConfig.CODE_GAP -> KeyType.GAP
        KeyConfig.CODE_MODE_0 -> KeyType.TO_S0
        KeyConfig.CODE_MODE_1 -> KeyType.TO_S1
        KeyConfig.CODE_MODE_2 -> KeyType.TO_S2
        KeyConfig.CODE_MODE_3 -> KeyType.TO_S3
        KeyConfig.CODE_MODE_4 -> KeyType.TO_S4
        KeyConfig.CODE_MODE_5 -> KeyType.TO_S5
        KeyConfig.CODE_MODE_6 -> KeyType.TO_S6
        KeyConfig.CODE_MODE_7 -> KeyType.TO_S7
        KeyConfig.CODE_MODE_8 -> KeyType.TO_S8
        KeyConfig.CODE_MODE_9 -> KeyType.TO_S9
        KeyConfig.CODE_MODE_10 -> KeyType.TO_S10
        KeyConfig.CODE_MODE_11 -> KeyType.TO_S11
        KeyConfig.CODE_MODE_12 -> KeyType.TO_S12
        KeyConfig.CODE_MODE_13 -> KeyType.TO_S13
        KeyConfig.CODE_MODE_14 -> KeyType.TO_S14
        KeyConfig.CODE_MODE_15 -> KeyType.TO_S15
        KeyConfig.CODE_SETTINGS -> KeyType.SETTINGS
        else -> KeyType.CHARACTER
    }
}
