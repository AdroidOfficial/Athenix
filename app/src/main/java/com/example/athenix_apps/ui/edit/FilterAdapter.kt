package com.example.athenix_apps.ui.edit

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.NonNull
import androidx.recyclerview.widget.RecyclerView
import com.example.athenix_apps.R
import com.example.athenix_apps.scan.ImageProcessor
import com.example.athenix_apps.scan.ScanFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FilterAdapter(
    private val coroutineScope: CoroutineScope,
    private val sourceBitmap: Bitmap,
    private val onFilterClick: (ScanFilter) -> Unit
) : RecyclerView.Adapter<FilterAdapter.FilterViewHolder>() {

    private val filters = listOf(
        FilterItem(ScanFilter.HITAM_PUTIH, "Hitam Putih"),
        FilterItem(ScanFilter.GRAYSCALE, "Grayscale"),
        FilterItem(ScanFilter.WARNA_TAJAM, "Warna Tajam"),
        FilterItem(ScanFilter.MAGIC_COLOR, "Magic Color"),
        FilterItem(ScanFilter.MAGIC_WEAK, "Magic Weak"),
        FilterItem(ScanFilter.BLACKBOARD, "Papan Hitam"),
        FilterItem(ScanFilter.BLACKBOARD_REVERSE, "Papan Hitam T"),
        FilterItem(ScanFilter.ECONOMY, "Ekonomi"),
        FilterItem(ScanFilter.ASLI, "Asli")
    )

    private var selectedFilter = ScanFilter.HITAM_PUTIH
    private val thumbnailCache = mutableMapOf<ScanFilter, Bitmap>()

    data class FilterItem(val filter: ScanFilter, val name: String)

    inner class FilterViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val cardView: View = view.findViewById(R.id.cardFilter)
        val ivPreview: ImageView = view.findViewById(R.id.ivFilterPreview)
        val tvName: TextView = view.findViewById(R.id.tvFilterName)
        
        init {
            // Fallback click listener on entire item view
            itemView.setOnClickListener {
                val pos = adapterPosition
                if (pos != RecyclerView.NO_POSITION) {
                    val item = filters[pos]
                    android.util.Log.d("FilterAdapter", "itemView clicked: ${item.filter}")
                    selectedFilter = item.filter
                    notifyDataSetChanged()
                    onFilterClick(item.filter)
                }
            }
        }
    }

    @NonNull
    override fun onCreateViewHolder(@NonNull parent: ViewGroup, viewType: Int): FilterViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_filter_preview, parent, false)
        return FilterViewHolder(view)
    }

    override fun onBindViewHolder(@NonNull holder: FilterViewHolder, position: Int) {
        val item = filters[position]
        holder.tvName.text = item.name

        // Set selected state
        val isSelected = (item.filter == selectedFilter)
        updateSelectedState(holder.cardView, isSelected)

        // Load or generate thumbnail
        if (thumbnailCache.containsKey(item.filter)) {
            holder.ivPreview.setImageBitmap(thumbnailCache[item.filter]!!)
        } else {
            // Show placeholder first
            holder.ivPreview.setImageResource(R.color.slate_200)
            // Generate thumbnail in background
            generateThumbnail(item.filter) { bitmap ->
                thumbnailCache[item.filter] = bitmap
                if (holder.adapterPosition == position) {
                    holder.ivPreview.setImageBitmap(bitmap)
                }
            }
        }

        holder.cardView.setOnClickListener {
            selectedFilter = item.filter
            notifyDataSetChanged()
            onFilterClick(item.filter)
        }
    }

    private fun updateSelectedState(cardView: View, isSelected: Boolean) {
        if (cardView is com.google.android.material.card.MaterialCardView) {
            cardView.strokeColor = if (isSelected) cardView.context.getColor(R.color.blue_600) else android.graphics.Color.TRANSPARENT
            cardView.strokeWidth = if (isSelected) 3 else 2
            cardView.animate().scaleX(if (isSelected) 1.05f else 1f).scaleY(if (isSelected) 1.05f else 1f).setDuration(150).start()
        }
    }

    private fun generateThumbnail(filter: ScanFilter, callback: (Bitmap) -> Unit) {
        coroutineScope.launch(Dispatchers.Default) {
            // Create small bitmap for thumbnail (160x160 max) - use fastMode for speed
            val thumbBitmap = ImageProcessor.makeThumbnail(sourceBitmap, 160)
            val filtered = ImageProcessor.applyFilter(thumbBitmap, filter, 1f, 1f, fastMode = true)
            // Run callback on main thread
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                callback(filtered)
            }
        }
    }

    override fun getItemCount(): Int = filters.size

    fun updateSelectedFilter(filter: ScanFilter) {
        val oldIndex = filters.indexOfFirst { it.filter == selectedFilter }
        selectedFilter = filter
        val newIndex = filters.indexOfFirst { it.filter == selectedFilter }
        if (oldIndex >= 0) notifyItemChanged(oldIndex)
        if (newIndex >= 0) notifyItemChanged(newIndex)
    }
}