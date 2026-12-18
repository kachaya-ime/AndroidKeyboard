package io.github.kachaya.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout

/**
 * 3ペイン（左ペイン・中央View・右ペイン）構成の画面キーボードビューです。
 *
 * 中央に手書き入力領域 (StrokeKeyboardView 等) を配置し、
 * 左右に操作用キーパネルを配置します。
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

    private var leftPanelLayout: LinearLayout? = null
    private var centerContainer: View? = null
    private var rightPanelLayout: LinearLayout? = null

    private var strokeKeyboardView: StrokeKeyboardView? = null
    private val buttons = mutableListOf<View>()

    private var currentKeyboardState: KeyboardState = KeyboardState()

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var repeatRunnable: Runnable? = null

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
        buttons.clear()
        strokeKeyboardView = null

        val spec = layoutSpec ?: return
        currentAlignment = spec.defaultAlignment

        // Left Panel
        val leftPanel = LinearLayout(context).apply {
            orientation = VERTICAL
        }
        buildPanelRows(leftPanel, spec.leftPanel.rows)
        leftPanelLayout = leftPanel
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
        val rightPanel = LinearLayout(context).apply {
            orientation = VERTICAL
        }
        buildPanelRows(rightPanel, spec.rightPanel.rows)
        rightPanelLayout = rightPanel
        addView(rightPanel, LayoutParams(0, LayoutParams.MATCH_PARENT, spec.rightPanel.defaultWeight))

        applyAlignment()
        updateKeyLabelsAndStates()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildPanelRows(panel: LinearLayout, rows: List<List<KeySpec>>) {
        val totalRows = rows.size
        if (totalRows == 0) return

        for (rowSpec in rows) {
            val rowLayout = LinearLayout(context).apply {
                orientation = HORIZONTAL
            }
            panel.addView(rowLayout, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1.0f))

            for (spec in rowSpec) {
                if (spec.normalType == KeyType.GAP) {
                    rowLayout.addView(View(context), LayoutParams(0, LayoutParams.MATCH_PARENT, spec.weight))
                    continue
                }

                val initialConfig = KeyConfig(
                    label = spec.normalText,
                    weight = spec.weight,
                    code = mapKeyTypeToCode(spec.normalType)
                )

                val button = KeyViewFactory.createKeyButton(context, initialConfig)
                button.tag = spec
                buttons.add(button)

                button.setOnTouchListener { v, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            performHapticFeedback(v)
                            v.isPressed = true

                            val currentSpec = v.tag as? KeySpec
                            if (currentSpec != null) {
                                val modeIdx = resolveCurrentModeIndex()
                                val type = currentSpec.getType(modeIdx)
                                val code = mapKeyTypeToCode(type)
                                val label = currentSpec.getText(modeIdx)
                                val config = KeyConfig(label = label, code = code, weight = currentSpec.weight)

                                if (currentSpec.repeatable) {
                                    repeatRunnable?.let { repeatHandler.removeCallbacks(it) }
                                    val runnable = object : Runnable {
                                        override fun run() {
                                            onKeyAction?.invoke(config)
                                            repeatHandler.postDelayed(this, 50)
                                        }
                                    }
                                    repeatRunnable = runnable
                                    onKeyAction?.invoke(config)
                                    repeatHandler.postDelayed(runnable, 500)
                                } else {
                                    onKeyAction?.invoke(config)
                                }
                            }
                            true
                        }

                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            v.isPressed = false
                            repeatRunnable?.let {
                                repeatHandler.removeCallbacks(it)
                                repeatRunnable = null
                            }
                            true
                        }

                        else -> false
                    }
                }

                rowLayout.addView(button, LayoutParams(0, LayoutParams.MATCH_PARENT, spec.weight))
            }
        }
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
        for (btn in buttons) {
            val spec = btn.tag as? KeySpec ?: continue
            val label = spec.getText(modeIdx)
            val type = spec.getType(modeIdx)
            val code = mapKeyTypeToCode(type)

            val config = KeyConfig(
                label = label,
                code = code,
                weight = spec.weight
            )

            KeyViewFactory.updateKeyButton(btn as? Button, config)
        }
    }

    fun applyAlignment() {
        val spec = layoutSpec ?: return
        val leftLp = leftPanelLayout?.layoutParams as? LayoutParams ?: return
        val centerLp = centerContainer?.layoutParams as? LayoutParams ?: return
        val rightLp = rightPanelLayout?.layoutParams as? LayoutParams ?: return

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
