package io.github.kachaya.keyboard

import android.view.inputmethod.EditorInfo

/**
 * キーコードやキー種別、エディタのアクション状態に応じたキートップ用アイコン（DrawableRes）を解決するオブジェクト。
 */
object KeyIconResolver {

    /**
     * キーコードまたは KeyType に応じたアイコンリソースIDを返します。
     * アイコンが存在しない場合は 0 を返します。
     */
    fun getDrawableResId(
        code: Int,
        editorInfo: EditorInfo? = null,
        defaultResId: Int = 0
    ): Int {
        if (defaultResId != 0 && code != KeyConfig.CODE_ENTER) {
            return defaultResId
        }
        return when (code) {
            KeyConfig.CODE_BACKSPACE -> R.drawable.kb_backspace_24px
            KeyConfig.CODE_SPACE -> R.drawable.kb_space_bar_24px
            KeyConfig.CODE_ENTER -> getEnterKeyDrawableResId(editorInfo)
            KeyConfig.CODE_SETTINGS -> R.drawable.kb_settings_24px
            else -> defaultResId
        }
    }

    /**
     * KeyType に応じたアイコンリソースIDを返します。
     */
    fun getDrawableResId(
        type: KeyType,
        editorInfo: EditorInfo? = null,
        defaultResId: Int = 0
    ): Int {
        if (defaultResId != 0 && type != KeyType.ENTER) {
            return defaultResId
        }
        return when (type) {
            KeyType.BACKSPACE, KeyType.NIKO_BACKSPACE -> R.drawable.kb_backspace_24px
            KeyType.SPACE -> R.drawable.kb_space_bar_24px
            KeyType.ENTER -> getEnterKeyDrawableResId(editorInfo)
            KeyType.EMOJI -> R.drawable.kb_mood_24px
            KeyType.SETTINGS -> R.drawable.kb_settings_24px
            else -> defaultResId
        }
    }

    /**
     * エディタの imeOptions に適した Enter キーアイコンを返します（検索、送信、改行など）。
     */
    fun getEnterKeyDrawableResId(editorInfo: EditorInfo?): Int {
        if (editorInfo == null) return R.drawable.kb_keyboard_return_24px

        val inputType = editorInfo.inputType
        val isMultiline = (inputType and EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE) != 0

        if (isMultiline) {
            return R.drawable.kb_keyboard_return_24px
        }

        return when (editorInfo.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEARCH -> R.drawable.kb_search_24px
            EditorInfo.IME_ACTION_SEND -> R.drawable.kb_send_24px
            EditorInfo.IME_ACTION_GO -> R.drawable.kb_arrow_forward_24px
            EditorInfo.IME_ACTION_NEXT -> R.drawable.kb_keyboard_tab_24px
            EditorInfo.IME_ACTION_PREVIOUS -> R.drawable.kb_keyboard_tab_rtl_24px
            EditorInfo.IME_ACTION_DONE -> R.drawable.kb_check_24px
            else -> R.drawable.kb_keyboard_return_24px
        }
    }
}
