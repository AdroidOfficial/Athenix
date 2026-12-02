package com.example.athenix_apps.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.athenix_apps.R
import com.example.athenix_apps.ui.pilih.PhotoItem

class PhotoAdapter : ListAdapter<PhotoItem, PhotoAdapter.ViewHolder>(DiffCallback()) {

    var currentSelectedUri: android.net.Uri? = null
    var onSelectionChanged: ((android.net.Uri?) -> Unit)? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_photo, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        holder.bind(item, item.uri == currentSelectedUri)
    }

    fun updateSelectedUri(uri: android.net.Uri?) {
        val oldSelected = currentSelectedUri
        currentSelectedUri = uri
        if (oldSelected != null) {
            notifyItemChanged(currentList.indexOfFirst { it.uri == oldSelected })
        }
        if (uri != null) {
            notifyItemChanged(currentList.indexOfFirst { it.uri == uri })
        }
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imageView: ImageView = itemView.findViewById(R.id.photoImage)
        private val selectedOverlay: View = itemView.findViewById(R.id.photoSelectedOverlay)
        private val checkMark: ImageView = itemView.findViewById(R.id.photoCheckMark)

        fun bind(item: PhotoItem, isSelected: Boolean) {
            // Load thumbnail with Glide
            Glide.with(itemView.context)
                .load(item.uri)
                .placeholder(android.R.color.darker_gray)
                .error(android.R.color.holo_red_dark)
                .centerCrop()
                .override(350, 350)
                .into(imageView)

            // Debug: check drawable after load
            imageView.postDelayed({
                android.util.Log.d("PhotoAdapter", "POST pos=${adapterPosition} iv.drawable=${imageView.drawable}, uri=${item.uri}")
            }, 500)

            // Selection state
            selectedOverlay.setBackgroundColor(
                if (isSelected) itemView.context.getColor(R.color.fresh_teal) else android.graphics.Color.TRANSPARENT
            )
            checkMark.visibility = if (isSelected) View.VISIBLE else View.GONE

            itemView.setOnClickListener {
                currentSelectedUri = item.uri
                notifyDataSetChanged()
                onSelectionChanged?.invoke(item.uri)
            }

            // Content description
            itemView.contentDescription = "${itemView.context.getString(R.string.photo_content_desc)} ${item.fileName}"
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<PhotoItem>() {
        override fun areItemsTheSame(oldItem: PhotoItem, newItem: PhotoItem): Boolean {
            return oldItem.uri == newItem.uri
        }

        override fun areContentsTheSame(oldItem: PhotoItem, newItem: PhotoItem): Boolean {
            return oldItem == newItem
        }
    }
}