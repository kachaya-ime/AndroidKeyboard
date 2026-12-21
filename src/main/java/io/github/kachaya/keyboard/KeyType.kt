package io.github.kachaya.keyboard

/**
 * キーボードボタンの種別を定義する列挙型 (文字キーかそれ以外の機能キーか)
 */
enum class KeyType {
    CHARACTER,     // 通常の文字入力
    BACKSPACE,     // バックスペース (カーソル左削除)
    DELETE,        // デリート (カーソル右削除)
    SPACE,         // スペース
    ENTER,         // Enter
    SHIFT,         // シフト面切り替え
    SYMBOL,        // 記号面へ移動
    NORMAL,        // NORMAL面へ移動
    LANG,          // 日英トグル (A / あ)
    EMOJI,         // 絵文字パレット
    SETTINGS,      // 設定画面を開く
    DPAD_LEFT,     // カーソル左
    DPAD_RIGHT,    // カーソル右
    DPAD_UP,       // カーソル上
    DPAD_DOWN,     // カーソル下
    CTRL,          // Ctrlキー
    ESC,           // Escapeキー
    TAB,           // Tabキー
    KATAKANA,      // カタカナキー
    GAP,           // 行の隙間・余白スペーサー
    NIKO_LANG,     // ニコ用3段階トグル (あ1)
    NIKO_KEY_0,    // ニコタッチ 0キー (0わ)
    NIKO_KEY_1,    // ニコタッチ 1キー
    NIKO_KEY_2,    // ニコタッチ 2キー
    NIKO_KEY_3,    // ニコタッチ 3キー
    NIKO_KEY_4,    // ニコタッチ 4キー
    NIKO_KEY_5,    // ニコタッチ 5キー
    NIKO_KEY_6,    // ニコタッチ 6キー
    NIKO_KEY_7,    // ニコタッチ 7キー
    NIKO_KEY_8,    // ニコタッチ 8キー
    NIKO_KEY_9,    // ニコタッチ 9キー
    KEY_STAR,      // * (STAR) キー (濁・小)
    KEY_POUND,     // # (POUND) キー (確定)
    NIKO_GUIDE_CHAR, // ニコタッチ2打目ガイド文字キー
    NIKO_CANCEL,     // ニコタッチ1打目画面に戻るキー
    NIKO_BACKSPACE,  // ニコタッチ2打目バックスペースキー
    NIKO_TOGGLE,     // ニコタッチ濁音/小文字トグルキー (*)
    NIKO_INPUT_STAR, // ニコタッチ *入力キー
    NIKO_INPUT_POUND,// ニコタッチ #入力キー
    NIKO_SYMBOL_PALETTE, // ニコタッチ記号パレット呼び出しキー (#)
    TO_S0,        // 0セット目 (s0: Normal/Top面) へ切り替え
    TO_S1,        // 1セット目 (s1: Shift/あ行面) へ切り替え
    TO_S2,        // 2セット目 (s2: Symbol/か行面) へ切り替え
    TO_S3,        // 3セット目 (s3: Ctrl/さ行面) へ切り替え
    TO_S4,        // 4セット目 (s4: た行面) へ切り替え
    TO_S5,        // 5セット目 (s5: な行面) へ切り替え
    TO_S6,        // 6セット目 (s6: は行面) へ切り替え
    TO_S7,        // 7セット目 (s7: ま行面) へ切り替え
    TO_S8,        // 8セット目 (s8: や行面) へ切り替え
    TO_S9,        // 9セット目 (s9: ら行面) へ切り替え
    TO_S10,       // 10セット目 (s10: わ行面) へ切り替え
    TO_S11,       // 11セット目 (s11: 数字専用面等) へ切り替え
    TO_S12,
    TO_S13,
    TO_S14,
    TO_S15;

    val toLayerIndex: Int?
        get() = when (this) {
            TO_S0 -> 0
            TO_S1 -> 1
            TO_S2 -> 2
            TO_S3 -> 3
            TO_S4 -> 4
            TO_S5 -> 5
            TO_S6 -> 6
            TO_S7 -> 7
            TO_S8 -> 8
            TO_S9 -> 9
            TO_S10 -> 10
            TO_S11 -> 11
            TO_S12 -> 12
            TO_S13 -> 13
            TO_S14 -> 14
            TO_S15 -> 15
            else -> null
        }

    val isNikoKey: Boolean
        get() = this in NIKO_KEY_0..NIKO_KEY_9

    val nikoKeyIndex: Int?
        get() = when (this) {
            NIKO_KEY_0 -> 0
            NIKO_KEY_1 -> 1
            NIKO_KEY_2 -> 2
            NIKO_KEY_3 -> 3
            NIKO_KEY_4 -> 4
            NIKO_KEY_5 -> 5
            NIKO_KEY_6 -> 6
            NIKO_KEY_7 -> 7
            NIKO_KEY_8 -> 8
            NIKO_KEY_9 -> 9
            else -> null
        }
}
