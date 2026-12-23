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
    protected var soundEnabled = true
    protected var showAnnotation = true
    var tooltipPosition: String = "top"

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
    var isSymbol = false
        protected set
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

    protected val floatingCandidateOverlayDelegate = lazy {
        FloatingCandidateOverlay(
            context = context,
            dpToPx = { dp -> (dp * resources.displayMetrics.density).toInt() },
            getThemeColors = { CandidateColors.from(context) },
            getAnchorView = { this },
            getInputView = { this },
            isHardKeyboardConnected = { listener?.hasHardwareKeyboardConnected() == true },
            isShowFloatingWindowEnabled = { listener?.isFloatingCandidateEnabled() == true },
            isShowFloatingWindowOnSoftKeyboardEnabled = { listener?.isFloatingCandidateEnabled() == true }
        )
    }

    /** フローティング変換候補表示用オーバーレイ */
    val floatingCandidateOverlay: FloatingCandidateOverlay
        get() = floatingCandidateOverlayDelegate.value

    protected val floatingTooltipOverlayDelegate = lazy {
        FloatingTooltipOverlay(
            context = context,
            getThemeColors = { CandidateColors.from(context) },
            getAnchorView = { this },
            getInputView = { this }
        )
    }

    /** ツールチップ表示制御用オーバーレイ */
    val floatingTooltipOverlay: FloatingTooltipOverlay
        get() = floatingTooltipOverlayDelegate.value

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

        val keys = KeyboardPrefKeys.current
        val haptic = prefs.getBoolean(keys.hapticFeedback, true)
        val sound = prefs.getBoolean(keys.soundFeedback, true)
        showAnnotation = prefs.getBoolean(keys.showAnnotation, true)
        tooltipPosition = prefs.getString(keys.tooltipPosition, "top") ?: "top"

        val config = context.resources.configuration
        val hasHardwareKeyboard = config.keyboard != Configuration.KEYBOARD_NOKEYS &&
                config.keyboard != Configuration.KEYBOARD_UNDEFINED &&
                config.hardKeyboardHidden != Configuration.HARDKEYBOARDHIDDEN_YES

        val isPhysical = listener?.hasHardwareKeyboardConnected() ?: hasHardwareKeyboard
        val type = if (isPhysical) {
            prefs.getString(keys.physicalKeyboardType, "none") ?: "none"
        } else {
            prefs.getString(keys.keyboardType, "qwerty") ?: "qwerty"
        }

        val prevStrokeAlign = strokeAlign
        val prevTabletAlign = tabletAlign
        val prevStrokeWidthScale = strokeWidthScale
        val prevTabletWidthScale = tabletWidthScale

        val newStrokeWidthScale = prefs.getString(keys.strokeWidthScale, "1.0")?.toFloatOrNull() ?: 1.0f
        val newTabletWidthScale = prefs.getString(keys.tabletWidthScale, "1.0")?.toFloatOrNull() ?: 1.0f
        val heightScale = (prefs.getString("${keys.keyboardHeightScale}_$type", null)
            ?: prefs.getString(keys.keyboardHeightScale, "1.0"))?.toFloatOrNull() ?: 1.0f
        val candidateHeightScale = prefs.getString(keys.candidateHeightScale, "1.0")?.toFloatOrNull() ?: 1.0f
        val updatedAt = prefs.getLong(KeyboardLayoutManager.PREF_LAYOUT_UPDATED, 0)

        val newStrokeAlign = prefs.getString(keys.strokeAlign, "right") ?: "right"
        val newTabletAlign = prefs.getString(keys.tabletAlign, "right") ?: "right"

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
        soundEnabled = sound
        keyboardType = type
        layoutUpdatedAt = updatedAt

        val screenHeight = resources.displayMetrics.heightPixels
        val density = resources.displayMetrics.density
        val defaultButtonHeight = (resources.getDimension(R.dimen.kb_button_height) * heightScale).toInt()

        rowCount = when (type) {
            "stroke", "none" -> 0
            "builtin" -> 1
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
        candidateBarController.soundEnabled = sound
        candidateBarController.showAnnotation = showAnnotation
        candidateBarController.adjustedCandidateHeight = adjustedCandidateHeight

        candidateBarController.btnExpandCandidates?.apply {
            if (adjustedCandidateHeight > 0) {
                minHeight = adjustedCandidateHeight
            }
        }
        candidateBarController.btnOpenSettings?.apply {
            if (adjustedCandidateHeight > 0) {
                minHeight = adjustedCandidateHeight
            }
        }
        candidateBarController.refreshToolbarButtonIcons()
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
            background = null
            candidateBarController.candidateBarLayout?.visibility = VISIBLE
            candidateBarController.candidateExpandedScroll?.visibility = GONE
            keyboardLayout.visibility = GONE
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
                "builtin" -> adjustedButtonHeight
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
        updateClauseOperationBarState()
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
            modeIndex = currentModeIndex,
            editorInfo = lastEditorInfo
        )
        currentKeyboardView?.updateState(state)
        activeLayoutProvider?.updateState(state)

        val displayText = if (this.modeText.isNotEmpty()) {
            this.modeText
        } else {
            when (currentModeIndex) {
                1 -> "A"
                2 -> "1"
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
        val targetMode = when {
            isShiftLocked -> 1
            isSymbolLocked -> 2
            else -> 0
        }
        if (currentModeIndex != targetMode) {
            currentModeIndex = targetMode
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
        val expectedKeyboardHeight = when (keyboardType) {
            "stroke" -> (min(screenWidth, screenHeight) * strokeWidthScale).toInt() / 2
            "none" -> (adjustedCandidateHeight.takeIf { it > 0 }
                ?: resources.getDimension(R.dimen.kb_candidate_height).toInt()) * 4
            else -> adjustedButtonHeight * rowCount
        }

        if (candidateBarController.isExpanded) {
            keyboardLayout.visibility = GONE
        } else {
            keyboardLayout.visibility = if ("none" == keyboardType) GONE else VISIBLE
        }
        candidateBarController.updateExpansionUi(expectedKeyboardHeight)
        requestLayout()
    }

    /** 現在候補選択中かどうか */
    var isSelectingCandidate: Boolean = false
        protected set

    /**
     * 候補選択状態（選択中/非選択中）を明示的に更新し、記号バー等の表示モードを切り替えます。
     */
    fun setCandidateSelectionState(isSelecting: Boolean) {
        if (isSelectingCandidate != isSelecting) {
            isSelectingCandidate = isSelecting
            updateClauseOperationBarState()
        }
    }

    protected fun updateClauseOperationBarState() {
        val symbolKv = currentKeyboardView as? SymbolKeyboardView
        symbolKv?.setClauseOperationMode(isSelectingCandidate)
    }

    fun setCandidates(candidates: List<String>?) {
        candidateBarController.setCandidates(candidates)
        updateFloatingCandidates(candidateBarController.currentCandidates)
        if (candidates.isNullOrEmpty()) {
            setCandidateSelectionState(false)
        }
    }

    fun setCandidateItems(candidates: List<CandidateItem>?) {
        candidateBarController.setCandidateItems(candidates)
        updateFloatingCandidates(candidates)
        if (candidates.isNullOrEmpty()) {
            setCandidateSelectionState(false)
        }
    }

    fun selectCandidate(index: Int) {
        candidateBarController.selectCandidate(index)
        floatingCandidateOverlay.scrollToSelectedCandidate(index)
        setCandidateSelectionState(index >= 0)
    }

    fun showCandidatesView() {
        candidateBarController.showCandidatesView()
        updateExpansionState()
    }

    fun hideCandidatesView() {
        candidateBarController.clearCandidates()
        setCandidateSelectionState(false)
        updateExpansionState()
        if (floatingCandidateOverlayDelegate.isInitialized()) {
            floatingCandidateOverlay.dismiss()
        }
    }

    fun hideFloatingCandidates() {
        candidatePopupHandler?.hideFloatingCandidates()
        if (floatingCandidateOverlayDelegate.isInitialized()) {
            floatingCandidateOverlay.dismiss()
        }
    }

    fun hideFullWidthCandidatePopup() {
        candidatePopupHandler?.hideFullWidthCandidatePopup()
    }

    /**
     * フローティング変換候補オーバーレイを最新の候補リストおよびカーソル位置で更新します。
     */
    fun updateFloatingCandidates(candidates: List<CandidateItem>?) {
        val isPhysical = listener?.hasHardwareKeyboardConnected() ?: false
        val isFloatingEnabled = listener?.isFloatingCandidateEnabled() ?: isPhysical

        if (isFloatingEnabled && candidates != null && candidates.isNotEmpty()) {
            val flowLayout = floatingCandidateOverlay.getOrCreateCandidateFlowLayout()
            CandidateRenderer.render(
                container = flowLayout,
                candidates = candidates,
                selectedIndex = candidateBarController.selectedIndex,
                colors = CandidateColors.from(context),
                isSingleRowBar = false,
                dpToPx = { dp -> (dp * resources.displayMetrics.density).toInt() },
                showAnnotation = showAnnotation,
                onItemClick = { index, _ ->
                    listener?.onCandidatePicked(index)
                    if (floatingCandidateOverlayDelegate.isInitialized()) {
                        floatingCandidateOverlay.dismiss()
                    }
                }
            )
            val cX = if (!cursorX.isNaN()) cursorX else (listener?.cursorX ?: Float.NaN)
            val cBottom = if (!cursorYBottom.isNaN()) cursorYBottom else (listener?.cursorBottom ?: Float.NaN)
            val cTop = if (!cursorYTop.isNaN()) cursorYTop else (listener?.cursorTop ?: Float.NaN)
            val valid = isCursorAnchorValid || (listener?.isCursorAnchorValid == true)

            floatingCandidateOverlay.updateOverlay(
                selectedIndex = candidateBarController.selectedIndex,
                isCursorAnchorValid = valid,
                cursorX = cX,
                cursorYBottom = cBottom,
                cursorYTop = cTop
            )
        } else {
            if (floatingCandidateOverlayDelegate.isInitialized()) {
                floatingCandidateOverlay.dismiss()
            }
        }
    }

    /** 最新のカーソル／カレット座標情報 */
    var isCursorAnchorValid: Boolean = false
        protected set
    var cursorX: Float = Float.NaN
        protected set
    var cursorYBottom: Float = Float.NaN
        protected set
    var cursorYTop: Float = Float.NaN
        protected set

    /**
     * IME サービス（InputMethodService 等）から通知された最新のカーソル位置情報を更新します。
     *
     * @param isValid カーソル位置情報が有効かどうか
     * @param x カーソルの画面上の X 座標
     * @param yBottom カーソルの画面上の Y 座標下端
     * @param yTop カーソルの画面上の Y 座標上端
     */
    fun updateCursorPosition(
        isValid: Boolean,
        x: Float = Float.NaN,
        yBottom: Float = Float.NaN,
        yTop: Float = Float.NaN
    ) {
        isCursorAnchorValid = isValid
        cursorX = x
        cursorYBottom = yBottom
        cursorYTop = yTop
    }

    /**
     * Android の [android.view.inputmethod.CursorAnchorInfo] から画面上の座標を自動計算して更新するヘルパーメソッドです。
     * [android.view.inputmethod.InputMethodService.onUpdateCursorAnchorInfo] 内で直接呼び出せます。
     */
    fun updateCursorAnchorInfo(info: android.view.inputmethod.CursorAnchorInfo?) {
        if (info == null) {
            updateCursorPosition(false)
            return
        }
        val matrix = info.matrix
        var horizontal = info.insertionMarkerHorizontal
        var top = info.insertionMarkerTop
        var bottom = info.insertionMarkerBottom

        val composingStart = info.composingTextStart
        if (composingStart >= 0) {
            val bounds = info.getCharacterBounds(composingStart)
            if (bounds != null) {
                if (horizontal.isNaN()) horizontal = bounds.left
                if (top.isNaN()) top = bounds.top
                if (bottom.isNaN()) bottom = bounds.bottom
            }
        }

        if (!horizontal.isNaN() && !bottom.isNaN()) {
            val ptsBottom = floatArrayOf(horizontal, bottom)
            val ptsTop = floatArrayOf(horizontal, if (!top.isNaN()) top else bottom)
            matrix.mapPoints(ptsBottom)
            matrix.mapPoints(ptsTop)

            updateCursorPosition(
                isValid = true,
                x = ptsBottom[0],
                yBottom = ptsBottom[1],
                yTop = ptsTop[1]
            )
        } else {
            updateCursorPosition(false)
        }
    }

    /**
     * カーソル位置または InputView 上部に任意のツールチップメッセージを一時表示します。
     *
     * IME サービス側から表示したいメッセージ（例: "かな", "英数", "Shift Lock" など）を指定します。
     * 描画・位置合わせ・オートディスミス管理は [FloatingTooltipOverlay] が担当します。
     *
     * @param message 表示するテキスト
     * @param autoDismissDelayMs 自動消去までの時間（ミリ秒、デフォルト: 1000ms）
     */
    fun showTooltip(
        message: String,
        autoDismissDelayMs: Long = 1000L,
        tooltipPosition: String = this.tooltipPosition
    ) {
        val valid = isCursorAnchorValid || (listener?.isCursorAnchorValid == true)
        val cX = if (!cursorX.isNaN()) cursorX else (listener?.cursorX ?: Float.NaN)
        val cBottom = if (!cursorYBottom.isNaN()) cursorYBottom else (listener?.cursorBottom ?: Float.NaN)
        val cTop = if (!cursorYTop.isNaN()) cursorYTop else (listener?.cursorTop ?: Float.NaN)

        floatingTooltipOverlay.showTooltip(
            message = message,
            isCursorAnchorValid = valid,
            cursorX = cX,
            cursorYBottom = cBottom,
            cursorYTop = cTop,
            autoDismissDelayMs = autoDismissDelayMs,
            tooltipPosition = tooltipPosition
        )
    }

    /**
     * 表示中のツールチップを消去します。
     */
    fun dismissTooltip() {
        if (floatingTooltipOverlayDelegate.isInitialized()) {
            floatingTooltipOverlay.dismiss()
        }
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
        val keys = KeyboardPrefKeys.current
        if (key == keys.keyboardType ||
            key == keys.physicalKeyboardType ||
            key == keys.keyboardTheme ||
            key?.startsWith("keyboard_") == true ||
            key?.contains("scale") == true
        ) {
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
        if (floatingCandidateOverlayDelegate.isInitialized()) {
            floatingCandidateOverlay.dismiss()
        }
        dismissTooltip()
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
     * 展開中の候補一覧を折りたたみます。
     */
    fun collapseCandidates() {
        candidateBarController.collapse()
    }

    /**
     * 候補バー（および展開候補）の選択インデックスを更新します。
     */
    fun setSelectedCandidateIndex(index: Int) {
        selectCandidate(index)
    }

    /**
     * 絵文字ピッカー表示中の選択位置を移動します。
     */
    fun navigateEmoji(dRow: Int, dCol: Int) {
        (currentKeyboardView as? EmojiKeyboardView)?.navigateSelection(dRow, dCol)
    }

    /**
     * 絵文字ピッカー表示中のカテゴリを前後に切り替えます。
     */
    fun navigateEmojiCategory(delta: Int) {
        (currentKeyboardView as? EmojiKeyboardView)?.navigateCategory(delta)
    }

    /**
     * 絵文字ピッカーで現在選択中の絵文字を確定します。
     */
    fun commitSelectedEmoji(): Boolean {
        return (currentKeyboardView as? EmojiKeyboardView)?.commitSelectedEmoji() == true
    }

    /**
     * 絵文字ピッカーを閉じます。
     */
    fun closeEmojiPicker() {
        (currentKeyboardView as? EmojiKeyboardView)?.onClose?.invoke()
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
