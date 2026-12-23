package io.github.kachaya.keyboard

import android.view.inputmethod.EditorInfo

/**
 * キーコードやキー種別、エディタのアクション状態に応じたキートップ用アイコン（DrawableRes）を解決するオブジェクト。
 */
object KeyIconResolver {

    /**
     * アイコン定義エントリー
     * @param resId ベクターアセットのリソースID
     * @param types 関連付ける KeyType（複数指定可）
     * @param names JSONレイアウト等で指定可能なアイコン名（拡張子なし・小文字で照合）
     */
    private data class IconDef(
        val resId: Int,
        val types: List<KeyType> = emptyList(),
        val names: List<String> = emptyList()
    )

    private val ICON_DEFINITIONS = listOf(
        IconDef(R.drawable.kb_backspace_24px, listOf(KeyType.BACKSPACE, KeyType.NIKO_BACKSPACE), listOf("backspace", "kb_backspace_24px")),
        IconDef(R.drawable.kb_space_bar_24px, listOf(KeyType.SPACE), listOf("space", "space_bar", "kb_space_bar_24px")),
        IconDef(R.drawable.kb_mood_24px, listOf(KeyType.EMOJI), listOf("emoji", "kb_mood_24px", "kb_ic_emoji_emotions_24")),
        IconDef(R.drawable.kb_settings_24px, listOf(KeyType.SETTINGS), listOf("settings", "kb_settings_24px")),

        // 方向キー
        IconDef(R.drawable.kb_arrow_right_24px, listOf(KeyType.DPAD_RIGHT), listOf("arrow_right", "kb_arrow_right_24px")),
        IconDef(R.drawable.kb_arrow_left_24px, listOf(KeyType.DPAD_LEFT), listOf("arrow_left", "kb_arrow_left_24px")),
        IconDef(R.drawable.kb_arrow_drop_up_24px, listOf(KeyType.DPAD_UP), listOf("arrow_up", "kb_arrow_drop_up_24px")),
        IconDef(R.drawable.kb_arrow_drop_down_24px, listOf(KeyType.DPAD_DOWN), listOf("arrow_down", "kb_arrow_drop_down_24px")),

        // 修飾・機能キー
        IconDef(R.drawable.kb_keyboard_control_key_24px, listOf(KeyType.CTRL), listOf("ctrl", "control", "kb_keyboard_control_key_24px")),
        IconDef(R.drawable.kb_keyboard_tab_24px, listOf(KeyType.TAB), listOf("tab", "kb_keyboard_tab_24px")),
        IconDef(R.drawable.kb_shift_24px, listOf(KeyType.SHIFT), listOf("shift", "kb_shift_24px")),
        IconDef(R.drawable.kb_lang_ja_24px, listOf(KeyType.LANG), listOf("lang_ja", "kb_lang_ja_24px")),
        IconDef(R.drawable.kb_niko_kana_24px, listOf(KeyType.NIKO_LANG), listOf("niko_kana", "kb_niko_kana_24px")),

        // KeyTypeには直接紐付かないが、名前指定されるアセット
        IconDef(R.drawable.kb_lang_en_24px, names = listOf("lang_en", "kb_lang_en_24px")),
        IconDef(R.drawable.kb_niko_num_24px, names = listOf("niko_num", "kb_niko_num_24px")),
        IconDef(R.drawable.kb_cycle_24px, names = listOf("cycle", "kb_cycle_24px")),
        IconDef(R.drawable.kb_shift_lock_24px, names = listOf("shift_lock", "kb_shift_lock_24px")),
        IconDef(R.drawable.kb_keyboard_tab_rtl_24px, names = listOf("tab_rtl", "kb_keyboard_tab_rtl_24px")),
        IconDef(R.drawable.kb_keyboard_return_24px, names = listOf("return", "enter", "kb_keyboard_return_24px")),
        IconDef(R.drawable.kb_send_24px, names = listOf("send", "kb_send_24px")),
        IconDef(R.drawable.kb_check_24px, names = listOf("check", "kb_check_24px")),
        IconDef(R.drawable.kb_search_24px, names = listOf("search", "kb_search_24px")),
        IconDef(R.drawable.kb_arrow_forward_24px, names = listOf("arrow_forward", "go", "kb_arrow_forward_24px")),
        IconDef(R.drawable.kb_delete_24px, names = listOf("delete", "kb_delete_24px")),
        IconDef(R.drawable.kb_delete_forever_24px, names = listOf("kb_delete_forever_24px")),
        IconDef(R.drawable.kb_expand_all_24px, names = listOf("kb_expand_all_24px")),
        IconDef(R.drawable.kb_collapse_all_24px, names = listOf("kb_collapse_all_24px"))
    )

    private val TYPE_TO_RES: Map<KeyType, Int> = buildMap {
        for (def in ICON_DEFINITIONS) {
            for (type in def.types) put(type, def.resId)
        }
    }

    private val NAME_TO_RES: Map<String, Int> = buildMap {
        for (def in ICON_DEFINITIONS) {
            for (name in def.names) put(name.lowercase(), def.resId)
        }
    }

    /**
     * レイアウト定義のアイコン名（例: "kb_cycle_24px"）に応じたアイコンリソースIDを返します。
     * リフレクションを使わずに静的リソースIDとして解決します。
     */
    fun getDrawableResByName(name: String): Int {
        val cleanName = name.removeSuffix(".xml").lowercase()
        return NAME_TO_RES[cleanName] ?: 0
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
        if (type == KeyType.ENTER) {
            return getEnterKeyDrawableResId(editorInfo)
        }
        return TYPE_TO_RES[type] ?: defaultResId
    }

    /**
     * キーコードまたは KeyType に応じたアイコンリソースIDを返します。
     * KeyConfigActionMapper を介して KeyType に委譲します。
     */
    fun getDrawableResId(
        code: Int,
        editorInfo: EditorInfo? = null,
        defaultResId: Int = 0
    ): Int {
        val type = KeyConfigActionMapper.mapCodeToKeyType(code)
        return getDrawableResId(type, editorInfo, defaultResId)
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

    /**
     * Shift キーの状態（通常 / ShiftLock）に適したアイコンを返します。
     */
    fun getShiftKeyDrawableResId(isShiftLocked: Boolean): Int {
        return if (isShiftLocked) {
            R.drawable.kb_shift_lock_24px
        } else {
            R.drawable.kb_shift_24px
        }
    }

    /**
     * 言語切り替えキーの状態（日本語 / 英語）に適したアイコンを返します。
     */
    fun getLangKeyDrawableResId(isEnglish: Boolean): Int {
        return if (isEnglish) {
            R.drawable.kb_lang_en_24px
        } else {
            R.drawable.kb_lang_ja_24px
        }
    }

    /**
     * ニコキーボードの文字種切り替えキーの状態（かな / 数字）に適したアイコンを返します。
     */
    fun getNikoLangKeyDrawableResId(isNumeric: Boolean): Int {
        return if (isNumeric) {
            R.drawable.kb_niko_num_24px
        } else {
            R.drawable.kb_niko_kana_24px
        }
    }
}
