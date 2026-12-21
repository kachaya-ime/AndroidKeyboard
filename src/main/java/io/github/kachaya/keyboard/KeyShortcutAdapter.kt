package io.github.kachaya.keyboard

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

class KeyShortcutAdapter(
    private val onItemClick: (KeyShortcutItem) -> Unit
) : ListAdapter<KeyShortcutItem, KeyShortcutAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvKeyCombo: TextView = itemView.findViewById(R.id.tvKeyCombo)
        val tvActionLabel: TextView = itemView.findViewById(R.id.tvActionLabel)
        val tvStatusBadge: TextView = itemView.findViewById(R.id.tvStatusBadge)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.kb_item_key_shortcut, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        holder.tvKeyCombo.text = item.displayKeyCombo
        holder.tvActionLabel.text = KeyShortcutItem.getActionLabel(item.actionId)
        holder.tvStatusBadge.text = if (item.isReserved) "固定" else "変更可能"
        holder.itemView.alpha = if (item.isReserved) 0.75f else 1.0f

        holder.itemView.setOnClickListener { onItemClick(item) }
    }

    object DiffCallback : DiffUtil.ItemCallback<KeyShortcutItem>() {
        override fun areItemsTheSame(oldItem: KeyShortcutItem, newItem: KeyShortcutItem): Boolean {
            return oldItem.shortcutKey == newItem.shortcutKey
        }

        override fun areContentsTheSame(oldItem: KeyShortcutItem, newItem: KeyShortcutItem): Boolean {
            return oldItem == newItem
        }
    }
}
