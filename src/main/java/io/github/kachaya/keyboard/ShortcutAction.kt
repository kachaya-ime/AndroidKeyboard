package io.github.kachaya.keyboard

import android.view.KeyEvent

/**
 * キーボードショートカットおよび IME アクションの統一定義Enumです。
 *
 * [id] は設定 JSON (`default_key_shortcuts.json`) の actionId と一致し、
 * [label] は設定画面での表示ラベルを表します。
 */
enum class ShortcutAction(
    val id: String,
    val label: String,
    val isConfigurable: Boolean = true
) {
    NONE("none", "未割当 (OS/アプリへ委譲)"),

    // 文節操作・移動 (コンテキスト依存ハイブリッド動作)
    CLAUSE_PREV("clause_prev", "カーソル左 / 注目文節を左へ移動 (←)"),
    CLAUSE_NEXT("clause_next", "カーソル右 / 注目文節を右へ移動 (→)"),
    CLAUSE_SHRINK("clause_shrink", "注目文節を縮小 / 変換開始 (Shift+←)"),
    CLAUSE_EXTEND("clause_extend", "注目文節を拡大 / 変換開始 (Shift+→)"),

    // 文字種変換
    HIRAGANA("hiragana", "ひらがな変換"),
    KATAKANA("katakana", "全角カタカナ変換 / モード切替"),
    HANKAKU_KATAKANA("hankaku_katakana", "半角カタカナ変換"),
    ZENKAKU_ALPHA("zenkaku_alpha", "全角英数変換"),
    HANKAKU_ALPHA("hankaku_alpha", "半角英数変換"),
    RECONVERT("reconvert", "確定取り消し・再変換"),

    // パレット / UI表示
    TOGGLE_EMOJI_PALETTE("toggle_emoji_palette", "🎨 絵文字パレットの開閉"),
    TOGGLE_CANDIDATE_EXPAND("toggle_candidate_expand", "候補一覧展開/折りたたみ"),
    TOGGLE_LANGUAGE_MODE("toggle_language_mode", "モード切替"),
    LAUNCH_SETTINGS("launch_settings", "設定画面を開く"),

    // カーソル / 基本機能
    CURSOR_LEFT("cursor_left", "カーソル左移動"),
    CURSOR_RIGHT("cursor_right", "カーソル右移動"),
    CURSOR_UP("cursor_up", "カーソル上移動"),
    CURSOR_DOWN("cursor_down", "カーソル下移動"),
    COMMIT("commit", "確定 / 改行"),
    ESCAPE("escape", "キャンセル / 選択解除"),
    BACKSPACE("backspace", "前の1文字削除 (Backspace / Ctrl+H)"),
    DELETE_FORWARD("delete_forward", "後方の1文字削除 (Delete / Ctrl+D)"),
    NEXT_CANDIDATE("next_candidate", "次候補 / カーソル下移動 (↓)"),
    PREV_CANDIDATE("prev_candidate", "前候補 / カーソル上移動 (↑)"),
    FULL_WIDTH_SPACE("full_width_space", "全角スペース / 前候補"),

    // OSクリップボード標準アクション
    SELECT_ALL("select_all", "全選択"),
    COPY("copy", "コピー"),
    PASTE("paste", "貼り付け"),
    CUT("cut", "切り取り"),
    UNDO("undo", "元に戻す / Undo"),

    // エディタ拡張操作
    LINE_START("line_start", "行頭移動 (Line Start)", isConfigurable = false),
    LINE_END("line_end", "行末移動 (Line End)", isConfigurable = false),
    KILL_LINE("kill_line", "行末まで削除 (Kill Line)", isConfigurable = false),
    KILL_LINE_BACKWARD("kill_line_backward", "行頭まで削除", isConfigurable = false),
    KILL_WORD_BACKWARD("kill_word_backward", "単語単位で削除", isConfigurable = false),
    KANA_KEY("kana_key", "確定 / かなキー", isConfigurable = false),
    CANCEL("cancel", "キャンセル"),
    TOGGLE_EN_JP("toggle_en_jp", "英語 / 日本語切替", isConfigurable = false),
    RE_CONVERSION("re_conversion", "再変換", isConfigurable = false),
    FORWARD_DELETE("forward_delete", "カーソル右削除 (Delete)"),
    TOGGLE_KANA("toggle_kana", "かな / カナ切替", isConfigurable = false),
    OPEN_EMOJI("open_emoji", "絵文字ピッカーを開く", isConfigurable = false),
    INSERT_NEWLINE("insert_newline", "送信せずに改行 (Shift+Enter)"),
    DELETE_CHAR("delete_char", "1文字削除", isConfigurable = false),
    CONVERT_PREV_WORD("convert_prev_word", "前単語変換", isConfigurable = false),
    COMPLETION("completion", "補完", isConfigurable = false);

    /**
     * アクションに対応する標準の [InputEvent] を生成します。
     */
    fun toInputEvent(keyCode: Int = 0): InputEvent = when (this) {
        CLAUSE_PREV -> InputEvent.Command(InputEvent.CommandType.PREV_CLAUSE)
        CLAUSE_NEXT -> InputEvent.Command(InputEvent.CommandType.NEXT_CLAUSE)
        CLAUSE_SHRINK -> InputEvent.Command(InputEvent.CommandType.CLAUSE_SHRINK)
        CLAUSE_EXTEND -> InputEvent.Command(InputEvent.CommandType.CLAUSE_EXTEND)
        HIRAGANA -> InputEvent.Command(InputEvent.CommandType.COMMIT_HIRAGANA)
        KATAKANA -> InputEvent.Command(InputEvent.CommandType.COMMIT_KATAKANA)
        HANKAKU_KATAKANA -> InputEvent.Command(InputEvent.CommandType.COMMIT_HANKAKU_KATAKANA)
        ZENKAKU_ALPHA -> InputEvent.Command(InputEvent.CommandType.COMMIT_ZENKAKU_ALPHA)
        HANKAKU_ALPHA -> InputEvent.Command(InputEvent.CommandType.COMMIT_HANKAKU_ALPHA)
        RECONVERT -> InputEvent.Command(InputEvent.CommandType.RECONVERT)
        TOGGLE_EMOJI_PALETTE, OPEN_EMOJI -> InputEvent.Command(InputEvent.CommandType.TOGGLE_EMOJI_PICKER)
        TOGGLE_CANDIDATE_EXPAND -> InputEvent.Command(InputEvent.CommandType.TOGGLE_CANDIDATE_EXPAND)
        TOGGLE_LANGUAGE_MODE -> InputEvent.Command(InputEvent.CommandType.TOGGLE_EN_JP)
        CURSOR_LEFT -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_LEFT)
        CURSOR_RIGHT -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_RIGHT)
        CURSOR_UP -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_UP)
        CURSOR_DOWN -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_DOWN)
        COMMIT -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_ENTER)
        INSERT_NEWLINE -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_ENTER, isShifted = true)
        ESCAPE -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_ESCAPE)
        BACKSPACE, DELETE_CHAR -> InputEvent.FunctionalKey(KeyEvent.KEYCODE_DEL)
        DELETE_FORWARD, FORWARD_DELETE -> InputEvent.Command(InputEvent.CommandType.DELETE_FORWARD)
        NEXT_CANDIDATE -> InputEvent.Command(InputEvent.CommandType.NEXT_CANDIDATE)
        PREV_CANDIDATE -> InputEvent.Command(InputEvent.CommandType.PREV_CANDIDATE)
        FULL_WIDTH_SPACE -> InputEvent.Command(InputEvent.CommandType.FULL_WIDTH_SPACE)
        LAUNCH_SETTINGS -> InputEvent.Command(InputEvent.CommandType.LAUNCH_SETTINGS)
        SELECT_ALL -> InputEvent.Command(InputEvent.CommandType.SELECT_ALL)
        UNDO -> InputEvent.Command(InputEvent.CommandType.UNDO)
        CUT -> InputEvent.Command(InputEvent.CommandType.CUT)
        COPY -> InputEvent.Command(InputEvent.CommandType.COPY)
        PASTE -> InputEvent.Command(InputEvent.CommandType.PASTE)
        else -> if (keyCode != 0) InputEvent.ControlKey(keyCode) else InputEvent.Shortcut(this)
    }

    companion object {
        fun fromId(id: String?): ShortcutAction = when (id) {
            "skk_kana_mode" -> KANA_KEY
            "skk_kanji_mode" -> TOGGLE_KANA
            else -> if (id == null) NONE else entries.firstOrNull { it.id == id } ?: NONE
        }

        val configurableActionIds: List<String>
            get() = entries.filter { it.isConfigurable }.map { it.id }
    }
}

/**
 * ホスト IME アプリ固有のアクション表示ラベルのカスタマイズ（オーバーライド）を管理するレジストリです。
 */
object ShortcutActionRegistry {

    /**
     * ホスト IME 固有のアクション表示ラベルのオーバーライドマップ。
     * 例: `mapOf("skk_kana_mode" to "SKKかなモード切替")`
     */
    var customActionLabels: Map<String, String> = emptyMap()

    /**
     * 指定された [actionId] に対応する表示ラベルを取得します。
     * ホスト IME 固有のカスタマイズマップに定義されていればそれを返し、無ければ [ShortcutAction] の標準ラベルを返します。
     */
    fun getActionLabel(actionId: String): String {
        return customActionLabels[actionId] ?: ShortcutAction.fromId(actionId).label
    }
}
