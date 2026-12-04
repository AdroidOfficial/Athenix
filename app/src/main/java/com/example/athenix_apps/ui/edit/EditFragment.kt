package com.example.athenix_apps.ui.edit

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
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
import com.example.athenix_apps.ui.edit.FilterAdapter
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.comparisons.compareBy
import java.util.concurrent.atomic.AtomicReference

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

        // Observe processedPreview first, fallback to previewBitmap
        lifecycleScope.launch(Dispatchers.Main.immediate) {
            viewModel.processedPreview.collect { processed ->
                val bitmap = if (processed != null) processed else viewModel.previewBitmap.value
                if (bitmap != null) {
                    // Downscale for display to avoid OOM/ANR on low-RAM devices
                    val maxDisplay = 800
                    val displayBitmap = if (bitmap.width > maxDisplay || bitmap.height > maxDisplay) {
                        val scale = maxDisplay.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat()
                        val matrix = Matrix().apply { postScale(scale, scale) }
                        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true) ?: bitmap
                    } else {
                        bitmap
                    }
                    binding.ivPreview.setImageBitmap(displayBitmap)
                }
            }
        }

        // Observe showOriginal to toggle between processed and raw preview
        lifecycleScope.launch(Dispatchers.Main.immediate) {
            viewModel.showOriginal.collect { showOrig ->
                val bitmap = if (showOrig) {
                    viewModel.previewBitmap.value
                } else {
                    viewModel.processedPreview.value ?: viewModel.previewBitmap.value
                }
                if (bitmap != null) {
                    val maxDisplay = 800
                    val displayBitmap = if (bitmap.width > maxDisplay || bitmap.height > maxDisplay) {
                        val scale = maxDisplay.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat()
                        val matrix = Matrix().apply { postScale(scale, scale) }
                        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true) ?: bitmap
                    } else {
                        bitmap
                    }
                    binding.ivPreview.setImageBitmap(displayBitmap)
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
            android.widget.Toast.makeText(requireContext(), "Diputar 90°", android.widget.Toast.LENGTH_SHORT).show()
        }

        binding.btnCrop.setOnClickListener {
            isCropMode = !isCropMode
            binding.cropOverlay.visibility = if (isCropMode) View.VISIBLE else View.GONE
            
            // Visual feedback for crop mode
            if (isCropMode) {
                binding.btnCrop.setText("Selesai Potong")
                binding.btnCrop.setIconResource(R.drawable.ic_check)
                binding.btnCrop.setBackgroundTintList(
                    androidx.core.content.ContextCompat.getColorStateList(requireContext(), R.color.fresh_teal)
                )
                binding.btnCrop.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.white))
                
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
                
                android.widget.Toast.makeText(requireContext(), "Geser sudut untuk mengatur crop", android.widget.Toast.LENGTH_SHORT).show()
            } else {
                binding.btnCrop.setText("Potong")
                binding.btnCrop.setIconResource(R.drawable.ic_crop)
                binding.btnCrop.setBackgroundTintList(
                    androidx.core.content.ContextCompat.getColorStateList(requireContext(), R.color.blue_600)
                )
                binding.btnCrop.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.white))
                
                // Exit crop mode: back to filtered view
                viewModel.setShowOriginal(false)
                android.widget.Toast.makeText(requireContext(), "Crop diterapkan", android.widget.Toast.LENGTH_SHORT).show()
            }
        }

        // Filter RecyclerView (CamScanner style with preview thumbnails)
        // Use AtomicReference to hold adapter reference across closures
        val filterAdapterRef = AtomicReference<FilterAdapter?>(null)
        
        // Overlay tracking fields
        var filterOverlayShownAt = 0L
        var filterOverlayBase: Bitmap? = null
        var filterOverlayJob: Job? = null
        
        // Function to show filter scanning animation
        fun showFilterScanningAnimation(filter: ScanFilter) {
            // Capture the current processedPreview as overlay base
            filterOverlayBase = viewModel.processedPreview.value
            filterOverlayShownAt = SystemClock.uptimeMillis()
            
            binding.filterScanningOverlay.visibility = View.VISIBLE
            binding.tvFilterScanningText.text = "Menerapkan $filter..."
            
            // Cancel any existing fallback job
            filterOverlayJob?.cancel()
            
            // Fallback: hide overlay after 1500ms max
            filterOverlayJob = lifecycleScope.launch {
                delay(1500)
                if (binding.filterScanningOverlay.visibility == View.VISIBLE) {
                    binding.filterScanningOverlay.visibility = View.GONE
                }
            }
        }
        
        // Hide overlay when new processedPreview arrives (different from base, min 350ms visible)
        lifecycleScope.launch {
            viewModel.processedPreview.collect { processed ->
                if (processed != null && filterOverlayBase !== processed && 
                    binding.filterScanningOverlay.visibility == View.VISIBLE) {
                    val elapsed = SystemClock.uptimeMillis() - filterOverlayShownAt
                    if (elapsed >= 350) {
                        binding.filterScanningOverlay.visibility = View.GONE
                        filterOverlayJob?.cancel()
                    }
                }
            }
        }

        // Single collector for previewBitmap - handles both adapter creation and thumbnail regeneration
        lifecycleScope.launch {
            viewModel.previewBitmap.collect { bitmap ->
                if (bitmap != null) {
                    val currentAdapter = filterAdapterRef.get()
                    if (currentAdapter == null) {
                        // First time bitmap is available - create adapter
                        val adapter = FilterAdapter(lifecycleScope, bitmap) { filter ->
                            // Always exit original view when selecting a filter
                            if (viewModel.showOriginal.value) {
                                viewModel.setShowOriginal(false)
                            }
                            showFilterScanningAnimation(filter)
                            viewModel.setFilter(filter)
                        }
                        binding.rvFilters.adapter = adapter
                        adapter.updateSelectedFilter(viewModel.filter.value)
                        filterAdapterRef.set(adapter)
                    } else {
                        // Recreate adapter with new source bitmap (after crop/rotate)
                        val newAdapter = FilterAdapter(lifecycleScope, bitmap) { filter ->
                            if (viewModel.showOriginal.value) {
                                viewModel.setShowOriginal(false)
                            }
                            showFilterScanningAnimation(filter)
                            viewModel.setFilter(filter)
                        }
                        newAdapter.updateSelectedFilter(viewModel.filter.value)
                        binding.rvFilters.adapter = newAdapter
                        filterAdapterRef.set(newAdapter)
                    }
                }
            }
        }

        // Update selected filter in adapter when ViewModel filter changes
        lifecycleScope.launch {
            viewModel.filter.collect { currentFilter ->
                filterAdapterRef.get()?.updateSelectedFilter(currentFilter)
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
            viewModel.setFilter(ScanFilter.HITAM_PUTIH)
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