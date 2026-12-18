package io.github.kachaya.keyboard

import android.content.Context
import android.util.AttributeSet
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import kotlin.math.max

/**
 * 記号や特定の機能キーを 1 行（バー状）で表示・管理するビューです。
 *
 * 物理キーボード使用時など、限られたスペースで補助的な記号入力手段を提供します。
 * 2 つの記号セットをトグルボタンで切り替えて表示できます。
 */
class SymbolKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : KeyboardView(context, attrs) {

    /** 1つ目の記号セット。 */
    private var symbolsPrimary: List<KeyConfig> = emptyList()

    /** 2つ目（切り替え後）の記号セット。 */
    private var symbolsSecondary: List<KeyConfig> = emptyList()

    /** 表示される最大ボタン数。 */
    private var maxButtonCount: Int = 0

    /** 現在、2つ目の記号セットを表示中かどうか。 */
    private var isAlternativeSymbols: Boolean = false

    /** 単一 Canvas 描画の記号バー本体。 */
    private val gridView: KeyGridCanvasView

    /** レイアウト（セット）を切り替えるためのトグルボタン。 */
    private val toggleKeyboardButton: ImageButton

    init {
        orientation = HORIZONTAL

        gridView = KeyGridCanvasView(context).apply {
            onKeyDown = { _, _ ->
                performKeyFeedback(this, KeyFeedbackHelper.FeedbackType.STANDARD)
            }
            onKeyUp = { key, _, _ ->
                (key?.tag as? KeyConfig)?.let { onKeyAction?.invoke(it) }
            }
        }

        toggleKeyboardButton = ImageButton(ContextThemeWrapper(context, R.style.KbFunctionButton), null, 0).apply {
            setOnClickListener(::onClickToggleKeyboardButton)
            setImageResource(R.drawable.kb_cycle_24px)
        }

        readPrefs()
        buildKeyboard()
    }

    /**
     * カスタム記号レイアウトの設定を読み込みます。
     */
    override fun readPrefs() {
        super.readPrefs()
        gridView.refreshPalette()

        val symLayout = KeyConfig.layoutFromAnyString(
            KeyboardLayoutManager.loadLayout(
                context,
                "custom_symbols_layout",
                AssetLoader.loadAssetString(context, "templates/combined_symbols.json")
            )
        )
        symbolsPrimary = symLayout.getOrNull(0)?.toList() ?: emptyList()
        symbolsSecondary = symLayout.getOrNull(1)?.toList() ?: emptyList()
        maxButtonCount = max(symbolsPrimary.size, symbolsSecondary.size)

        if (childCount > 0) {
            buildKeyboard()
        }
    }

    /**
     * 記号バーは現状、修飾キーの状態を反映しません。
     *
     * @param state 新しい状態
     */
    override fun updateState(state: KeyboardState) {
        // 記号バーは修飾キーの状態に依存しない
    }

    /**
     * 現在の定義に基づいて記号バーを構築します。
     */
    private fun buildKeyboard() {
        removeAllViews()

        if (maxButtonCount > 0) {
            (gridView.parent as? ViewGroup)?.removeView(gridView)
            addView(gridView, LayoutParams(0, LayoutParams.MATCH_PARENT, maxButtonCount.toFloat()))
        }

        (toggleKeyboardButton.parent as? ViewGroup)?.removeView(toggleKeyboardButton)
        addView(toggleKeyboardButton, LayoutParams(0, LayoutParams.MATCH_PARENT, 1.0f))

        updateSymbolButtons()
    }

    /**
     * 選択されている記号セットのラベルおよびスタイルを CanvasKey に反映させます。
     */
    private fun updateSymbolButtons() {
        val currentSet = if (isAlternativeSymbols) symbolsSecondary else symbolsPrimary
        val row = (0 until maxButtonCount).map { index ->
            val config = currentSet.getOrNull(index)
            if (config == null) {
                CanvasKey(weight = 1.0f, isEnabled = false, label = "", tag = null)
            } else {
                val isFunctional = config.code != KeyConfig.CODE_NONE
                val iconRes = KeyIconResolver.getDrawableResId(config.code)
                CanvasKey(
                    weight = 1.0f,
                    isEnabled = true,
                    label = if (iconRes != 0) "" else config.label,
                    iconResId = iconRes,
                    backgroundType = if (isFunctional) KeyBackgroundType.ACTION else KeyBackgroundType.NORMAL,
                    tag = config
                )
            }
        }
        gridView.setRows(if (row.isEmpty()) emptyList() else listOf(row))
    }

    /**
     * トグルボタン押下時の処理。記号セットを切り替えます。
     */
    private fun onClickToggleKeyboardButton(v: View) {
        performKeyFeedback(v, KeyFeedbackHelper.FeedbackType.STANDARD)
        isAlternativeSymbols = !isAlternativeSymbols
        updateSymbolButtons()
    }
}
