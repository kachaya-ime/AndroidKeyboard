package io.github.kachaya.keyboard

import android.content.Context
import android.util.AttributeSet
import android.view.inputmethod.EditorInfo

/**
 * 記号や特定の機能キーを 1 行（バー状）で表示・管理するビューです。
 *
 * 物理キーボード使用時など、限られたスペースで補助的な記号入力手段を提供します。
 * 複数の面（行）を持つレイアウトでは、各面に定義されたモード遷移キー（S0, S1 等）で表示面を切り替えます。
 */
class SymbolKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    private val layoutName: String = "builtin"
) : KeyboardView(context, attrs) {

    private data class SymbolBarKey(
        val config: KeyConfig,
        val defaultIconResId: Int = 0
    )

    /** ページ（面）ごとのキーリスト。 */
    private var pages: List<List<SymbolBarKey>> = emptyList()

    /** 現在表示中のページ（面）インデックス。 */
    private var currentPageIndex: Int = 0

    /** 最新のエディタ情報（Enter 等の動的アイコン解決用）。 */
    private var currentEditorInfo: EditorInfo? = null

    /** 単一 Canvas 描画の記号バー本体。 */
    private val gridView: KeyGridCanvasView

    override var rowHeight: Int = 0
        set(value) {
            if (field != value) {
                field = value
                gridView.rowHeightPx = value
            }
        }

    init {
        orientation = HORIZONTAL

        gridView = KeyGridCanvasView(context).apply {
            onKeyDown = { _, _ ->
                performKeyFeedback(this, KeyFeedbackHelper.FeedbackType.STANDARD)
            }
            onKeyUp = { key, _, _ ->
                val config = key?.tag as? KeyConfig
                if (config != null) {
                    if (config.code in KeyConfig.CODE_MODE_0..KeyConfig.CODE_MODE_15) {
                        val targetMode = config.code - KeyConfig.CODE_MODE_0
                        if (targetMode in pages.indices) {
                            currentPageIndex = targetMode
                            updateSymbolButtons()
                        }
                    } else {
                        onKeyAction?.invoke(config)
                    }
                }
            }
        }
        addView(gridView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        readPrefs()
    }

    /**
     * カスタム記号レイアウトの設定を読み込みます。
     */
    override fun readPrefs() {
        super.readPrefs()
        gridView.refreshPalette()

        if (rowHeight <= 0) {
            rowHeight = resources.getDimension(R.dimen.kb_button_height).toInt()
        }
        gridView.rowHeightPx = rowHeight

        val unified = KeyboardLayoutManager.loadUnifiedLayout(context, layoutName)
        val maxMode = unified.flatMap { row ->
            row.flatMap { spec ->
                spec.modesText.keys + spec.modesType.keys + spec.modesIcon.keys
            }
        }.maxOrNull() ?: 0

        pages = if (maxMode > 0 && unified.size == 1) {
            val singleRow = unified.first()
            (0..maxMode).map { modeIdx ->
                singleRow.map { spec ->
                    val type = spec.getType(modeIdx)
                    val code = KeyConfigActionMapper.mapKeyTypeToCode(type)
                    SymbolBarKey(
                        config = KeyConfig(
                            label = spec.getText(modeIdx),
                            weight = spec.weight,
                            code = code
                        ),
                        defaultIconResId = spec.getIcon(modeIdx)
                    )
                }
            }
        } else {
            unified.map { row ->
                row.map { spec ->
                    val type = spec.getType(0)
                    val code = KeyConfigActionMapper.mapKeyTypeToCode(type)
                    SymbolBarKey(
                        config = KeyConfig(
                            label = spec.getText(0),
                            weight = spec.weight,
                            code = code
                        ),
                        defaultIconResId = spec.getIcon(0)
                    )
                }
            }
        }.filter { it.isNotEmpty() }

        currentPageIndex = if (pages.isEmpty()) 0 else currentPageIndex.coerceIn(0, pages.lastIndex)
        updateSymbolButtons()
    }

    override fun updateState(state: KeyboardState) {
        val editorInfoChanged = currentEditorInfo?.imeOptions != state.editorInfo?.imeOptions ||
                currentEditorInfo?.inputType != state.editorInfo?.inputType
        currentEditorInfo = state.editorInfo
        if (editorInfoChanged) {
            updateSymbolButtons()
        }
    }

    /** 候補選択中に表示する専用の文節・候補操作モードかどうか。 */
    var isClauseOperationMode: Boolean = false
        private set

    /**
     * 候補選択中の専用文節操作バー表示の有効/無効を切り替えます。
     */
    fun setClauseOperationMode(enabled: Boolean) {
        if (isClauseOperationMode != enabled) {
            isClauseOperationMode = enabled
            updateSymbolButtons()
        }
    }

    /**
     * 選択されている面のキーを CanvasKey に反映させます。
     */
    private fun updateSymbolButtons() {
        if (isClauseOperationMode) {
            updateClauseOperationButtons()
            return
        }

        val currentPage = pages.getOrNull(currentPageIndex).orEmpty()
        val row = mutableListOf<CanvasKey>()

        for (item in currentPage) {
            val config = item.config
            if (config.code == KeyConfig.CODE_GAP) {
                row.add(CanvasKey(weight = config.weight, isGap = true))
            } else {
                val isFunctional = config.code != KeyConfig.CODE_NONE
                val iconRes = KeyIconResolver.getDrawableResId(
                    code = config.code,
                    editorInfo = currentEditorInfo,
                    defaultResId = item.defaultIconResId
                )
                row.add(
                    CanvasKey(
                        weight = config.weight,
                        isEnabled = true,
                        label = if (iconRes != 0) "" else config.label,
                        iconResId = iconRes,
                        backgroundType = if (isFunctional) KeyBackgroundType.ACTION else KeyBackgroundType.NORMAL,
                        tag = config
                    )
                )
            }
        }

        gridView.setRows(if (row.isEmpty()) emptyList() else listOf(row))
    }

    /**
     * 候補選択中に表示する専用の文節・候補操作キーを反映させます。
     */
    private fun updateClauseOperationButtons() {
        val row = listOf(
            CanvasKey(
                weight = 1.0f,
                isEnabled = true,
                label = "◀文節",
                backgroundType = KeyBackgroundType.NORMAL,
                tag = KeyConfig("◀文節", 1.0f, KeyConfig.CODE_PREV_CLAUSE)
            ),
            CanvasKey(
                weight = 1.0f,
                isEnabled = true,
                label = "◀短く",
                backgroundType = KeyBackgroundType.NORMAL,
                tag = KeyConfig("◀短く", 1.0f, KeyConfig.CODE_CLAUSE_SHRINK)
            ),
            CanvasKey(
                weight = 1.0f,
                isEnabled = true,
                label = "長く▶",
                backgroundType = KeyBackgroundType.NORMAL,
                tag = KeyConfig("長く▶", 1.0f, KeyConfig.CODE_CLAUSE_EXTEND)
            ),
            CanvasKey(
                weight = 1.0f,
                isEnabled = true,
                label = "文節▶",
                backgroundType = KeyBackgroundType.NORMAL,
                tag = KeyConfig("文節▶", 1.0f, KeyConfig.CODE_NEXT_CLAUSE)
            ),
            CanvasKey(
                weight = 1.0f,
                isEnabled = true,
                label = "▲前",
                backgroundType = KeyBackgroundType.NORMAL,
                tag = KeyConfig("▲前", 1.0f, KeyConfig.CODE_PREV_CANDIDATE)
            ),
            CanvasKey(
                weight = 1.0f,
                isEnabled = true,
                label = "▼次",
                backgroundType = KeyBackgroundType.NORMAL,
                tag = KeyConfig("▼次", 1.0f, KeyConfig.CODE_NEXT_CANDIDATE)
            ),
            CanvasKey(
                weight = 1.2f,
                isEnabled = true,
                label = "確定",
                backgroundType = KeyBackgroundType.ACTION,
                tag = KeyConfig("確定", 1.2f, KeyConfig.CODE_COMMIT_CANDIDATE)
            )
        )
        gridView.setRows(listOf(row))
    }
}
