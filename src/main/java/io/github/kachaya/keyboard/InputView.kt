package io.github.kachaya.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.util.AttributeSet
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.preference.PreferenceManager
import kotlin.math.max
import kotlin.math.min

/**
 * ソフトウェアキーボードと候補バーを統合管理する最上位の入力ビューコンテナです。
 *
 * 画面キーボード（QWERTY, Tablet, Niko, Stroke, Emoji, Symbol）の切り替え、
 * 候補バーおよび展開候補リストの制御、高さのスケーリング、修飾キー状態の同期を担当します。
 */
@SuppressLint("ViewConstructor")
open class InputView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    /** IME ホストとの連携リスナー */
    var listener: InputViewListener? = null
        set(value) {
            field = value
            readPrefs()
        }

    /** 外部からプラグイン可能なレイアウトプロバイダ検索関数 */
    var layoutProviderResolver: (String) -> KeyboardLayoutProvider? = { null }

    /** 外部からプラグイン可能なフローティング／ポップアップ候補ハンドラー */
    var candidatePopupHandler: CandidatePopupHandler? = null

    val keyboardLayout: LinearLayout
    val candidateBarController: CandidateBarController

    var currentKeyboardView: KeyboardView? = null
        protected set

    protected var hapticEnabled = false
    protected var showAnnotation = true

    protected var adjustedButtonHeight = 0
    protected var adjustedCandidateHeight = 0

    var keyboardType: String? = null
        protected set
    protected var activeLayoutProvider: KeyboardLayoutProvider? = null
    protected var strokeAlign = "right"
    protected var strokeWidthScale = 1.0f
    protected var tabletAlign = "right"
    protected var tabletWidthScale = 1.0f

    protected var isShifted = false
    protected var isShiftLocked = false
    protected var isControl = false
    protected var isSymbol = false
    protected var isSymbolLocked = false
    protected var modeText = ""
    protected var modeIconResId = 0

    val isExpanded: Boolean
        get() = candidateBarController.isExpanded
    val candidateButtons: List<View>
        get() = candidateBarController.candidateButtons

    protected var lastEditorInfo: EditorInfo? = null
    protected var layoutUpdatedAt: Long = 0
    protected var rowCount = 4

    /** 絵文字ピッカーが表示中かどうか。 */
    val isEmojiPickerShowing: Boolean
        get() = currentKeyboardView is EmojiKeyboardView

    init {
        orientation = VERTICAL
        val themedContext = KeyboardThemeManager.getThemedContext(context)
        val layout = LayoutInflater.from(themedContext).inflate(R.layout.kb_layout_input_view, this)
        keyboardLayout = layout.findViewById(R.id.keyboard_layout)
        candidateBarController = CandidateBarController(
            context = context,
            candidatesLayout = layout.findViewById(R.id.candidates_layout),
            candidateBarLayout = layout.findViewById(R.id.candidate_bar_layout),
            candidatesView = layout.findViewById(R.id.candidate_view),
            candidateExpandedScroll = layout.findViewById(R.id.candidate_expanded_scroll),
            candidateExpandedFlexbox = layout.findViewById(R.id.candidate_expanded_flexbox),
            btnExpandCandidates = layout.findViewById(R.id.btn_expand_candidates),
            onCandidatePicked = { index ->
                listener?.onCandidatePicked(index)
            },
            onExpansionChanged = {
                updateExpansionState()
            },
            isFloatingCandidateEnabled = { listener?.isFloatingCandidateEnabled() == true },
            keyboardTypeProvider = { keyboardType },
            statusLayout = layout.findViewById(R.id.status_layout),
            tvImeStatus = layout.findViewById(R.id.tv_ime_status),
            btnOpenSettings = layout.findViewById(R.id.btn_open_settings),
            onOpenSettingsClicked = {
                listener?.onInputEvent(InputEvent.Command(InputEvent.CommandType.LAUNCH_SETTINGS))
            }
        )
        hideCandidatesView()
        readPrefs()

        // システムナビゲーションバー（3ボタンナビ等）との重なりを防止するためのインセット処理
        ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, v.paddingTop, systemBars.right, systemBars.bottom)
            readPrefs()
            insets
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if ("none" == keyboardType) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(1, MeasureSpec.EXACTLY))
            return
        }
        val screenHeight = resources.displayMetrics.heightPixels
        val screenWidth = resources.displayMetrics.widthPixels
        val expectedKeyboardHeight = when (keyboardType) {
            "stroke" -> (min(screenWidth, screenHeight) * strokeWidthScale).toInt() / 2
            "emoji" -> adjustedButtonHeight * 5
            else -> adjustedButtonHeight * rowCount
        }
        val bar = candidateBarController.candidateBarLayout
        val candidateHeight = if (bar != null && bar.visibility != GONE) {
            bar.height.takeIf { it > 0 } ?: adjustedCandidateHeight
        } else {
            0
        }
        val maxHeight = max(screenHeight / 2, candidateHeight + expectedKeyboardHeight) + paddingBottom

        val heightMode = MeasureSpec.getMode(heightMeasureSpec)
        val requestedHeight = MeasureSpec.getSize(heightMeasureSpec)
        val (finalSize, finalMode) = when (heightMode) {
            MeasureSpec.EXACTLY, MeasureSpec.AT_MOST -> min(requestedHeight, maxHeight) to heightMode
            else -> maxHeight to MeasureSpec.AT_MOST
        }

        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(finalSize, finalMode))
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        readPrefs()
    }

    /**
     * 共有設定（SharedPreferences）から最新の設定を読み込み、内部状態を更新します。
     */
    open fun readPrefs() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)

        val haptic = prefs.getBoolean("haptic_feedback", true)
        showAnnotation = prefs.getBoolean("show_annotation", true)

        val config = context.resources.configuration
        val hasHardwareKeyboard = config.keyboard != Configuration.KEYBOARD_NOKEYS &&
                config.keyboard != Configuration.KEYBOARD_UNDEFINED &&
                config.hardKeyboardHidden != Configuration.HARDKEYBOARDHIDDEN_YES

        val isPhysical = listener?.hasHardwareKeyboardConnected() ?: hasHardwareKeyboard
        val showSymbolBar = prefs.getBoolean("physical_keyboard_show_symbol_bar", true)
        val type = if (isPhysical) {
            if (showSymbolBar) "symbols" else "none"
        } else {
            val prefType = prefs.getString("keyboard_type", "qwerty") ?: "qwerty"
            val normalizedType = if (prefType == "graffiti") "stroke" else prefType
            if ("symbols" == normalizedType && !showSymbolBar) {
                "none"
            } else {
                normalizedType
            }
        }

        val prevStrokeAlign = strokeAlign
        val prevTabletAlign = tabletAlign
        val prevStrokeWidthScale = strokeWidthScale
        val prevTabletWidthScale = tabletWidthScale

        val newStrokeWidthScale = prefs.getString("stroke_width_scale", "1.0")?.toFloatOrNull() ?: 1.0f
        val newTabletWidthScale = prefs.getString("tablet_width_scale", "1.0")?.toFloatOrNull() ?: 1.0f
        val heightScale = (prefs.getString("keyboard_height_scale_$type", null)
            ?: prefs.getString("keyboard_height_scale", "1.0"))?.toFloatOrNull() ?: 1.0f
        val candidateHeightScale = prefs.getString("candidate_height_scale", "1.0")?.toFloatOrNull() ?: 1.0f
        val updatedAt = prefs.getLong(KeyboardLayoutManager.PREF_LAYOUT_UPDATED, 0)

        val newStrokeAlign = prefs.getString("stroke_align", "right") ?: "right"
        val newTabletAlign = prefs.getString("tablet_align", "right") ?: "right"

        var changed = keyboardType == null ||
                type != keyboardType ||
                updatedAt != layoutUpdatedAt ||
                prevStrokeWidthScale != newStrokeWidthScale ||
                prevTabletWidthScale != newTabletWidthScale ||
                prevStrokeAlign != newStrokeAlign ||
                prevTabletAlign != newTabletAlign

        strokeAlign = newStrokeAlign
        tabletAlign = newTabletAlign
        strokeWidthScale = newStrokeWidthScale
        tabletWidthScale = newTabletWidthScale
        hapticEnabled = haptic
        keyboardType = type
        layoutUpdatedAt = updatedAt

        val screenHeight = resources.displayMetrics.heightPixels
        val density = resources.displayMetrics.density
        val defaultButtonHeight = (resources.getDimension(R.dimen.kb_button_height) * heightScale).toInt()

        rowCount = when (type) {
            "stroke", "none" -> 0
            "symbols", "symbol" -> 1
            "emoji" -> 5
            "niko" -> 4
            else -> {
                val layoutName = if ("tablet" == type) "tablet" else "qwerty"
                val layout = KeyboardLayoutManager.loadUnifiedLayout(context, layoutName)
                max(1, layout?.size ?: 5)
            }
        }

        val minButtonHeight = if (type == "stroke" || type == "none") {
            0
        } else {
            (32 * density).toInt()
        }

        val availableHeight = max(0, screenHeight - paddingBottom)
        val totalRows = when (type) {
            "stroke" -> 5
            "none" -> 1
            else -> rowCount + 1
        }
        val maxAllowedHeight = (availableHeight / 2) / totalRows
        val newAdjustedButtonHeight = defaultButtonHeight.coerceIn(minButtonHeight, max(minButtonHeight, maxAllowedHeight))

        val newAdjustedCandidateHeight = (resources.getDimension(R.dimen.kb_candidate_height) * candidateHeightScale).toInt()

        if (adjustedButtonHeight != newAdjustedButtonHeight ||
            adjustedCandidateHeight != newAdjustedCandidateHeight
        ) {
            adjustedButtonHeight = newAdjustedButtonHeight
            adjustedCandidateHeight = newAdjustedCandidateHeight
            changed = keyboardType != null
        }

        candidateBarController.hapticEnabled = haptic
        candidateBarController.showAnnotation = showAnnotation
        candidateBarController.adjustedCandidateHeight = adjustedCandidateHeight

        candidateBarController.btnExpandCandidates?.apply {
            if (adjustedCandidateHeight > 0) {
                minHeight = adjustedCandidateHeight
            }
        }
        if (adjustedCandidateHeight > 0) {
            candidateBarController.candidateBarLayout?.minimumHeight = adjustedCandidateHeight
        }

        currentKeyboardView?.let { kv ->
            kv.rowHeight = if (kv is EmojiKeyboardView && adjustedCandidateHeight > 0) {
                adjustedCandidateHeight
            } else {
                adjustedButtonHeight
            }
            kv.readPrefs()
        }

        if (candidateBarController.candidateButtons.isEmpty()) {
            hideCandidatesView()
        }

        val editorInfo = lastEditorInfo
        if (changed && editorInfo != null) {
            doStartInputView(editorInfo, true)
        }
    }

    /**
     * 指定されたレイアウト名に対応するプロバイダを解決します。
     */
    protected open fun resolveLayoutProvider(targetType: String): KeyboardLayoutProvider {
        return layoutProviderResolver(targetType) ?: KeyboardLayoutRegistry.getProvider(targetType)
    }

    /**
     * 入力ビューが表示される際の再初期化処理を行います。
     */
    open fun doStartInputView(editorInfo: EditorInfo, restarting: Boolean) {
        lastEditorInfo = editorInfo

        keyboardLayout.removeAllViews()
        currentKeyboardView = null

        var height = LayoutParams.WRAP_CONTENT

        val targetType = keyboardType ?: "qwerty"
        if ("none" == targetType) {
            setBackgroundColor(Color.TRANSPARENT)
            candidateBarController.candidateBarLayout?.visibility = GONE
            candidateBarController.candidateExpandedScroll?.visibility = GONE
            keyboardLayout.visibility = GONE
            height = 1
        } else {
            background = null
            candidateBarController.candidateExpandedScroll?.visibility = GONE
            keyboardLayout.visibility = VISIBLE

            val provider = resolveLayoutProvider(targetType)
            activeLayoutProvider = provider

            val calculatedRowHeight = when (targetType) {
                "emoji" -> adjustedCandidateHeight.takeIf { it > 0 } ?: adjustedButtonHeight
                else -> adjustedButtonHeight
            }

            height = when (targetType) {
                "stroke" -> {
                    val baseSize = min(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
                    (baseSize * strokeWidthScale).toInt() / 2
                }
                "emoji" -> adjustedButtonHeight * 5
                "symbol", "symbols" -> adjustedButtonHeight
                else -> LayoutParams.WRAP_CONTENT
            }

            val view = provider.createContainer(context, calculatedRowHeight) { event ->
                listener?.onInputEvent(event)
            }

            if (view is KeyboardView) {
                view.onKeyAction = ::onClickKey
                currentKeyboardView = view
            }
        }

        currentKeyboardView?.let { kv ->
            val lp = LayoutParams(LayoutParams.MATCH_PARENT, height)
            val isStroke = targetType == "stroke"
            if (kv is ThreePaneKeyboardView) {
                val align = when (strokeAlign.lowercase()) {
                    "left" -> KeyboardAlignment.LEFT
                    "right" -> KeyboardAlignment.RIGHT
                    else -> KeyboardAlignment.CENTER
                }
                kv.currentAlignment = align
                lp.width = LayoutParams.MATCH_PARENT
                lp.height = (min(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels) * strokeWidthScale).toInt() / 2
            } else if (isStroke) {
                val baseSize = min(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
                val targetWidth = (baseSize * strokeWidthScale).toInt()
                lp.width = targetWidth
                lp.height = targetWidth / 2
                lp.gravity = if ("left" == strokeAlign) Gravity.START else Gravity.END
            } else if (targetType == "tablet" || kv is BaseLayoutKeyboardView.Tablet) {
                val targetWidth = (resources.displayMetrics.widthPixels * tabletWidthScale).toInt()
                lp.width = if (tabletWidthScale >= 1.0f) LayoutParams.MATCH_PARENT else targetWidth
                lp.gravity = if ("left" == tabletAlign) Gravity.START else Gravity.END
            }
            keyboardLayout.addView(kv, lp)
        }
        updateKeys()
        if (!restarting) {
            hideCandidatesView()
        } else {
            listener?.requestUIUpdate()
        }
    }

    /**
     * 絵文字ピッカーを表示します。
     */
    fun showEmojiPicker() {
        keyboardLayout.removeAllViews()
        val ev = EmojiKeyboardView(context).apply {
            onKeyAction = ::onClickKey
            onClose = ::hideEmojiPicker
            rowHeight = adjustedCandidateHeight.takeIf { it > 0 } ?: adjustedButtonHeight
        }
        currentKeyboardView = ev
        keyboardLayout.addView(ev, LayoutParams(LayoutParams.MATCH_PARENT, adjustedButtonHeight * 5))
        keyboardLayout.visibility = VISIBLE
    }

    /**
     * 絵文字ピッカーを閉じ、通常のキーボードビューに戻します。
     */
    fun hideEmojiPicker() {
        lastEditorInfo?.let { doStartInputView(it, true) }
    }

    protected var currentModeIndex: Int = 0

    /**
     * キーボードのラベルを現在の状態に合わせて更新します。
     */
    fun updateKeys(modeText: String = this.modeText, modeIconResId: Int = this.modeIconResId) {
        this.modeText = modeText
        this.modeIconResId = modeIconResId
        val state = KeyboardState(
            shifted = isShifted,
            shiftLocked = isShiftLocked,
            control = isControl,
            symbol = isSymbol,
            symbolLocked = isSymbolLocked,
            modeText = this.modeText,
            modeIconResId = this.modeIconResId,
            modeIndex = currentModeIndex
        )
        currentKeyboardView?.updateState(state)
        activeLayoutProvider?.updateState(state)

        val displayText = if (this.modeText.isNotEmpty()) {
            this.modeText
        } else {
            when (currentModeIndex) {
                1 -> "A"
                2 -> "1"
                3 -> "Ctrl"
                else -> "あ"
            }
        }
        candidateBarController.updateStatusText(displayText)
    }

    protected open fun resetModifiers() {
        var changed = false
        if (!isShiftLocked && isShifted) {
            isShifted = false
            changed = true
        }
        if (!isSymbolLocked && isSymbol) {
            isSymbol = false
            changed = true
        }
        if (isControl) {
            isControl = false
            changed = true
        }
        if (currentModeIndex != 0) {
            currentModeIndex = 0
            changed = true
        }
        if (changed) {
            updateKeys()
        }
    }

    protected open fun onClickKey(config: KeyConfig) {
        if (config.code != KeyConfig.CODE_NONE) {
            when {
                config.code == KeyConfig.CODE_SHIFT -> {
                    when {
                        isShiftLocked -> {
                            isShiftLocked = false
                            isShifted = false
                        }
                        isShifted -> isShiftLocked = true
                        else -> isShifted = true
                    }
                    isControl = false
                    isSymbol = false
                    isSymbolLocked = false
                    currentModeIndex = if (isShifted) 1 else 0
                    updateKeys()
                    return
                }

                config.code == KeyConfig.CODE_CTRL -> {
                    isControl = !isControl
                    isShifted = isShiftLocked && !isControl
                    isSymbol = false
                    isSymbolLocked = false
                    currentModeIndex = if (isControl) 3 else 0
                    updateKeys()
                    return
                }

                config.code == KeyConfig.CODE_SYM -> {
                    when {
                        isSymbolLocked -> {
                            isSymbolLocked = false
                            isSymbol = false
                        }
                        isSymbol -> isSymbolLocked = true
                        else -> isSymbol = true
                    }
                    isShifted = isShiftLocked && !isSymbol
                    isControl = false
                    currentModeIndex = if (isSymbol) 2 else 0
                    updateKeys()
                    return
                }

                config.code == KeyConfig.CODE_ABC -> {
                    isSymbol = false
                    isSymbolLocked = false
                    isControl = false
                    isShifted = isShiftLocked
                    currentModeIndex = 0
                    updateKeys()
                    return
                }

                config.code in KeyConfig.CODE_MODE_0..KeyConfig.CODE_MODE_10 -> {
                    currentModeIndex = config.code - KeyConfig.CODE_MODE_0
                    isShifted = (currentModeIndex == 1)
                    isShiftLocked = false
                    isSymbol = (currentModeIndex == 2)
                    isSymbolLocked = false
                    isControl = (currentModeIndex == 3)
                    updateKeys()
                    return
                }
            }
        }

        val event = KeyConfigActionMapper.map(
            config = config,
            keyboardView = currentKeyboardView,
            isControl = isControl,
            isShifted = isShifted
        )
        if (event != null) {
            listener?.onInputEvent(event)
            resetModifiers()
        }
    }

    protected open fun updateExpansionState() {
        val screenHeight = resources.displayMetrics.heightPixels
        val screenWidth = resources.displayMetrics.widthPixels
        val expectedKeyboardHeight = if ("stroke" == keyboardType) {
            (min(screenWidth, screenHeight) * strokeWidthScale).toInt() / 2
        } else {
            adjustedButtonHeight * rowCount
        }

        if (candidateBarController.isExpanded) {
            keyboardLayout.visibility = GONE
        } else {
            keyboardLayout.visibility = if ("none" == keyboardType) GONE else VISIBLE
        }
        candidateBarController.updateExpansionUi(expectedKeyboardHeight)
        requestLayout()
    }

    fun setCandidates(candidates: List<String>?) = candidateBarController.setCandidates(candidates)

    fun setCandidateItems(candidates: List<CandidateItem>?) = candidateBarController.setCandidateItems(candidates)

    fun selectCandidate(index: Int) = candidateBarController.selectCandidate(index)

    fun showCandidatesView() {
        candidateBarController.showCandidatesView()
        updateExpansionState()
    }

    fun hideCandidatesView() {
        candidateBarController.clearCandidates()
        updateExpansionState()
    }

    fun hideFloatingCandidates() {
        candidatePopupHandler?.hideFloatingCandidates()
    }

    fun hideFullWidthCandidatePopup() {
        candidatePopupHandler?.hideFullWidthCandidatePopup()
    }

    /**
     * ストローク入力ヘルプ画面を表示します。
     */
    fun showStrokeHelp() {
        (currentKeyboardView as? StrokeKeyboardView)?.showHelp() ?: run {
            StrokeHelpPopup().show(context, this)
        }
    }

    /**
     * ストローク入力ヘルプ画面を閉じます。
     */
    fun hideStrokeHelp() {
        (currentKeyboardView as? StrokeKeyboardView)?.dismissHelp()
    }

    private val prefChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "keyboard_type" || key == "keyboard_theme" || key?.startsWith("keyboard_") == true || key?.contains("scale") == true) {
            readPrefs()
            val editorInfo = lastEditorInfo ?: EditorInfo()
            doStartInputView(editorInfo, true)
            requestLayout()
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        PreferenceManager.getDefaultSharedPreferences(context)
            .registerOnSharedPreferenceChangeListener(prefChangeListener)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        PreferenceManager.getDefaultSharedPreferences(context)
            .unregisterOnSharedPreferenceChangeListener(prefChangeListener)
        candidatePopupHandler?.hideFullWidthCandidatePopup()
    }

    fun updateCandidatePopupPosition() {
        candidatePopupHandler?.updateCandidatePopupPosition()
    }

    fun navigateCandidateFlexbox2D(dRow: Int, dCol: Int) {
        candidatePopupHandler?.navigateCandidateFlexbox2D(dRow, dCol)
    }

    fun showCandidateFlexboxPopup(header: String?, items: List<String>?, selectedIdx: Int) {
        candidatePopupHandler?.showCandidateFlexboxPopup(header, items, selectedIdx)
    }

    /**
     * 候補バーの展開/折りたたみをトグルします。
     */
    fun toggleCandidateExpand() {
        candidateBarController.toggleExpanded()
    }

    /**
     * 記号パレット表示をトグルします。
     */
    fun toggleSymbolPalette() {
        isSymbol = !isSymbol
        isSymbolLocked = false
        updateKeys()
    }
}
