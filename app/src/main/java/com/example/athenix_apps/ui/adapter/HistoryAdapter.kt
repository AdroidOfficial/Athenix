package com.example.athenix_apps.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.athenix_apps.R
import com.example.athenix_apps.data.HistoryItem

class HistoryAdapter(
    private val onClick: (HistoryItem) -> Unit
) : ListAdapter<HistoryItem, HistoryAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = if (viewType == 0) {
            LayoutInflater.from(parent.context).inflate(R.layout.item_history_large, parent, false)
        } else {
            LayoutInflater.from(parent.context).inflate(R.layout.item_history, parent, false)
        }
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        holder.bind(item, position == 0)
    }

    override fun getItemViewType(position: Int): Int {
        return if (position == 0) 0 else 1
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val thumbnail: ImageView = itemView.findViewById(R.id.historyThumbnail)
        private val fileName: TextView = itemView.findViewById(R.id.historyFileName)
        private val timestamp: TextView = itemView.findViewById(R.id.historyTimestamp)
        private val pdfLabel: TextView = itemView.findViewById(R.id.historyPdfLabel)

        fun bind(item: HistoryItem, isFirst: Boolean) {
            // Show the PDF file name (renamable), not the source photo name.
            fileName.text = item.pdfFileName.ifBlank { item.originalFileName }
            timestamp.text = item.accessedLabel

            Glide.with(itemView.context)
                .load(item.thumbnailPath)
                .placeholder(R.color.outline_variant)
                .error(R.color.outline_variant)
                .centerCrop()
                .into(thumbnail)

            itemView.setOnClickListener { onClick(item) }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<HistoryItem>() {
        override fun areItemsTheSame(oldItem: HistoryItem, newItem: HistoryItem): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: HistoryItem, newItem: HistoryItem): Boolean {
            return oldItem == newItem
        }
    }
}