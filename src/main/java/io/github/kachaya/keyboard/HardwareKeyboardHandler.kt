package io.github.kachaya.keyboard

import android.content.Context
import android.view.KeyEvent
import java.util.Locale

/**
 * 物理キーボードからの Android [KeyEvent] を解釈し、共通の [InputEvent] に変換する汎用ハンドラ。
 *
 * 画面キーボードと同様に「InputEvent を発行する入力ソース」として物理キーボードを抽象化します。
 * SandS (Space and Shift)、Ctrl ショートカット、ファンクションキー、Unicode 文字入力を一元処理します。
 */
class HardwareKeyboardHandler(
    /** SandS (Space and Shift) 機能を有効にするかどうか */
    var isSandSEnabled: Boolean = false,

    /** 物理キーボード配列（"jis109", "us", "builtin" 等） */
    var physicalKeyboardLayout: String = "jis109",

    /**
     * IME 固有の先行キーインターセプター。
     * 英語/日本語切り替えキーや特殊キーなど、汎用変換の前に処理したい [InputEvent] を返します。
     * null を返した場合は通常のキー変換処理が行われます。
     */
    var keyInterceptor: ((KeyEvent) -> InputEvent?)? = null
) {
    /** キーショートカット設定（キー識別子 "a", "b", "k" 等 -> アクションID） */
    private var shortcutMap: Map<String, String> = emptyMap()

    /**
     * ショートカット設定をコンテキストおよびカスタマイズ JSON から再読み込みします。
     *
     * @param context コンテキスト (null の場合はハードコードデフォルト)
     * @param customJson ユーザーがカスタマイズした JSON 文字列
     */
    fun reloadShortcuts(context: Context? = null, customJson: String? = null) {
        val list = KeyShortcutItem.fromJsonString(customJson, context)
        shortcutMap = list.associate { it.shortcutKey.lowercase(Locale.ROOT) to it.actionId }
    }

    /**
     * アクションID から対応する [InputEvent] を解決します。
     */
    fun resolveShortcutInputEvent(keyCode: Int, actionId: String?): InputEvent {
        val action = ShortcutAction.fromId(actionId)
        return action.toInputEvent(keyCode)
    }

    /** SandS: スペースキーが現在押下中かどうか */
    var isSpacePressed: Boolean = false
        private set

    /** SandS: スペースキー押下中に他のキーが打鍵されたか（Shiftとして消費されたか） */
    var isSandSUsed: Boolean = false
        private set

    /** Enter キーが消費されたかどうか（KeyUp での誤送信防止用フラグ） */
    var isEnterConsumed: Boolean = false

    /**
     * キーダウンイベントを解釈し、対応する [InputEvent] を [onAction] コールバック経由で通知します。
     *
     * @param event キーイベント
     * @param onAction 生成された [InputEvent] を受け取るコールバック。消費した場合は true を返す。
     * @return イベントが処理・消費された場合は true
     */
    fun onKeyDown(event: KeyEvent, onAction: (InputEvent) -> Boolean): Boolean {
        // 1. IME 固有の先行インターセプターチェック
        keyInterceptor?.invoke(event)?.let { inputEvent ->
            if (isSandSEnabled && isSpacePressed) {
                isSandSUsed = true
            }
            if (onAction(inputEvent)) {
                return true
            }
        }

        val keyCode = event.keyCode
        val isCtrl = event.isCtrlPressed || (event.metaState and KeyEvent.META_CTRL_ON) != 0

        // 2. Ctrl ショートカット処理
        if (isCtrl) {
            val specialKey = when (keyCode) {
                KeyEvent.KEYCODE_SPACE -> "ctrl_space"
                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> "ctrl_enter"
                KeyEvent.KEYCODE_DEL -> "ctrl_backspace"
                else -> null
            }
            if (specialKey != null) {
                val actionId = shortcutMap[specialKey]
                if (!actionId.isNullOrEmpty() && actionId != "none") {
                    val inputEvent = resolveShortcutInputEvent(keyCode, actionId)
                    if (onAction(inputEvent)) {
                        return true
                    }
                }
            } else {
                val label = KeyEvent.keyCodeToString(keyCode)
                    .removePrefix("KEYCODE_")
                    .lowercase(Locale.ROOT)
                if (label.length == 1) {
                    val actionId = shortcutMap[label]
                    val inputEvent = resolveShortcutInputEvent(keyCode, actionId)
                    if (onAction(inputEvent)) {
                        return true
                    }
                } else {
                    val inputEvent = InputEvent.ControlKey(keyCode)
                    if (onAction(inputEvent)) {
                        return true
                    }
                }
            }
        }

        // 3. Shift 状態の判定（SandS 考慮）
        var isShift = event.isShiftPressed || (event.metaState and KeyEvent.META_SHIFT_ON) != 0
        if (isSandSEnabled && isSpacePressed && keyCode != KeyEvent.KEYCODE_SPACE) {
            isShift = true
            isSandSUsed = true
        }

        // 4. 特殊機能キーの変換
        val specialShiftKey = if (isShift) {
            when (keyCode) {
                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> "shift_enter"
                KeyEvent.KEYCODE_SPACE -> if (!isSandSEnabled) "shift_space" else null
                KeyEvent.KEYCODE_TAB -> "shift_tab"
                KeyEvent.KEYCODE_DEL -> "shift_backspace"
                else -> null
            }
        } else null

        if (specialShiftKey != null) {
            val actionId = shortcutMap[specialShiftKey]
            if (!actionId.isNullOrEmpty()) {
                val action = ShortcutAction.fromId(actionId)
                if (action != ShortcutAction.NONE) {
                    if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                        isEnterConsumed = true
                    }
                    val inputEvent = action.toInputEvent(keyCode)
                    return onAction(inputEvent)
                }
            }
        }

        val standardEvent: InputEvent? = when (keyCode) {
            KeyEvent.KEYCODE_ESCAPE -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_ESCAPE, isShifted = isShift)
            KeyEvent.KEYCODE_DEL -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_DEL, isShifted = isShift)
            KeyEvent.KEYCODE_FORWARD_DEL -> InputEvent.Command(InputEvent.CommandType.DELETE_FORWARD)
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                isEnterConsumed = true
                InputEvent.FunctionalKey(KeyEvent.KEYCODE_ENTER, isShifted = isShift)
            }
            KeyEvent.KEYCODE_TAB -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_TAB, isShifted = isShift)
            KeyEvent.KEYCODE_DPAD_LEFT -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_LEFT, isShifted = isShift)
            KeyEvent.KEYCODE_DPAD_RIGHT -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_RIGHT, isShifted = isShift)
            KeyEvent.KEYCODE_DPAD_UP -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_UP, isShifted = isShift)
            KeyEvent.KEYCODE_DPAD_DOWN -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_DOWN, isShifted = isShift)
            KeyEvent.KEYCODE_SPACE -> {
                if (isSandSEnabled) {
                    isSpacePressed = true
                    return true
                } else {
                    if (isShift) InputEvent.Command(InputEvent.CommandType.FULL_WIDTH_SPACE)
                    else InputEvent.FunctionalKey(KeyEvent.KEYCODE_SPACE, isShifted = false)
                }
            }
            else -> null
        }

        if (standardEvent != null) {
            return onAction(standardEvent)
        }

        // 5. 通常の Unicode 文字入力の変換
        var metaState = event.metaState
        if (isShift) {
            metaState = metaState or KeyEvent.META_SHIFT_ON
        }
        val unicode = event.getUnicodeChar(metaState)
        if (unicode != 0) {
            val charEvent = InputEvent.Character(unicode)
            return onAction(charEvent)
        }

        return false
    }

    /**
     * キーアップイベントを解釈・処理します。
     * 主に SandS のスペースキー解放判定（Shiftとして使われなかった場合に空白を入力）を担当します。
     *
     * @param event キーイベント
     * @param onAction 生成された [InputEvent] を受け取るコールバック
     * @return イベントが処理・消費された場合は true
     */
    fun onKeyUp(event: KeyEvent, onAction: (InputEvent) -> Boolean): Boolean {
        val keyCode = event.keyCode

        if (keyCode == KeyEvent.KEYCODE_SPACE) {
            val isCtrl = event.isCtrlPressed || (event.metaState and KeyEvent.META_CTRL_ON) != 0
            if (isCtrl) return false

            if (isSandSEnabled) {
                isSpacePressed = false
                val wasUsedAsShift = isSandSUsed
                isSandSUsed = false

                // Shift 修飾として使われていなければ、スペースキーとして発火
                if (!wasUsedAsShift) {
                    return onAction(InputEvent.FunctionalKey(KeyEvent.KEYCODE_SPACE, isShifted = false))
                }
                return true
            }
        }

        if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
            if (isEnterConsumed) {
                isEnterConsumed = false
                return true
            }
        }

        return false
    }

    /**
     * 状態をリセットします（入力フォーカスが外れた場合など）。
     */
    fun reset() {
        isSpacePressed = false
        isSandSUsed = false
        isEnterConsumed = false
    }

    companion object {
        /**
         * [KeyEvent] のキーコードから入力文字（アルファベット・記号）を取得します。
         *
         * @param keyCode KeyEvent のキーコード
         * @return 文字列（文字が存在しない場合は null）
         */
        fun getCharFromKeyCode(keyCode: Int): String? = when (keyCode) {
            in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> ('a' + (keyCode - KeyEvent.KEYCODE_A)).toString()
            KeyEvent.KEYCODE_LEFT_BRACKET -> "["
            KeyEvent.KEYCODE_RIGHT_BRACKET -> "]"
            KeyEvent.KEYCODE_BACKSLASH -> "\\"
            KeyEvent.KEYCODE_SLASH -> "/"
            KeyEvent.KEYCODE_COMMA -> ","
            KeyEvent.KEYCODE_PERIOD -> "."
            else -> null
        }
    }
}
