package io.github.kachaya.keyboard

import android.annotation.SuppressLint
import android.util.TypedValue
import android.view.ViewGroup
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class EmojiPagerAdapter(
    private val groupKeysProvider: () -> List<String>,
    private val emojiGroupsProvider: () -> Map<String, List<EmojiParser.Item>>,
    private val onEmojiSelected: (String) -> Unit
) : RecyclerView.Adapter<EmojiPagerAdapter.PageViewHolder>() {

    class PageViewHolder(
        val recyclerView: RecyclerView,
        val adapter: EmojiRecyclerViewAdapter
    ) : RecyclerView.ViewHolder(recyclerView)

    private val boundHolders = mutableMapOf<Int, PageViewHolder>()
    private var selectedPage: Int = RecyclerView.NO_POSITION
    private var selectedItemPosition: Int = RecyclerView.NO_POSITION

    var rowHeight: Int = 0
        @SuppressLint("NotifyDataSetChanged")
        set(value) {
            if (field != value) {
                field = value
                notifyDataSetChanged()
            }
        }

    fun updateSelection(pagePosition: Int, itemPosition: Int) {
        val prevPage = selectedPage
        selectedPage = pagePosition
        selectedItemPosition = itemPosition

        if (prevPage != pagePosition && prevPage != RecyclerView.NO_POSITION) {
            boundHolders[prevPage]?.adapter?.selectedPosition = RecyclerView.NO_POSITION
        }
        boundHolders[pagePosition]?.let { holder ->
            holder.adapter.selectedPosition = itemPosition
            if (itemPosition >= 0) {
                holder.recyclerView.scrollToPosition(itemPosition)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder {
        val padBottom = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 24f, parent.context.resources.displayMetrics
        ).toInt()

        val adapter = EmojiRecyclerViewAdapter(parent.context).apply {
            rowHeight = this@EmojiPagerAdapter.rowHeight
            onEmojiClick = { item ->
                onEmojiSelected(item.emoji)
            }
        }

        val rv = RecyclerView(parent.context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            layoutManager = GridLayoutManager(parent.context, SPAN_COUNT)
            itemAnimator = null
            setItemViewCacheSize(100)
            setHasFixedSize(true)
            clipToPadding = false
            setPadding(0, 0, 0, padBottom)
            this.adapter = adapter
        }

        return PageViewHolder(rv, adapter)
    }

    override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
        boundHolders[position] = holder
        val groupKeys = groupKeysProvider()
        if (position in groupKeys.indices) {
            val group = groupKeys[position]
            holder.adapter.rowHeight = rowHeight
            holder.adapter.setItems(emojiGroupsProvider()[group])
            holder.adapter.selectedPosition =
                if (position == selectedPage) selectedItemPosition else RecyclerView.NO_POSITION
        }
    }

    override fun onViewRecycled(holder: PageViewHolder) {
        super.onViewRecycled(holder)
        boundHolders.entries.removeAll { it.value === holder }
    }

    override fun getItemCount(): Int = groupKeysProvider().size

    companion object {
        const val SPAN_COUNT = 10
    }
}
