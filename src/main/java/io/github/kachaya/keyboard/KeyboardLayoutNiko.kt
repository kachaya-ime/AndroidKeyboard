package io.github.kachaya.keyboard

import android.content.Context
import android.view.KeyEvent
import android.view.View

/**
 * ニコタッチ入力（12キー・2タッチ入力）の文字トグルロジックおよび
 * [KeyboardLayoutProvider] 実装を提供するオブジェクトです。
 *
 * レイアウト定義自体は templates/niko_layout.json より動的に読み込まれます。
 */
object KeyboardLayoutNiko : KeyboardLayoutProvider {

    override val layoutId: String = "niko"
    override val displayName: String = "ニコタッチ (12キー)"
    override val rowCount: Int = 4

    private var activeKeyboardView: NikoKeyboardView? = null

    override fun createContainer(
        context: Context,
        rowHeight: Int,
        onAction: (InputEvent) -> Unit
    ): View {
        return NikoKeyboardView(context).apply {
            this.rowHeight = rowHeight
            this.onAction = onAction
            activeKeyboardView = this
        }
    }

    override fun updateState(state: KeyboardState) {
        activeKeyboardView?.updateState(state)
    }

    // ---------------------------------------------------------------------------------------------
    // Region: Niko Touch Character Toggling & Helpers
    // ---------------------------------------------------------------------------------------------

    val TOGGLE_MAP: Map<String, String> = mapOf(
        "あ" to "ぁ", "ぁ" to "あ",
        "い" to "ぃ", "ぃ" to "い",
        "う" to "ぅ", "ぅ" to "ゔ", "ゔ" to "う",
        "え" to "ぇ", "ぇ" to "え",
        "お" to "ぉ", "ぉ" to "お",

        "か" to "が", "が" to "か",
        "き" to "ぎ", "ぎ" to "き",
        "く" to "ぐ", "ぐ" to "く",
        "け" to "げ", "げ" to "け",
        "こ" to "ご", "ご" to "こ",

        "さ" to "ざ", "ざ" to "さ",
        "し" to "じ", "じ" to "し",
        "す" to "ず", "ず" to "す",
        "せ" to "ぜ", "ぜ" to "せ",
        "そ" to "ぞ", "ぞ" to "そ",

        "た" to "だ", "だ" to "た",
        "ち" to "ぢ", "ぢ" to "ち",
        "つ" to "っ", "っ" to "づ", "づ" to "つ",
        "て" to "で", "で" to "て",
        "と" to "ど", "ど" to "と",

        "は" to "ば", "ば" to "ぱ", "ぱ" to "は",
        "ひ" to "び", "び" to "ぴ", "ぴ" to "ひ",
        "ふ" to "ぶ", "ぶ" to "ぷ", "ぷ" to "ふ",
        "へ" to "べ", "べ" to "ぺ", "ぺ" to "へ",
        "ほ" to "ぼ", "ぼ" to "ぽ", "ぽ" to "ほ",

        "や" to "ゃ", "ゃ" to "や",
        "ゆ" to "ゅ", "ゅ" to "ゆ",
        "よ" to "ょ", "ょ" to "よ",
        "わ" to "ゎ", "ゎ" to "わ"
    )

    fun keyCodeToNikoKeyIndex(keyCode: Int): Int? = when (keyCode) {
        KeyEvent.KEYCODE_0 -> 0
        KeyEvent.KEYCODE_1 -> 1
        KeyEvent.KEYCODE_2 -> 2
        KeyEvent.KEYCODE_3 -> 3
        KeyEvent.KEYCODE_4 -> 4
        KeyEvent.KEYCODE_5 -> 5
        KeyEvent.KEYCODE_6 -> 6
        KeyEvent.KEYCODE_7 -> 7
        KeyEvent.KEYCODE_8 -> 8
        KeyEvent.KEYCODE_9 -> 9
        else -> null
    }

    fun isDirectCommit(charText: String): Boolean {
        if (charText == " ") return true
        val c = charText.firstOrNull() ?: return false
        return (c in 'a'..'z') || (c in 'A'..'Z') || (c in '0'..'9') ||
                c == '.' || c == '-' || c == '@' || c == '_' ||
                (c in '!'..'~') ||
                (c in "、。・？！")
    }

    fun toggleChar(input: String): String = TOGGLE_MAP[input] ?: input
}
