package io.github.kachaya.keyboard

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.View

/**
 * 3ペイン（左ペイン・中央View・右ペイン）構成の画面キーボードビューです。
 *
 * 中央に手書き入力領域 (StrokeKeyboardView 等) を配置し、
 * 左右に単一 Canvas 描画の操作用キーパネル ([KeyGridCanvasView]) を配置します。
 * 配置設定 (LEFT / CENTER / RIGHT) に対応し、片手モード（左右寄せ）を実現します。
 */
class ThreePaneKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : KeyboardView(context, attrs) {

    var layoutSpec: ThreePaneLayoutSpec? = null
        set(value) {
            field = value
            rebuildLayout()
        }

    var currentAlignment: KeyboardAlignment = KeyboardAlignment.CENTER
        set(value) {
            field = value
            applyAlignment()
        }

    private var leftPanelView: KeyGridCanvasView? = null
    private var centerContainer: View? = null
    private var rightPanelView: KeyGridCanvasView? = null

    private var strokeKeyboardView: StrokeKeyboardView? = null
    private var currentKeyboardState: KeyboardState = KeyboardState()

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var repeatRunnable: Runnable? = null
    private var repeatPointerId: Int = -1

    private var isShifted = false
    private var isShiftLocked = false
    private var isControl = false
    private var isSymbol = false

    init {
        orientation = HORIZONTAL
        readPrefs()
    }

    override fun readPrefs() {
        super.readPrefs()
        leftPanelView?.refreshPalette()
        rightPanelView?.refreshPalette()
        strokeKeyboardView?.readPrefs()
    }

    override fun updateState(state: KeyboardState) {
        currentKeyboardState = state
        isShifted = state.shifted
        isShiftLocked = state.shiftLocked
        isControl = state.control
        isSymbol = state.symbol || state.symbolLocked

        strokeKeyboardView?.updateState(state)
        updateKeyLabelsAndStates()
    }

    private fun rebuildLayout() {
        removeAllViews()
        leftPanelView = null
        rightPanelView = null
        strokeKeyboardView = null

        val spec = layoutSpec ?: return
        currentAlignment = spec.defaultAlignment

        // Left Panel
        val leftPanel = createPanelView(spec.leftPanel.rows)
        leftPanelView = leftPanel
        addView(leftPanel, LayoutParams(0, LayoutParams.MATCH_PARENT, spec.leftPanel.defaultWeight))

        // Center View
        val centerView: View = if (spec.centerView.type == "STROKE_VIEW") {
            val strokeView = StrokeKeyboardView(context).apply {
                this.onKeyAction = { keyConfig ->
                    this@ThreePaneKeyboardView.onKeyAction?.invoke(keyConfig)
                }
            }
            strokeKeyboardView = strokeView
            strokeView
        } else {
            View(context)
        }
        centerContainer = centerView
        addView(centerView, LayoutParams(0, LayoutParams.MATCH_PARENT, spec.centerView.defaultWeight))

        // Right Panel
        val rightPanel = createPanelView(spec.rightPanel.rows)
        rightPanelView = rightPanel
        addView(rightPanel, LayoutParams(0, LayoutParams.MATCH_PARENT, spec.rightPanel.defaultWeight))

        applyAlignment()
        updateKeyLabelsAndStates()
    }

    private fun createPanelView(rows: List<List<KeySpec>>): KeyGridCanvasView {
        val modeIdx = resolveCurrentModeIndex()
        val canvasRows = rows.map { rowSpec ->
            rowSpec.map { spec ->
                if (spec.normalType == KeyType.GAP) {
                    CanvasKey(weight = spec.weight, isGap = true)
                } else {
                    val type = spec.getType(modeIdx)
                    val code = mapKeyTypeToCode(type)
                    val iconRes = KeyIconResolver.getDrawableResId(code, currentKeyboardState.editorInfo)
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

        return KeyGridCanvasView(context).apply {
            setRows(canvasRows)
            onKeyDown = { key, pointerId -> handleKeyDown(this, key, pointerId) }
            onKeySlide = { _, _, pointerId ->
                if (pointerId == repeatPointerId) {
                    stopRepeat()
                }
            }
            onKeyUp = { key, initialKey, pointerId -> handleKeyUp(key, initialKey, pointerId) }
            onTouchCancel = { stopRepeat() }
        }
    }

    private fun handleKeyDown(panel: KeyGridCanvasView, key: CanvasKey, pointerId: Int) {
        val spec = key.tag as? KeySpec ?: return
        performKeyFeedback(panel, spec.normalType, mapKeyTypeToCode(spec.normalType))

        if (spec.repeatable) {
            stopRepeat()
            val config = buildKeyConfig(spec)
            val runnable = object : Runnable {
                override fun run() {
                    onKeyAction?.invoke(config)
                    repeatHandler.postDelayed(this, 50)
                }
            }
            repeatRunnable = runnable
            repeatPointerId = pointerId
            onKeyAction?.invoke(config)
            repeatHandler.postDelayed(runnable, 500)
        }
    }

    private fun handleKeyUp(targetKey: CanvasKey?, initialKey: CanvasKey?, pointerId: Int) {
        if (pointerId == repeatPointerId) {
            stopRepeat()
        }
        val targetSpec = targetKey?.tag as? KeySpec ?: return
        val initialSpec = initialKey?.tag as? KeySpec
        if (!(targetKey === initialKey && initialSpec?.repeatable == true)) {
            onKeyAction?.invoke(buildKeyConfig(targetSpec))
        }
    }

    private fun stopRepeat() {
        repeatRunnable?.let {
            repeatHandler.removeCallbacks(it)
            repeatRunnable = null
        }
        repeatPointerId = -1
    }

    private fun buildKeyConfig(spec: KeySpec): KeyConfig {
        val modeIdx = resolveCurrentModeIndex()
        val type = spec.getType(modeIdx)
        val code = mapKeyTypeToCode(type)
        val label = spec.getText(modeIdx)
        return KeyConfig(label = label, code = code, weight = spec.weight)
    }

    private fun resolveCurrentModeIndex(): Int {
        return when {
            isShifted || isShiftLocked -> 1
            isSymbol -> 2
            isControl -> 3
            else -> 0
        }
    }

    private fun mapKeyTypeToCode(type: KeyType): Int {
        return when (type) {
            KeyType.BACKSPACE -> KeyConfig.CODE_BACKSPACE
            KeyType.ENTER -> KeyConfig.CODE_ENTER
            KeyType.SPACE -> KeyConfig.CODE_SPACE
            KeyType.SHIFT -> KeyConfig.CODE_SHIFT
            KeyType.SYMBOL -> KeyConfig.CODE_SYM
            KeyType.NORMAL -> KeyConfig.CODE_ABC
            KeyType.CTRL -> KeyConfig.CODE_CTRL
            KeyType.ESC -> KeyConfig.CODE_ESC
            KeyType.TAB -> KeyConfig.CODE_TAB
            KeyType.DPAD_LEFT -> KeyConfig.CODE_LEFT
            KeyType.DPAD_RIGHT -> KeyConfig.CODE_RIGHT
            KeyType.DPAD_UP -> KeyConfig.CODE_UP
            KeyType.DPAD_DOWN -> KeyConfig.CODE_DOWN
            KeyType.GAP -> KeyConfig.CODE_GAP
            else -> KeyConfig.CODE_NONE
        }
    }

    private fun updateKeyLabelsAndStates() {
        val modeIdx = resolveCurrentModeIndex()
        listOfNotNull(leftPanelView, rightPanelView).forEach { panel ->
            for (row in panel.getRows()) {
                for (key in row) {
                    if (key.isGap) continue
                    val spec = key.tag as? KeySpec ?: continue
                    val type = spec.getType(modeIdx)
                    val code = mapKeyTypeToCode(type)
                    val iconRes = KeyIconResolver.getDrawableResId(code, currentKeyboardState.editorInfo)
                    val isFunctional = code != KeyConfig.CODE_NONE
                    key.label = if (iconRes != 0) "" else spec.getText(modeIdx)
                    key.iconResId = iconRes
                    key.backgroundType = if (isFunctional) KeyBackgroundType.ACTION else KeyBackgroundType.NORMAL
                    key.isSelected = when (code) {
                        KeyConfig.CODE_SHIFT -> isShifted || isShiftLocked
                        KeyConfig.CODE_CTRL -> isControl
                        KeyConfig.CODE_SYM -> isSymbol
                        else -> false
                    }
                }
            }
            panel.invalidate()
        }
    }

    fun applyAlignment() {
        val spec = layoutSpec ?: return
        val leftLp = leftPanelView?.layoutParams as? LayoutParams ?: return
        val centerLp = centerContainer?.layoutParams as? LayoutParams ?: return
        val rightLp = rightPanelView?.layoutParams as? LayoutParams ?: return

        val leftBaseWeight = spec.leftPanel.defaultWeight
        val centerBaseWeight = spec.centerView.defaultWeight
        val rightBaseWeight = spec.rightPanel.defaultWeight

        when (currentAlignment) {
            KeyboardAlignment.LEFT -> {
                leftLp.weight = leftBaseWeight
                centerLp.weight = centerBaseWeight
                rightLp.weight = rightBaseWeight * 2.0f
            }
            KeyboardAlignment.RIGHT -> {
                leftLp.weight = leftBaseWeight * 2.0f
                centerLp.weight = centerBaseWeight
                rightLp.weight = rightBaseWeight
            }
            KeyboardAlignment.CENTER -> {
                leftLp.weight = leftBaseWeight
                centerLp.weight = centerBaseWeight
                rightLp.weight = rightBaseWeight
            }
        }
        requestLayout()
    }
}
