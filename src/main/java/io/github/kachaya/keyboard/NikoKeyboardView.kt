package io.github.kachaya.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.LinearLayout

/**
 * ニコタッチ入力（12キー・2タッチ入力）のソフトウェアキーボードビューです。
 *
 * 1打目の行選択、2打目の段（文字）確定、ガイド文字表示の更新、
 * および数字・記号入力面への切り替えを管理します。
 */
class NikoKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : KeyboardView(context, attrs) {

    /** キー操作時の [InputEvent] 通知コールバック */
    var onAction: ((InputEvent) -> Unit)? = null

    /** 1打目に選択された行キーインデックス（0〜9）。未選択時は null */
    var pendingNikoRowKey: Int? = null
        private set

    /** 現在の入力モード */
    var currentInputMode: InputMode = InputMode.HIRAGANA
        set(value) {
            if (field != value) {
                field = value
                pendingNikoRowKey = null
                rebuildLayout()
            }
        }

    /** 未確定入力が存在するかどうか */
    var currentHasInput: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                if (!value && pendingNikoRowKey != null) {
                    pendingNikoRowKey = null
                    rebuildLayout()
                }
            }
        }

    override var rowHeight: Int = 0
        set(value) {
            if (field != value) {
                field = value
                rebuildLayout()
            }
        }

    private val repeatHandler = Handler(Looper.getMainLooper())
    private var repeatRunnable: Runnable? = null

    init {
        orientation = VERTICAL
        readPrefs()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (childCount == 0) {
            rebuildLayout()
        }
    }

    override fun updateState(state: KeyboardState) {
        // 修飾キー状態が必要な場合はここで更新
    }

    fun onNikoKeyClick(keyIdx: Int) {
        if (currentInputMode == InputMode.NUMERIC) {
            onAction?.invoke(InputEvent.Text(keyIdx.toString()))
            return
        }

        val pending = pendingNikoRowKey
        if (pending == null) {
            // 1打目選択
            pendingNikoRowKey = keyIdx
            rebuildLayout()
        } else {
            // 2打目確定
            val guideList = KeyboardLayoutNiko.getRowGuideChars(pending)
            val indexInList = if (keyIdx == 0) 9 else keyIdx - 1
            val resultChar = guideList?.getOrNull(indexInList) ?: ""
            pendingNikoRowKey = null
            rebuildLayout()

            if (resultChar.isNotEmpty()) {
                onAction?.invoke(InputEvent.Text(resultChar))
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun rebuildLayout() {
        removeAllViews()
        val calculatedHeight = if (rowHeight > 0) rowHeight else (resources.displayMetrics.density * 52).toInt()

        val layoutSpec = when (currentInputMode) {
            InputMode.NUMERIC -> KeyboardLayoutNiko.getNumericLayoutSpec(currentHasInput)
            InputMode.SYMBOL -> KeyboardLayoutNiko.getSymbolLayoutSpec(currentHasInput)
            else -> {
                val pending = pendingNikoRowKey
                if (pending != null) {
                    KeyboardLayoutNiko.getSecondStageLayoutSpec(pending, isHiragana = (currentInputMode == InputMode.HIRAGANA))
                } else {
                    KeyboardLayoutNiko.getLayoutSpec(currentHasInput, isHiragana = (currentInputMode == InputMode.HIRAGANA))
                }
            }
        }

        for (rowSpec in layoutSpec) {
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                isBaselineAligned = false
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, calculatedHeight)
            }
            for (keySpec in rowSpec) {
                val btn = NikoKeyButton(context, keySpec, calculatedHeight)

                btn.setOnTouchListener { v, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            performHapticFeedback(v)
                            v.isPressed = true

                            if (keySpec.repeatable) {
                                repeatRunnable?.let { repeatHandler.removeCallbacks(it) }
                                val runnable = object : Runnable {
                                    override fun run() {
                                        dispatchKeyAction(keySpec, btn)
                                        repeatHandler.postDelayed(this, 50)
                                    }
                                }
                                repeatRunnable = runnable
                                dispatchKeyAction(keySpec, btn)
                                repeatHandler.postDelayed(runnable, 500)
                            }
                            true
                        }

                        MotionEvent.ACTION_UP -> {
                            v.isPressed = false
                            val hadRepeat = repeatRunnable != null
                            repeatRunnable?.let {
                                repeatHandler.removeCallbacks(it)
                                repeatRunnable = null
                            }
                            if (!keySpec.repeatable || !hadRepeat) {
                                dispatchKeyAction(keySpec, btn)
                            }
                            true
                        }

                        MotionEvent.ACTION_CANCEL -> {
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

                row.addView(btn)
            }
            addView(row)
        }
    }

    private fun dispatchKeyAction(spec: KeySpec, btn: NikoKeyButton) {
        val type = spec.normalType
        if (type.isNikoKey) {
            type.nikoKeyIndex?.let { onNikoKeyClick(it) }
            return
        }

        when (type) {
            KeyType.NIKO_GUIDE_CHAR -> {
                val char = btn.text.toString()
                pendingNikoRowKey = null
                rebuildLayout()
                if (char.isNotEmpty()) {
                    onAction?.invoke(InputEvent.Text(char))
                }
            }

            KeyType.NIKO_CANCEL -> {
                pendingNikoRowKey = null
                rebuildLayout()
            }

            KeyType.NIKO_BACKSPACE -> {
                if (pendingNikoRowKey != null) {
                    pendingNikoRowKey = null
                    rebuildLayout()
                } else {
                    onAction?.invoke(InputEvent.FunctionalKey(KeyEvent.KEYCODE_DEL))
                }
            }

            KeyType.BACKSPACE -> onAction?.invoke(InputEvent.FunctionalKey(KeyEvent.KEYCODE_DEL))
            KeyType.DELETE -> onAction?.invoke(InputEvent.Command(InputEvent.CommandType.DELETE_FORWARD))
            KeyType.SPACE -> {
                pendingNikoRowKey = null
                if (currentInputMode != InputMode.HIRAGANA) rebuildLayout()
                onAction?.invoke(InputEvent.FunctionalKey(KeyEvent.KEYCODE_SPACE))
            }

            KeyType.ENTER -> {
                pendingNikoRowKey = null
                if (currentInputMode != InputMode.HIRAGANA) rebuildLayout()
                onAction?.invoke(InputEvent.FunctionalKey(KeyEvent.KEYCODE_ENTER))
            }

            KeyType.NIKO_LANG -> {
                pendingNikoRowKey = null
                currentInputMode = when (currentInputMode) {
                    InputMode.HIRAGANA -> InputMode.NUMERIC
                    InputMode.NUMERIC -> InputMode.ALPHANUMERIC
                    else -> InputMode.HIRAGANA
                }
                rebuildLayout()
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
                rebuildLayout()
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
                val t = btn.text.toString()
                if (t.isNotEmpty()) {
                    onAction?.invoke(InputEvent.Text(t))
                }
            }
            else -> {}
        }
    }
}
