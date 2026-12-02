package com.example.athenix_apps.ui.edit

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
import com.example.athenix_apps.databinding.FragmentEditBinding
import com.example.athenix_apps.scan.ScanFilter
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class EditFragment : Fragment() {

    private var _binding: FragmentEditBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ScanViewModel by activityViewModels()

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
                    R.id.btnSegmentAsli -> viewModel.setShowOriginal(true)
                    R.id.btnSegmentHasil -> viewModel.setShowOriginal(false)
                }
            }
        }

        // Observe showOriginal to update segmented switch
        lifecycleScope.launch {
            viewModel.showOriginal.collect { showOrig ->
                binding.segmentedSwitch.check(if (showOrig) R.id.btnSegmentAsli else R.id.btnSegmentHasil)
            }
        }

        // Preview ImageView - observe previewBitmap and processedPreview
        lifecycleScope.launch {
            viewModel.previewBitmap.collect { bitmap ->
                if (bitmap != null) {
                    binding.ivPreview.setImageBitmap(bitmap)
                }
            }
        }

        lifecycleScope.launch {
            viewModel.processedPreview.collect { bitmap ->
                if (bitmap != null) {
                    binding.ivPreview.setImageBitmap(bitmap)
                }
            }
        }

        // Observe showOriginal to toggle crop overlay visibility
        lifecycleScope.launch {
            viewModel.showOriginal.collect { showOrig ->
                binding.cropOverlay.visibility = if (showOrig) View.VISIBLE else View.GONE
                binding.ivPreview.setImageBitmap(if (showOrig) viewModel.previewBitmap.value else viewModel.processedPreview.value)
            }
        }

        // Observe corners for crop overlay
        lifecycleScope.launch {
            viewModel.corners.collect { corners ->
                binding.cropOverlay.setCorners(corners)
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
            // Reset corners to default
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

        // Filter chips
        val filterChips = listOf(
            binding.chipBw to ScanFilter.HITAM_PUTIH,
            binding.chipGray to ScanFilter.GRAYSCALE,
            binding.chipSharp to ScanFilter.WARNA_TAJAM,
            binding.chipMagic to ScanFilter.MAGIC_COLOR,
            binding.chipMagicWeak to ScanFilter.MAGIC_WEAK,
            binding.chipBlackboard to ScanFilter.BLACKBOARD,
            binding.chipBlackboardReverse to ScanFilter.BLACKBOARD_REVERSE,
            binding.chipEconomy to ScanFilter.ECONOMY,
            binding.chipOriginal to ScanFilter.ASLI
        )

        lifecycleScope.launch {
            viewModel.filter.collect { currentFilter ->
                filterChips.forEach { (chip, filter) ->
                    chip.isChecked = (filter == currentFilter)
                }
            }
        }

        filterChips.forEach { (chip, filter) ->
            chip.setOnClickListener {
                viewModel.setFilter(filter)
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