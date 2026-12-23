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
    TO_L0,        // レイヤー0 (l0: Normal/Top面) へ切り替え
    TO_L1,        // レイヤー1 (l1: Shift/あ行面) へ切り替え
    TO_L2,        // レイヤー2 (l2: Symbol/か行面) へ切り替え
    TO_L3,        // レイヤー3 (l3: さ行面等) へ切り替え
    TO_L4,        // レイヤー4 (l4: た行面) へ切り替え
    TO_L5,        // レイヤー5 (l5: な行面) へ切り替え
    TO_L6,        // レイヤー6 (l6: は行面) へ切り替え
    TO_L7,        // レイヤー7 (l7: ま行面) へ切り替え
    TO_L8,        // レイヤー8 (l8: や行面) へ切り替え
    TO_L9,        // レイヤー9 (l9: ら行面) へ切り替え
    TO_L10,       // レイヤー10 (l10: わ行面) へ切り替え
    TO_L11,       // レイヤー11 (l11: 数字専用面等) へ切り替え
    TO_L12,
    TO_L13,
    TO_L14,
    TO_L15;

    val toLayerIndex: Int?
        get() = when (this) {
            TO_L0 -> 0
            TO_L1 -> 1
            TO_L2 -> 2
            TO_L3 -> 3
            TO_L4 -> 4
            TO_L5 -> 5
            TO_L6 -> 6
            TO_L7 -> 7
            TO_L8 -> 8
            TO_L9 -> 9
            TO_L10 -> 10
            TO_L11 -> 11
            TO_L12 -> 12
            TO_L13 -> 13
            TO_L14 -> 14
            TO_L15 -> 15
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
