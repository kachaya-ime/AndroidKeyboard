package io.github.kachaya.keyboard

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo

/**
 * ニコタッチ入力（12キー・2タッチ入力）のソフトウェアキーボードビューです。
 *
 * `templates/niko_layout.json` よりロードされた [unifiedLayout] に基づき、
 * 単一の [KeyGridCanvasView] 上に 1打目・2打目・数字専用モード等を高速描画します。
 */
class NikoKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : KeyboardView(context, attrs) {

    /** キー操作時の [InputEvent] 通知コールバック */
    var onAction: ((InputEvent) -> Unit)? = null

    /** 統合 KeySpec レイアウト定義 */
    var unifiedLayout: List<List<KeySpec>>? = null

    /** 現在のモードインデックス (0: 通常1打目面, 1..10: S1〜S10 2打目面) */
    var currentModeIndex: Int = 0
        private set(value) {
            if (field != value) {
                field = value
                rebuildLayout()
            }
        }

    /** 1打目に選択された行キーインデックス（互換性のための保持） */
    val pendingNikoRowKey: Int?
        get() = if (currentModeIndex in 1..10) currentModeIndex else null

    /** 現在の入力モード */
    var currentInputMode: InputMode = InputMode.HIRAGANA
        set(value) {
            if (field != value) {
                field = value
                currentModeIndex = 0
                rebuildLayout()
            }
        }

    /** 未確定入力が存在するかどうか */
    var currentHasInput: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                if (!value && currentModeIndex != 0) {
                    currentModeIndex = 0
                    rebuildLayout()
                }
            }
        }

    /** 現在の [InputMode] に適したアクティブモード Index */
    val activeModeIndex: Int
        get() = when (currentInputMode) {
            InputMode.NUMERIC -> 11
            else -> currentModeIndex
        }

    override var rowHeight: Int = 0
        set(value) {
            if (field != value) {
                field = value
                gridView.rowHeightPx = value
            }
        }

    private val gridView: KeyGridCanvasView
    private val repeatHandler = Handler(Looper.getMainLooper())
    private var repeatRunnable: Runnable? = null
    private var repeatPointerId: Int = -1
    private var currentEditorInfo: EditorInfo? = null

    init {
        orientation = VERTICAL
        gridView = KeyGridCanvasView(context).apply {
            onKeyDown = { key, pointerId -> handleKeyDown(key, pointerId) }
            onKeySlide = { _, _, pointerId ->
                if (pointerId == repeatPointerId) {
                    stopRepeat()
                }
            }
            onKeyUp = { key, initialKey, pointerId -> handleKeyUp(key, initialKey, pointerId) }
            onTouchCancel = { stopRepeat() }
        }
        addView(gridView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        readPrefs()
    }

    override fun readPrefs() {
        super.readPrefs()
        gridView.refreshPalette()
        if (rowHeight <= 0) {
            rowHeight = (resources.displayMetrics.density * 52).toInt()
        }
        gridView.rowHeightPx = rowHeight
        unifiedLayout = KeyboardLayoutManager.loadUnifiedLayout(context, "niko")
        rebuildLayout()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (gridView.getRows().isEmpty()) {
            rebuildLayout()
        }
    }

    override fun updateState(state: KeyboardState) {
        val changed = currentEditorInfo?.imeOptions != state.editorInfo?.imeOptions ||
                currentEditorInfo?.inputType != state.editorInfo?.inputType
        currentEditorInfo = state.editorInfo
        if (changed) {
            rebuildLayout()
        }
    }

    fun rebuildLayout() {
        val layout = unifiedLayout ?: return
        val modeIdx = activeModeIndex
        val isStage2 = modeIdx in 1..10
        val targetTypeForMode = when (modeIdx) {
            1 -> KeyType.TO_S1
            2 -> KeyType.TO_S2
            3 -> KeyType.TO_S3
            4 -> KeyType.TO_S4
            5 -> KeyType.TO_S5
            6 -> KeyType.TO_S6
            7 -> KeyType.TO_S7
            8 -> KeyType.TO_S8
            9 -> KeyType.TO_S9
            10 -> KeyType.TO_S10
            11 -> KeyType.TO_S11
            12 -> KeyType.TO_S12
            13 -> KeyType.TO_S13
            14 -> KeyType.TO_S14
            15 -> KeyType.TO_S15
            else -> null
        }

        val rows = layout.map { rowSpec ->
            rowSpec.map { spec ->
                val modeText = spec.getText(modeIdx)
                val modeType = spec.getType(modeIdx)
                if (modeType == KeyType.GAP) {
                    CanvasKey(weight = spec.weight, isGap = true)
                } else {
                    val isCurrentActiveRowKey = isStage2 && spec.getType(0) == targetTypeForMode
                    val isActionKey = !(modeType.isNikoKey || modeType == KeyType.NIKO_GUIDE_CHAR) &&
                            modeType != KeyType.CHARACTER
                    val bgType = when {
                        isCurrentActiveRowKey -> KeyBackgroundType.ACTIVE
                        isActionKey -> KeyBackgroundType.ACTION
                        else -> KeyBackgroundType.NORMAL
                    }
                    val displaySpec = spec.copy(
                        normalText = modeText,
                        normalType = modeType
                    )
                    val iconRes = KeyIconResolver.getDrawableResId(modeType, currentEditorInfo, spec.drawableResId)
                    val label: CharSequence = when {
                        iconRes != 0 -> ""
                        modeType == KeyType.NIKO_LANG -> KeyTextBuilder.buildInputModeKeyText(context, currentInputMode)
                        else -> modeText
                    }
                    val showSubText = modeType.isNikoKey && !isStage2
                    CanvasKey(
                        weight = spec.weight,
                        label = label,
                        subText = if (showSubText) spec.subText else "",
                        subText2 = if (showSubText) spec.subText2 else "",
                        iconResId = iconRes,
                        backgroundType = bgType,
                        showBorder = isStage2 && !isActionKey && !isCurrentActiveRowKey,
                        isNikoStyle = true,
                        repeatable = spec.repeatable,
                        tag = displaySpec
                    )
                }
            }
        }
        gridView.setRows(rows)
    }

    private fun handleKeyDown(key: CanvasKey, pointerId: Int) {
        val spec = key.tag as? KeySpec ?: return
        performKeyFeedback(gridView, spec.normalType)

        if (spec.repeatable) {
            stopRepeat()
            val runnable = object : Runnable {
                override fun run() {
                    dispatchKeyAction(spec.normalText, spec.normalType)
                    repeatHandler.postDelayed(this, 50)
                }
            }
            repeatRunnable = runnable
            repeatPointerId = pointerId
            dispatchKeyAction(spec.normalText, spec.normalType)
            repeatHandler.postDelayed(runnable, 500)
        }
    }

    private fun handleKeyUp(targetKey: CanvasKey?, initialKey: CanvasKey?, pointerId: Int) {
        val hadRepeat = repeatRunnable != null && pointerId == repeatPointerId
        if (pointerId == repeatPointerId) {
            stopRepeat()
        }
        val targetSpec = targetKey?.tag as? KeySpec ?: return
        val initialSpec = initialKey?.tag as? KeySpec
        if (!(targetKey === initialKey && initialSpec?.repeatable == true && hadRepeat)) {
            dispatchKeyAction(targetSpec.normalText, targetSpec.normalType)
        }
    }

    private fun stopRepeat() {
        repeatRunnable?.let {
            repeatHandler.removeCallbacks(it)
            repeatRunnable = null
        }
        repeatPointerId = -1
    }

    private fun dispatchKeyAction(modeText: String, modeType: KeyType) {
        // モード変更アクション (S0..S15) の判定
        val nextMode = when (modeType) {
            KeyType.TO_S0 -> 0
            KeyType.TO_S1 -> 1
            KeyType.TO_S2 -> 2
            KeyType.TO_S3 -> 3
            KeyType.TO_S4 -> 4
            KeyType.TO_S5 -> 5
            KeyType.TO_S6 -> 6
            KeyType.TO_S7 -> 7
            KeyType.TO_S8 -> 8
            KeyType.TO_S9 -> 9
            KeyType.TO_S10 -> 10
            KeyType.TO_S11 -> 11
            KeyType.TO_S12 -> 12
            KeyType.TO_S13 -> 13
            KeyType.TO_S14 -> 14
            KeyType.TO_S15 -> 15
            else -> null
        }

        if (nextMode != null) {
            currentModeIndex = nextMode
            return
        }

        when (modeType) {
            KeyType.NIKO_CANCEL -> {
                currentModeIndex = 0
            }

            KeyType.NIKO_BACKSPACE, KeyType.BACKSPACE -> {
                if (currentModeIndex != 0) {
                    currentModeIndex = 0
                } else {
                    onAction?.invoke(InputEvent.FunctionalKey(KeyEvent.KEYCODE_DEL))
                }
            }

            KeyType.DELETE -> onAction?.invoke(InputEvent.Command(InputEvent.CommandType.DELETE_FORWARD))
            KeyType.SPACE -> {
                currentModeIndex = 0
                onAction?.invoke(InputEvent.FunctionalKey(KeyEvent.KEYCODE_SPACE))
            }

            KeyType.ENTER -> {
                currentModeIndex = 0
                onAction?.invoke(InputEvent.FunctionalKey(KeyEvent.KEYCODE_ENTER))
            }

            KeyType.NIKO_LANG -> {
                currentModeIndex = 0
                currentInputMode = when (currentInputMode) {
                    InputMode.HIRAGANA -> InputMode.NUMERIC
                    InputMode.NUMERIC -> InputMode.ALPHANUMERIC
                    else -> InputMode.HIRAGANA
                }
                onAction?.invoke(InputEvent.Command(InputEvent.CommandType.NIKO_TOGGLE_LANG))
            }

            KeyType.LANG -> {
                onAction?.invoke(InputEvent.Command(InputEvent.CommandType.TOGGLE_EN_JP))
            }

            KeyType.NIKO_TOGGLE -> onAction?.invoke(InputEvent.Command(InputEvent.CommandType.NIKO_TOGGLE))
            KeyType.NIKO_INPUT_STAR -> onAction?.invoke(InputEvent.Text("*"))
            KeyType.NIKO_INPUT_POUND -> onAction?.invoke(InputEvent.Text("#"))
            KeyType.NIKO_SYMBOL_PALETTE -> {
                currentInputMode = if (currentInputMode == InputMode.SYMBOL) InputMode.HIRAGANA else InputMode.SYMBOL
                onAction?.invoke(InputEvent.Command(InputEvent.CommandType.TOGGLE_SYMBOL_PALETTE))
            }

            KeyType.EMOJI -> onAction?.invoke(InputEvent.Command(InputEvent.CommandType.TOGGLE_EMOJI_PICKER))
            KeyType.DPAD_LEFT -> onAction?.invoke(InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_LEFT))
            KeyType.DPAD_RIGHT -> onAction?.invoke(InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_RIGHT))
            KeyType.DPAD_UP -> onAction?.invoke(InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_UP))
            KeyType.DPAD_DOWN -> onAction?.invoke(InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_DOWN))
            KeyType.TAB -> onAction?.invoke(InputEvent.FunctionalKey(KeyEvent.KEYCODE_TAB))
            KeyType.ESC -> onAction?.invoke(InputEvent.FunctionalKey(KeyEvent.KEYCODE_ESCAPE))
            KeyType.KATAKANA -> onAction?.invoke(InputEvent.Command(InputEvent.CommandType.COMMIT_KATAKANA))
            KeyType.CHARACTER -> {
                if (modeText.isNotEmpty()) {
                    if (currentInputMode == InputMode.HIRAGANA) {
                        currentModeIndex = 0
                    }
                    onAction?.invoke(InputEvent.Text(modeText))
                }
            }
            else -> {
                if (modeText.isNotEmpty()) {
                    if (currentInputMode == InputMode.HIRAGANA) {
                        currentModeIndex = 0
                    }
                    onAction?.invoke(InputEvent.Text(modeText))
                }
            }
        }
    }
}
