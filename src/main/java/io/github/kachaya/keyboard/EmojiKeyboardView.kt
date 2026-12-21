package io.github.kachaya.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import androidx.viewpager2.widget.ViewPager2

/**
 * # group: ごとにカテゴリ分けされた絵文字を表示し、選択して入力できるキーボードビューです。
 * ViewPager2 を用いて指でのスムーズな左右スワイプ切り替えをサポートします。
 */
class EmojiKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : KeyboardView(context, attrs) {

    /** 絵文字ピッカーを閉じるコールバック。 */
    var onClose: (() -> Unit)? = null

    override var rowHeight: Int = 0
        set(value) {
            if (field != value) {
                field = value
                pagerAdapter.rowHeight = value
            }
        }

    private var emojiGroups: Map<String, List<EmojiParser.Item>>
    private var groupKeys: List<String>
    private var currentGroup: String? = null
    private var selectedEmojiIndex: Int = -1
    private val categoryBarLayout: LinearLayout
    private val categoryScroll: HorizontalScrollView
    private val viewPager: ViewPager2
    private val pagerAdapter: EmojiPagerAdapter
    private val categoryButtons = mutableListOf<Button>()

    init {
        orientation = VERTICAL

        emojiGroups = EmojiParser.parse(context)
        groupKeys = emojiGroups.keys.toList()
        currentGroup = groupKeys.firstOrNull()

        // Top Header Bar: [ HorizontalScrollView (Categories) ] [ Close Button (Fixed Right) ]
        val topBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 4, 4, 4)
        }

        categoryScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
        }
        categoryBarLayout = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        categoryScroll.addView(
            categoryBarLayout,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        )

        topBar.addView(categoryScroll, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.0f))

        // Fixed Close Button on the right matching functional keys
        val closePadH = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 12f, resources.displayMetrics
        ).toInt()
        val closeMarginH = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 6f, resources.displayMetrics
        ).toInt()
        val closeBtn = Button(ContextThemeWrapper(context, R.style.KbFunctionalKeyButton), null, 0).apply {
            text = "閉じる"
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setBackgroundResource(R.drawable.kb_bg_function_button_selector)
            setPadding(closePadH, 0, closePadH, 0)
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                setMargins(closeMarginH, 4, closeMarginH, 4)
            }
            setOnClickListener { v ->
                performKeyFeedback(v, KeyFeedbackHelper.FeedbackType.STANDARD)
                onClose?.invoke()
            }
        }
        topBar.addView(closeBtn)

        addView(topBar, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        // ViewPager2 for smooth horizontal paging
        pagerAdapter = EmojiPagerAdapter(
            groupKeysProvider = { groupKeys },
            emojiGroupsProvider = { emojiGroups },
            onEmojiSelected = { emoji ->
                onKeyAction?.invoke(KeyConfig(emoji))
            }
        )
        viewPager = ViewPager2(context).apply {
            adapter = pagerAdapter
            registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    super.onPageSelected(position)
                    if (position in groupKeys.indices) {
                        currentGroup = groupKeys[position]
                        selectedEmojiIndex = -1
                        pagerAdapter.updateSelection(position, -1)
                        updateCategorySelection()
                    }
                }
            })
        }

        addView(viewPager, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1.0f))

        initCategories()
        loadEmojisAsync()
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun readPrefs() {
        super.readPrefs()
        loadEmojisAsync()
    }

    @SuppressLint("NotifyDataSetChanged")
    private fun loadEmojisAsync() {
        EmojiParser.parseAsync(context) { parsedMap ->
            emojiGroups = parsedMap
            groupKeys = emojiGroups.keys.toList()
            if (currentGroup == null || currentGroup !in groupKeys) {
                currentGroup = groupKeys.firstOrNull()
            }
            initCategories()
            pagerAdapter.notifyDataSetChanged()
            currentGroup?.let { current ->
                val index = groupKeys.indexOf(current)
                if (index >= 0) {
                    viewPager.setCurrentItem(index, false)
                }
            }
        }
    }

    override fun updateState(state: KeyboardState) {
        // 絵文字キーボードは修飾キーの状態に依存しません
    }

    private fun switchToGroup(groupName: String) {
        val index = groupKeys.indexOf(groupName)
        if (index in groupKeys.indices) {
            viewPager.setCurrentItem(index, true)
        }
    }

    private fun initCategories() {
        categoryBarLayout.removeAllViews()
        categoryButtons.clear()
        if (emojiGroups.isEmpty()) return

        val padH = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 12f, resources.displayMetrics
        ).toInt()
        val marginH = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 6f, resources.displayMetrics
        ).toInt()

        for (groupName in groupKeys) {
            val btn = Button(ContextThemeWrapper(context, R.style.KbCharacterButton), null, 0).apply {
                text = groupName
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setBackgroundResource(R.drawable.kb_bg_emoji_category_button)
                setPadding(padH, 0, padH, 0)
                layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    setMargins(marginH, 4, marginH, 4)
                }
                setOnClickListener { v ->
                    performKeyFeedback(v, KeyFeedbackHelper.FeedbackType.STANDARD)
                    switchToGroup(groupName)
                }
            }

            categoryBarLayout.addView(btn)
            categoryButtons.add(btn)
        }
        updateCategorySelection()
    }

    private fun updateCategorySelection() {
        groupKeys.forEachIndexed { index, groupName ->
            val btn = categoryButtons[index]
            val isSelected = groupName == currentGroup
            btn.isSelected = isSelected

            if (isSelected) {
                categoryScroll.post { categoryScroll.smoothScrollTo(btn.left - 50, 0) }
            }
        }
    }

    /**
     * 物理キーボードの方向キー等で絵文字グリッド上の選択位置を移動します。
     */
    fun navigateSelection(dRow: Int, dCol: Int) {
        val pageIndex = viewPager.currentItem
        val group = groupKeys.getOrNull(pageIndex) ?: return
        val items = emojiGroups[group].orEmpty()
        if (items.isEmpty()) return

        val nextIndex = if (selectedEmojiIndex < 0) {
            0
        } else {
            val cols = EmojiPagerAdapter.SPAN_COUNT
            (selectedEmojiIndex + dRow * cols + dCol).coerceIn(0, items.lastIndex)
        }
        selectedEmojiIndex = nextIndex
        pagerAdapter.updateSelection(pageIndex, nextIndex)
    }

    /**
     * 絵文字カテゴリを前後（delta = -1 / +1）に切り替えます。
     */
    fun navigateCategory(delta: Int) {
        if (groupKeys.isEmpty()) return
        val nextPage = (viewPager.currentItem + delta).coerceIn(0, groupKeys.lastIndex)
        if (nextPage != viewPager.currentItem) {
            viewPager.setCurrentItem(nextPage, true)
        }
    }

    /**
     * 現在選択中の絵文字を確定入力します。
     *
     * @return 確定できた場合は true
     */
    fun commitSelectedEmoji(): Boolean {
        val pageIndex = viewPager.currentItem
        val group = groupKeys.getOrNull(pageIndex) ?: return false
        val items = emojiGroups[group].orEmpty()
        val item = items.getOrNull(selectedEmojiIndex) ?: return false
        onKeyAction?.invoke(KeyConfig(item.emoji))
        return true
    }
}
