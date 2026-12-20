package io.github.kachaya.keyboard

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.inputmethod.EditorInfo

/**
 * カスタムレイアウト（QWERTY、Tablet 等）を持つソフトウェアキーボードビューの共通基底クラスです。
 *
 * 単一の [KeyGridCanvasView] 上にすべてのキーを描画し、
 * 通常・シフト・記号等のレイアウト切り替え、修飾キー状態の反映、
 * マルチタッチ（Chording）・指移動ハイライト・キーリピート入力を共通で提供します。
 */
abstract class BaseLayoutKeyboardView : KeyboardView {

    /** レイアウトのベースキー名。 */
    protected val baseKey: String

    /** 単一 Canvas 描画のキーグリッドビュー。 */
    private val gridView: KeyGridCanvasView

    /** 1行あたりの高さ（ピクセル）。変更時にキーボードの高さを更新します。 */
    override var rowHeight: Int = 0
        set(value) {
            if (field != value) {
                field = value
                gridView.rowHeightPx = value
            }
        }

    /** 現在の Shift 状態。 */
    protected var isShifted: Boolean = false

    /** 現在の Shift ロック状態。 */
    protected var isShiftLocked: Boolean = false

    /** 現在の Control 状態。 */
    protected var isControl: Boolean = false

    /** 現在の 記号レイアウト 状態。 */
    protected var isSymbol: Boolean = false

    /** リピート入力用のハンドラ。 */
    protected val repeatHandler = Handler(Looper.getMainLooper())

    /** リピート実行タスク。 */
    protected var repeatRunnable: Runnable? = null

    /** リピートを開始したポインタID。 */
    private var repeatPointerId: Int = -1

    /** 統合 KeySpec レイアウト定義（グリッド固定） */
    protected var unifiedLayout: List<List<KeySpec>>? = null

    protected var currentModeIndex: Int = 0
    protected var currentEditorInfo: EditorInfo? = null

    constructor(context: Context, attrs: AttributeSet?, baseKey: String) : super(context, attrs) {
        this.baseKey = baseKey
        orientation = VERTICAL

        gridView = KeyGridCanvasView(context).apply {
            onKeyDown = { key, pointerId -> handleKeyDown(key, pointerId) }
            onKeySlide = { _, _, pointerId ->
                if (pointerId == repeatPointerId) {
                    stopRepeat()
                }
            }
            onKeyUp = { key, initialKey, pointerId -> handleKeyUp(key, initialKey, pointerId) }
            onTouchCancel = { handleTouchCancel() }
        }
        addView(gridView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        readPrefs()
    }

    /**
     * 共有設定および内部ストレージから、最新のレイアウト定義を読み込みます。
     */
    override fun readPrefs() {
        super.readPrefs()
        gridView.refreshPalette()

        if (rowHeight <= 0) {
            rowHeight = resources.getDimension(R.dimen.kb_button_height).toInt()
        }
        gridView.rowHeightPx = rowHeight

        val layoutName = when {
            baseKey.contains("tablet") -> "tablet"
            baseKey.contains("builtin") -> "builtin"
            else -> "qwerty"
        }
        unifiedLayout = KeyboardLayoutManager.loadUnifiedLayout(context, layoutName)
        rebuildUnifiedKeys()
    }

    override fun updateState(state: KeyboardState) {
        val editorInfoChanged = currentEditorInfo?.imeOptions != state.editorInfo?.imeOptions ||
                currentEditorInfo?.inputType != state.editorInfo?.inputType
        val layoutChanged = isShifted != state.shifted ||
                isShiftLocked != state.shiftLocked ||
                isControl != state.control ||
                isSymbol != state.symbol ||
                currentModeIndex != state.modeIndex ||
                editorInfoChanged
        isShifted = state.shifted
        isShiftLocked = state.shiftLocked
        isControl = state.control
        isSymbol = state.symbol
        currentModeIndex = state.modeIndex
        currentEditorInfo = state.editorInfo

        if (layoutChanged) {
            updateLayout()
        }
    }

    /**
     * 現在の状態に適したレイアウトを選択し、UI を更新します。
     */
    protected fun updateLayout() {
        updateUnifiedKeyLabels()
        updateKeyStates()
    }

    /**
     * 統合 KeySpec 定義に基づき、CanvasKey のグリッドを構築します。
     */
    protected fun rebuildUnifiedKeys() {
        val layout = unifiedLayout ?: return
        val modeIdx = resolveCurrentModeIndex()

        val rows = layout.map { rowSpec ->
            rowSpec.map { spec ->
                if (spec.normalType == KeyType.GAP) {
                    CanvasKey(weight = spec.weight, isGap = true)
                } else {
                    val type = spec.getType(modeIdx)
                    val code = mapKeyTypeToCode(type)
                    val defaultIconRes = spec.getIcon(modeIdx)
                    val iconRes = KeyIconResolver.getDrawableResId(code, currentEditorInfo, defaultResId = defaultIconRes)
                    val isFunctional = code != KeyConfig.CODE_NONE
                    CanvasKey(
                        weight = spec.weight,
                        label = if (iconRes != 0) "" else spec.getText(modeIdx),
                        iconResId = iconRes,
                        backgroundType = if (isFunctional) KeyBackgroundType.ACTION else KeyBackgroundType.NORMAL,
                        repeatable = spec.repeatable,
                        tag = spec
                    )
                }
            }
        }
        gridView.setRows(rows)
        updateKeyStates()
    }

    private fun handleKeyDown(key: CanvasKey, pointerId: Int) {
        val spec = key.tag as? KeySpec ?: return
        performKeyFeedback(gridView, spec.normalType, mapKeyTypeToCode(spec.normalType))

        // 修飾キー（Shift, Ctrl）の押しっぱなし（Chording）開始
        if (spec.normalType == KeyType.SHIFT && !isShiftLocked) {
            isShifted = true
            updateLayout()
        } else if (spec.normalType == KeyType.CTRL) {
            isControl = true
            updateLayout()
        }

        if (spec.repeatable) {
            stopRepeat()
            val runnable = object : Runnable {
                override fun run() {
                    dispatchSpecAction(spec)
                    repeatHandler.postDelayed(this, 50)
                }
            }
            repeatRunnable = runnable
            repeatPointerId = pointerId
            dispatchSpecAction(spec)
            repeatHandler.postDelayed(runnable, 500)
        }
    }

    private fun handleKeyUp(targetKey: CanvasKey?, initialKey: CanvasKey?, pointerId: Int) {
        if (pointerId == repeatPointerId) {
            stopRepeat()
        }

        val initialSpec = initialKey?.tag as? KeySpec
        val targetSpec = targetKey?.tag as? KeySpec

        if (targetSpec == null) {
            if (initialSpec?.normalType == KeyType.SHIFT && isShifted && !isShiftLocked) {
                isShifted = false
                updateLayout()
            } else if (initialSpec?.normalType == KeyType.CTRL && isControl) {
                isControl = false
                updateLayout()
            }
            return
        }

        if (targetSpec.normalType == KeyType.SHIFT) {
            if (isShiftLocked) {
                isShiftLocked = false
                isShifted = false
            } else {
                dispatchSpecAction(targetSpec)
            }
            updateLayout()
        } else if (targetSpec.normalType == KeyType.CTRL) {
            isControl = false
            updateLayout()
        } else if (!(targetKey === initialKey && initialSpec?.repeatable == true)) {
            dispatchSpecAction(targetSpec)
            if (isShifted && !isShiftLocked) {
                isShifted = false
                updateLayout()
            }
            if (isControl) {
                isControl = false
                updateLayout()
            }
        }
    }

    private fun handleTouchCancel() {
        stopRepeat()
        if (isShifted && !isShiftLocked) {
            isShifted = false
            updateLayout()
        }
        if (isControl) {
            isControl = false
            updateLayout()
        }
    }

    private fun stopRepeat() {
        repeatRunnable?.let {
            repeatHandler.removeCallbacks(it)
            repeatRunnable = null
        }
        repeatPointerId = -1
    }

    private fun resolveCurrentModeIndex(): Int {
        if (currentModeIndex in 0..10 && currentModeIndex > 3) return currentModeIndex
        return when {
            isControl -> 3
            isSymbol -> 2
            isShifted -> 1
            else -> currentModeIndex
        }
    }

    /**
     * グリッド配置を一切崩さず、現在のモードに合わせてキーの表示ラベルとアイコンのみを高速更新します。
     */
    protected fun updateUnifiedKeyLabels() {
        val modeIdx = resolveCurrentModeIndex()
        for (row in gridView.getRows()) {
            for (key in row) {
                if (key.isGap) continue
                val spec = key.tag as? KeySpec ?: continue
                val type = spec.getType(modeIdx)
                val code = mapKeyTypeToCode(type)
                val defaultIconRes = spec.getIcon(modeIdx)
                val iconRes = KeyIconResolver.getDrawableResId(code, currentEditorInfo, defaultResId = defaultIconRes)
                val isFunctional = code != KeyConfig.CODE_NONE
                key.label = if (iconRes != 0) "" else spec.getText(modeIdx)
                key.iconResId = iconRes
                key.backgroundType = if (isFunctional) KeyBackgroundType.ACTION else KeyBackgroundType.NORMAL
            }
        }
        gridView.invalidate()
    }

    private fun dispatchSpecAction(spec: KeySpec) {
        val modeIdx = resolveCurrentModeIndex()
        val text = spec.getText(modeIdx)
        val type = spec.getType(modeIdx)
        val code = mapKeyTypeToCode(type)
        val config = KeyConfig(label = text, weight = spec.weight, code = code)
        onKeyAction?.invoke(config)
    }

    private fun mapKeyTypeToCode(type: KeyType): Int = KeyConfigActionMapper.mapKeyTypeToCode(type)

    /**
     * Shift/Ctrl/Sym/Mode ボタンの選択（ハイライト）状態を最新の内部フラグと同期させます。
     */
    protected fun updateKeyStates() {
        val activeMode = resolveCurrentModeIndex()
        for (row in gridView.getRows()) {
            for (key in row) {
                if (key.isGap) continue
                val spec = key.tag as? KeySpec ?: continue
                val code = mapKeyTypeToCode(spec.getType(activeMode))
                key.isSelected = when {
                    code == KeyConfig.CODE_SHIFT -> isShifted
                    code == KeyConfig.CODE_CTRL -> isControl
                    code == KeyConfig.CODE_SYM -> isSymbol
                    code in KeyConfig.CODE_MODE_0..KeyConfig.CODE_MODE_10 -> {
                        val targetMode = code - KeyConfig.CODE_MODE_0
                        activeMode == targetMode
                    }
                    else -> false
                }
            }
        }
        gridView.invalidate()
    }

    /**
     * QWERTY 配列のソフトウェアキーボードを表示・管理するビューです。
     */
    class Qwerty @JvmOverloads constructor(
        context: Context,
        attrs: AttributeSet? = null
    ) : BaseLayoutKeyboardView(context, attrs, "custom_qwerty_layout")

    /**
     * Tablet 配列のソフトウェアキーボードを表示・管理するビューです。
     */
    class Tablet @JvmOverloads constructor(
        context: Context,
        attrs: AttributeSet? = null
    ) : BaseLayoutKeyboardView(context, attrs, "custom_tablet_layout")

    /**
     * 物理キーボード一体型（内蔵）端末向けの補助記号キー配列を表示・管理するビューです。
     */
    class Builtin @JvmOverloads constructor(
        context: Context,
        attrs: AttributeSet? = null
    ) : BaseLayoutKeyboardView(context, attrs, "custom_builtin_layout")
}
