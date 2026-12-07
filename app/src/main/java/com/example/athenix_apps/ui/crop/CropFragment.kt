package com.example.athenix_apps.ui.crop

import android.graphics.Bitmap
import android.graphics.PointF
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.athenix_apps.R
import com.example.athenix_apps.ScanViewModel
import com.example.athenix_apps.databinding.FragmentCropBinding
import kotlinx.coroutines.launch

class CropFragment : Fragment() {

    private var _binding: FragmentCropBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ScanViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCropBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Toolbar
        binding.toolbar.setNavigationOnClickListener {
            findNavController().popBackStack()
        }

        // Load current bitmap into preview & crop overlay
        lifecycleScope.launch {
            viewModel.previewBitmap.collect { bitmap ->
                if (bitmap != null) {
                    binding.ivCropPreview.setImageBitmap(bitmap)
                    binding.cropOverlay.setSourceBitmap(bitmap)
                    applyCornersToOverlay(bitmap)
                }
            }
        }

        // Re-map overlay once the ImageView has its final size (fitCenter rect)
        binding.ivCropPreview.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            viewModel.previewBitmap.value?.let { applyCornersToOverlay(it) }
        }

        // Listen for corner changes from overlay
        binding.cropOverlay.onCornersChanged = { corners ->
            viewModel.updateCorners(corners)
        }

        // Reset crop to default
        binding.btnResetCrop.setOnClickListener {
            viewModel.previewBitmap.value?.let { bitmap ->
                val w = bitmap.width.toFloat()
                val h = bitmap.height.toFloat()
                val inset = 20f
                val defaultCorners = listOf(
                    PointF(inset, inset),
                    PointF(w - inset, inset),
                    PointF(w - inset, h - inset),
                    PointF(inset, h - inset)
                )
                binding.cropOverlay.setCorners(defaultCorners, displayRect(bitmap), bitmap.width, bitmap.height)
                viewModel.updateCorners(defaultCorners)
            }
        }

        // Apply crop and return to Edit
        binding.btnApplyCrop.setOnClickListener {
            viewModel.corners.value?.let { corners ->
                if (corners.size == 4) {
                    // Already stored in viewModel via onCornersChanged
                }
            }
            findNavController().popBackStack()
        }
    }

    /** Rect (in view coordinates) where the fitCenter ImageView actually draws the bitmap. */
    private fun displayRect(bitmap: Bitmap): android.graphics.Rect {
        val vw = binding.ivCropPreview.width
        val vh = binding.ivCropPreview.height
        if (vw <= 0 || vh <= 0) return android.graphics.Rect(0, 0, bitmap.width, bitmap.height)
        val scale = minOf(vw.toFloat() / bitmap.width, vh.toFloat() / bitmap.height)
        val dw = (bitmap.width * scale).toInt()
        val dh = (bitmap.height * scale).toInt()
        val left = (vw - dw) / 2
        val top = (vh - dh) / 2
        return android.graphics.Rect(left, top, left + dw, top + dh)
    }

    private fun applyCornersToOverlay(bitmap: Bitmap) {
        binding.ivCropPreview.post {
            val corners = viewModel.corners.value
            if (corners != null && corners.size == 4) {
                binding.cropOverlay.setCorners(corners, displayRect(bitmap), bitmap.width, bitmap.height)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
