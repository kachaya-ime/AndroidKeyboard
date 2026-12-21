package io.github.kachaya.keyboard

import android.content.Context
import android.view.View
import android.view.View.GONE
import android.view.View.VISIBLE
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.google.android.flexbox.FlexboxLayout
import kotlin.math.max

/**
 * ソフトウェアキーボード上部の変換候補バー（1行水平スクロール）および
 * 展開時の複数行 Flexbox チップ一覧の表示と操作を管理するコントローラー。
 *
 * 描画およびスタイリングには [CandidateRenderer] を使用します。
 */
class CandidateBarController(
    private val context: Context,
    val candidatesLayout: LinearLayout?,
    val candidateBarLayout: View?,
    val candidatesView: HorizontalScrollView?,
    val candidateExpandedScroll: ScrollView?,
    val candidateExpandedFlexbox: FlexboxLayout?,
    val btnExpandCandidates: Button?,
    private val onCandidatePicked: (Int) -> Unit,
    private val onExpansionChanged: () -> Unit,
    private val isFloatingCandidateEnabled: () -> Boolean = { false },
    private val keyboardTypeProvider: () -> String? = { null },
    val statusLayout: View? = null,
    val tvImeStatus: android.widget.TextView? = null,
    val btnOpenSettings: Button? = null,
    private val onOpenSettingsClicked: (() -> Unit)? = null
) {
    /** 複数行候補一覧が展開されているかどうか。 */
    var isExpanded: Boolean = false
        private set

    var currentCandidates: List<CandidateItem> = emptyList()
        private set

    /** 現在表示されている候補数。 */
    val candidateCount: Int
        get() = currentCandidates.size

    val hasCandidates: Boolean
        get() = currentCandidates.isNotEmpty()

    /** 互換性のための View リスト。 */
    val candidateButtons: List<View>
        get() = (0 until (candidatesLayout?.childCount ?: 0)).mapNotNull { candidatesLayout?.getChildAt(it) }

    var selectedIndex: Int = -1
        private set

    val keyFeedbackHelper by lazy { KeyFeedbackHelper(context) }

    var hapticEnabled: Boolean
        get() = keyFeedbackHelper.isHapticEnabled
        set(value) {
            keyFeedbackHelper.isHapticEnabled = value
        }

    var soundEnabled: Boolean
        get() = keyFeedbackHelper.isSoundEnabled
        set(value) {
            keyFeedbackHelper.isSoundEnabled = value
        }

    var showAnnotation: Boolean = true

    var adjustedCandidateHeight: Int = 0

    init {
        btnExpandCandidates?.setOnClickListener { v ->
            keyFeedbackHelper.performFeedback(v, KeyFeedbackHelper.FeedbackType.STANDARD)
            toggleExpanded()
        }
        btnOpenSettings?.setOnClickListener { v ->
            keyFeedbackHelper.performFeedback(v, KeyFeedbackHelper.FeedbackType.STANDARD)
            onOpenSettingsClicked?.invoke()
        }
        refreshToolbarButtonIcons()
    }

    /**
     * ツールバー上の展開ボタンおよび設定ボタンのベクターアイコンを現在のテーマ色で更新します。
     */
    fun refreshToolbarButtonIcons() {
        val expandResId = if (isExpanded) R.drawable.kb_collapse_all_24px else R.drawable.kb_expand_all_24px
        updateButtonIcon(btnExpandCandidates, expandResId)
        updateButtonIcon(btnOpenSettings, R.drawable.kb_settings_24px)
    }

    private fun updateExpandButtonIcon(resId: Int) {
        updateButtonIcon(btnExpandCandidates, resId)
    }

    private fun updateButtonIcon(btn: Button?, resId: Int) {
        val target = btn ?: return
        target.text = ""
        val themedContext = KeyboardThemeManager.getThemedContext(context)
        val drawable = ContextCompat.getDrawable(themedContext, resId)?.mutate() ?: return
        val textColor = ContextCompat.getColor(themedContext, R.color.kb_function_button_fg)
        DrawableCompat.setTint(drawable, textColor)

        val iconSize = (20f * context.resources.displayMetrics.density).toInt()
        drawable.setBounds(0, 0, iconSize, iconSize)
        target.setCompoundDrawables(drawable, null, null, null)
    }

    /**
     * 候補一覧の展開／折りたたみをトグルします。
     */
    fun toggleExpanded() {
        isExpanded = !isExpanded
        onExpansionChanged()
    }

    /**
     * 展開中の候補一覧を折りたたみます。
     */
    fun collapse() {
        if (!isExpanded) return
        isExpanded = false
        onExpansionChanged()
    }

    /**
     * 展開状態に応じて ScrollView の高さや表示切り替えを行います。
     */
    fun updateExpansionUi(expectedKeyboardHeight: Int) {
        if (isExpanded) {
            candidateExpandedScroll?.let { scroll ->
                scroll.layoutParams = scroll.layoutParams.apply { height = expectedKeyboardHeight }
                scroll.visibility = VISIBLE

                scroll.post {
                    val flexbox = candidateExpandedFlexbox ?: return@post
                    val selectedIdx = selectedIndex.coerceAtLeast(0)
                    flexbox.getChildAt(selectedIdx)?.let { selectedChip ->
                        val chipTop = selectedChip.top + flexbox.top
                        val density = context.resources.displayMetrics.density
                        scroll.scrollTo(0, max(0, chipTop - (8 * density).toInt()))
                    }
                }
            }
            updateExpandButtonIcon(R.drawable.kb_collapse_all_24px)
        } else {
            candidateExpandedScroll?.visibility = GONE
            updateExpandButtonIcon(R.drawable.kb_expand_all_24px)
        }
    }

    fun updateStatusText(text: String) {
        tvImeStatus?.text = text
    }

    /**
     * 最上行ツールバーおよび1行候補バーの表示状態を更新します。
     */
    fun updateCandidateBarVisibility() {
        candidateBarLayout?.visibility = VISIBLE
        candidatesView?.visibility = VISIBLE
        if (hasCandidates) {
            btnExpandCandidates?.visibility = VISIBLE
            btnOpenSettings?.visibility = GONE
        } else {
            btnExpandCandidates?.visibility = GONE
            btnOpenSettings?.visibility = VISIBLE
            candidateExpandedScroll?.visibility = GONE
            isExpanded = false
        }
    }

    /**
     * 現在の候補一覧をクリアします。
     */
    fun clearCandidates() {
        candidatesLayout?.removeAllViews()
        candidateExpandedFlexbox?.removeAllViews()
        currentCandidates = emptyList()
        selectedIndex = -1
        updateCandidateBarVisibility()
    }

    private fun onCandidateClicked(index: Int) {
        candidatesLayout?.let { v ->
            keyFeedbackHelper.performFeedback(v, KeyFeedbackHelper.FeedbackType.STANDARD)
        }
        onCandidatePicked(index)
    }

    private fun dpToPx(dp: Float): Int {
        return (dp * context.resources.displayMetrics.density).toInt()
    }

    /**
     * 現在の候補リストを水平バーと展開領域の両方にレンダリングします。
     */
    private fun renderCurrentCandidates() {
        updateCandidateBarVisibility()
        val bar = candidatesLayout ?: return
        val flexbox = candidateExpandedFlexbox ?: return
        val colors = CandidateColors.from(context)

        // 1. 水平スクロール候補バー
        CandidateRenderer.render(
            container = bar,
            candidates = currentCandidates,
            selectedIndex = selectedIndex,
            colors = colors,
            isSingleRowBar = true,
            dpToPx = ::dpToPx,
            showAnnotation = showAnnotation,
            onItemClick = { idx, _ -> onCandidateClicked(idx) }
        )

        // 2. 展開時 Flexbox 領域
        CandidateRenderer.render(
            container = flexbox,
            candidates = currentCandidates,
            selectedIndex = selectedIndex,
            colors = colors,
            isSingleRowBar = false,
            dpToPx = ::dpToPx,
            showAnnotation = showAnnotation,
            onItemClick = { idx, _ -> onCandidateClicked(idx) }
        )
    }

    /**
     * 文字列リストから候補ボタンを構築します。
     */
    fun setCandidates(candidates: List<String>?) {
        if (candidates == null) {
            clearCandidates()
            return
        }
        currentCandidates = candidates.map { CandidateItem(it) }
        selectedIndex = -1
        renderCurrentCandidates()
    }

    /**
     * [CandidateItem] リストから候補ボタンを構築します。
     */
    fun setCandidateItems(candidates: List<CandidateItem>?) {
        if (candidates == null) {
            clearCandidates()
            return
        }
        currentCandidates = candidates
        selectedIndex = -1
        renderCurrentCandidates()
    }

    /**
     * 指定されたインデックスの候補を選択（ハイライト表示）します。
     */
    fun selectCandidate(index: Int) {
        if (index !in currentCandidates.indices) return
        selectedIndex = index
        renderCurrentCandidates()

        // 選択された候補ボタンが表示領域内に入るよう自動スクロール
        val bar = candidatesLayout ?: return
        val hsv = candidatesView ?: return
        bar.getChildAt(index)?.let { child ->
            val childLeft = child.left
            val childRight = child.right
            val scrollX = hsv.scrollX
            val width = hsv.width

            if (childLeft < scrollX) {
                hsv.smoothScrollTo(childLeft, 0)
            } else if (childRight > scrollX + width) {
                hsv.smoothScrollTo(childRight - width, 0)
            }
        }

        if (isExpanded) {
            val flexbox = candidateExpandedFlexbox
            val scroll = candidateExpandedScroll
            if (flexbox != null && scroll != null) {
                flexbox.getChildAt(index)?.let { selectedChip ->
                    val chipTop = selectedChip.top + flexbox.top
                    val density = context.resources.displayMetrics.density
                    scroll.smoothScrollTo(0, max(0, chipTop - (8 * density).toInt()))
                }
            }
        }
    }

    /**
     * 候補バーを表示します（フローティング候補が有効な場合は非表示に制御）。
     */
    fun showCandidatesView() {
        updateCandidateBarVisibility()
    }

    /**
     * 候補バーを非表示（または空状態表示）にします。
     */
    fun hideCandidatesView() {
        clearCandidates()
    }
}
