package io.github.kachaya.keyboard

/**
 * 画面キーボードの配置指定（左寄せ、中央、右寄せ）。
 */
enum class KeyboardAlignment {
    LEFT,
    CENTER,
    RIGHT
}

/**
 * 左右ペイン（ボタンパネル）の仕様を表すデータクラス。
 */
data class PaneSpec(
    val defaultWeight: Float = 1.0f,
    val rows: List<List<KeySpec>> = emptyList()
)

/**
 * 中央ペイン（入力View等）の仕様を表すデータクラス。
 */
data class CenterPaneSpec(
    val type: String = "STROKE_VIEW",
    val defaultWeight: Float = 4.0f
)

/**
 * 3ペイン（左ペイン・中央View・右ペイン）構造のキーボードレイアウト仕様。
 */
data class ThreePaneLayoutSpec(
    val name: String,
    val defaultAlignment: KeyboardAlignment = KeyboardAlignment.CENTER,
    val leftPanel: PaneSpec = PaneSpec(),
    val centerView: CenterPaneSpec = CenterPaneSpec(),
    val rightPanel: PaneSpec = PaneSpec()
)
