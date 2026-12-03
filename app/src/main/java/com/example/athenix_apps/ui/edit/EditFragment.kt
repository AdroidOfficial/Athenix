package com.example.athenix_apps.ui.edit

import android.graphics.Matrix
import android.graphics.Rect
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.ImageView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.athenix_apps.R
import com.example.athenix_apps.ScanViewModel
import com.example.athenix_apps.databinding.FragmentEditBinding
import com.example.athenix_apps.scan.ScanFilter
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.comparisons.compareBy

// Extension to get image rect from ImageView's matrix (wait for layout if needed)
private fun ImageView.getImageMatrixRect(bw: Int, bh: Int): Rect {
    val matrix = imageMatrix
    val bounds = Rect()
    val values = FloatArray(9)
    matrix.getValues(values)
    val scaleX = values[Matrix.MSCALE_X]
    val scaleY = values[Matrix.MSCALE_Y]
    val transX = values[Matrix.MTRANS_X]
    val transY = values[Matrix.MTRANS_Y]
    val w = (width - paddingLeft - paddingRight).toFloat()
    val h = (height - paddingTop - paddingBottom).toFloat()
    // Compute image bounds in view coordinates
    val left = (paddingLeft + transX).toInt()
    val top = (paddingTop + transY).toInt()
    val right = (left + bw * scaleX).toInt()
    val bottom = (top + bh * scaleY).toInt()
    bounds.set(left, top, right, bottom)
    return bounds
}

// Wait for ImageView layout then execute block with valid matrix
private fun ImageView.doOnMatrixReady(block: () -> Unit) {
    if (width > 0 && height > 0 && drawable != null) {
        block()
    } else {
        val listener = object : ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                viewTreeObserver.removeOnGlobalLayoutListener(this)
                block()
            }
        }
        viewTreeObserver.addOnGlobalLayoutListener(listener)
    }
}

class EditFragment : Fragment() {

    private var _binding: FragmentEditBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ScanViewModel by activityViewModels()
    private var isCropMode = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Toolbar
        binding.toolbar.title = getString(R.string.edit_title)
        binding.toolbar.setNavigationOnClickListener {
            findNavController().navigateUp()
        }

        // Step indicator
        binding.stepIndicator.setCurrent(2)

        // Segmented switch: Asli | Hasil Scan
        binding.segmentedSwitch.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                when (checkedId) {
                    R.id.btnSegmentAsli -> {
                        viewModel.setShowOriginal(true)
                        // Entering "Asli" view = crop mode
                        isCropMode = true
                        binding.cropOverlay.visibility = View.VISIBLE
                    }
                    R.id.btnSegmentHasil -> {
                        viewModel.setShowOriginal(false)
                        // Exiting to "Hasil Scan" = exit crop mode
                        if (isCropMode) {
                            isCropMode = false
                            binding.cropOverlay.visibility = View.GONE
                        }
                    }
                }
            }
        }

        // Observe showOriginal to update segmented switch
        lifecycleScope.launch {
            viewModel.showOriginal.collect { showOrig ->
                binding.segmentedSwitch.check(if (showOrig) R.id.btnSegmentAsli else R.id.btnSegmentHasil)
            }
        }

        // Single render path: observe processedPreview and previewBitmap, pick based on showOriginal
        lifecycleScope.launch {
            combine(viewModel.processedPreview, viewModel.previewBitmap, viewModel.showOriginal) { processed, preview, showOrig ->
                Triple(processed, preview, showOrig)
            }.collect { (processed, preview, showOrig) ->
                val bitmap = if (showOrig) preview else processed
                if (bitmap != null) {
                    binding.ivPreview.setImageBitmap(bitmap)
                }
            }
        }

        // Observe showOriginal to update segmented switch (already handled above)
        // Overlay visibility: only show during crop adjustment, not tied to showOriginal
        // We'll handle overlay visibility in btnCrop click

        // Observe corners for crop overlay - use 4-arg version with imageRect
        lifecycleScope.launch {
            combine(viewModel.corners, viewModel.previewBitmap) { corners, bitmap ->
                Pair(corners, bitmap)
            }.collect { (corners, bitmap) ->
                if (bitmap != null && corners.size == 4) {
                    // Get imageRect from ImageView (wait for layout)
                    binding.ivPreview.doOnMatrixReady {
                        val imageRect = binding.ivPreview.getImageMatrixRect(bitmap.width, bitmap.height)
                        binding.cropOverlay.setCorners(corners, imageRect, bitmap.width, bitmap.height)
                    }
                }
            }
        }

        // Observe detected corners for magnetic snapping
        lifecycleScope.launch {
            viewModel.detectedCorners.collect { detectedCorners ->
                binding.cropOverlay.setDetectedCorners(detectedCorners)
            }
        }

        // Observe preview bitmap for magnifying glass
        lifecycleScope.launch {
            viewModel.previewBitmap.collect { bitmap ->
                binding.cropOverlay.setSourceBitmap(bitmap)
            }
        }

        // Set crop overlay callback
        binding.cropOverlay.onCornersChanged = { newCorners ->
            viewModel.updateCorners(newCorners)
        }

        // Tool buttons
        binding.btnRotate.setOnClickListener {
            viewModel.rotate()
        }

        binding.btnCrop.setOnClickListener {
            isCropMode = !isCropMode
            binding.cropOverlay.visibility = if (isCropMode) View.VISIBLE else View.GONE
            if (isCropMode) {
                // Enter crop mode: show raw preview bitmap, init corners from detected or default
                viewModel.setShowOriginal(true)
                viewModel.previewBitmap.value?.let { bitmap ->
                    val w = bitmap.width.toFloat()
                    val h = bitmap.height.toFloat()
                    val inset = 20f
                    val corners = viewModel.detectedCorners.value?.let { detected ->
                        if (detected.size == 4) {
                            val sorted = detected.toMutableList()
                            sorted.sortWith(compareBy<android.graphics.PointF> { it.y }.thenBy { it.x })
                            val top = sorted.take(2).sortedBy { it.x }
                            val bottom = sorted.drop(2).sortedByDescending { it.x }
                            listOf(top[0], top[1], bottom[0], bottom[1])
                        } else {
                            listOf(
                                android.graphics.PointF(inset, inset),
                                android.graphics.PointF(w - inset, inset),
                                android.graphics.PointF(w - inset, h - inset),
                                android.graphics.PointF(inset, h - inset)
                            )
                        }
                    } ?: listOf(
                        android.graphics.PointF(inset, inset),
                        android.graphics.PointF(w - inset, inset),
                        android.graphics.PointF(w - inset, h - inset),
                        android.graphics.PointF(inset, h - inset)
                    )
                    viewModel.updateCorners(corners)
                }
            } else {
                // Exit crop mode: back to filtered view
                viewModel.setShowOriginal(false)
            }
        }

        // Filter chips (no chipOriginal - "Asli" is a view mode toggle, not a filter)
        val filterChips = listOf(
            binding.chipBw to ScanFilter.HITAM_PUTIH,
            binding.chipGray to ScanFilter.GRAYSCALE,
            binding.chipSharp to ScanFilter.WARNA_TAJAM,
            binding.chipMagic to ScanFilter.MAGIC_COLOR,
            binding.chipMagicWeak to ScanFilter.MAGIC_WEAK,
            binding.chipBlackboard to ScanFilter.BLACKBOARD,
            binding.chipBlackboardReverse to ScanFilter.BLACKBOARD_REVERSE,
            binding.chipEconomy to ScanFilter.ECONOMY
        )

        // Enable/disable filter chips based on view mode (only active in "Hasil Scan")
        lifecycleScope.launch {
            viewModel.showOriginal.collect { showOrig ->
                val enabled = !showOrig
                filterChips.forEach { (chip, _) ->
                    chip.isEnabled = enabled
                    chip.alpha = if (enabled) 1.0f else 0.5f
                }
                binding.chipGroupFilters.isEnabled = enabled
            }
        }

        lifecycleScope.launch {
            viewModel.filter.collect { currentFilter ->
                filterChips.forEach { (chip, filter) ->
                    chip.isChecked = (filter == currentFilter)
                }
            }
        }

        filterChips.forEach { (chip, filter) ->
            chip.setOnClickListener {
                if (chip.isEnabled) viewModel.setFilter(filter)
            }
        }

        // Brightness slider
        lifecycleScope.launch {
            viewModel.brightness.collect { value ->
                binding.sliderBrightness.value = value
                binding.tvBrightnessValue.text = "${(value * 100).toInt()}%"
            }
        }

        binding.sliderBrightness.addOnChangeListener { _, value, fromUser ->
            if (fromUser) viewModel.setBrightness(value)
        }

        // Contrast slider
        lifecycleScope.launch {
            viewModel.contrast.collect { value ->
                binding.sliderContrast.value = value
                binding.tvContrastValue.text = "${(value * 100).toInt()}%"
            }
        }

        binding.sliderContrast.addOnChangeListener { _, value, fromUser ->
            if (fromUser) viewModel.setContrast(value)
        }

        // Atur ulang button
        binding.btnReset.setOnClickListener {
            // Exit crop mode if active
            if (isCropMode) {
                isCropMode = false
                binding.cropOverlay.visibility = View.GONE
                viewModel.setShowOriginal(false)
            }
            viewModel.setFilter(ScanFilter.GRAYSCALE)
            viewModel.setBrightness(1.0f)
            viewModel.setContrast(1.0f)
            viewModel.setRotation(0)
            viewModel.previewBitmap.value?.let { bitmap ->
                val w = bitmap.width.toFloat()
                val h = bitmap.height.toFloat()
                val inset = 20f
                viewModel.updateCorners(listOf(
                    android.graphics.PointF(inset, inset),
                    android.graphics.PointF(w - inset, inset),
                    android.graphics.PointF(w - inset, h - inset),
                    android.graphics.PointF(inset, h - inset)
                ))
            }
        }

        // Buat PDF button
        binding.btnBuatPdf.setOnClickListener {
            viewModel.exportPdf()
            findNavController().navigate(R.id.action_editFragment_to_prosesFragment)
        }

        // Error state for null preview
        lifecycleScope.launch {
            viewModel.previewBitmap.collect { bitmap ->
                if (bitmap == null) {
                    binding.previewContainer.visibility = View.GONE
                    binding.errorState.visibility = View.VISIBLE
                    val errorMessage = binding.errorState.findViewById<android.widget.TextView>(R.id.errorMessage)
                    val errorPrimaryAction = binding.errorState.findViewById<com.google.android.material.button.MaterialButton>(R.id.errorPrimaryAction)
                    val errorSecondaryAction = binding.errorState.findViewById<com.google.android.material.button.MaterialButton>(R.id.errorSecondaryAction)
                    
                    errorMessage.text = getString(R.string.edit_error_title)
                    errorPrimaryAction.text = getString(R.string.edit_error_action)
                    errorPrimaryAction.setOnClickListener {
                        findNavController().navigateUp()
                    }
                    errorSecondaryAction.visibility = View.GONE
                } else {
                    binding.previewContainer.visibility = View.VISIBLE
                    binding.errorState.visibility = View.GONE
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}