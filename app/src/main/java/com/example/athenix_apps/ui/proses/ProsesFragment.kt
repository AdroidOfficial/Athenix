package com.example.athenix_apps.ui.proses

import android.graphics.Bitmap
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.athenix_apps.R
import com.example.athenix_apps.ScanViewModel
import com.example.athenix_apps.databinding.FragmentProsesBinding
import com.example.athenix_apps.ui.view.ScanLineView
import com.google.android.material.snackbar.Snackbar
import androidx.activity.OnBackPressedCallback
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class ProsesFragment : Fragment() {

    private var _binding: FragmentProsesBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ScanViewModel by activityViewModels()

    // Step views cache
    private lateinit var stepContainers: Array<View>
    private lateinit var stepCircles: Array<View>
    private lateinit var stepNumbers: Array<TextView>
    private lateinit var stepChecks: Array<ImageView>
    private lateinit var stepSpinners: Array<ProgressBar>
    private lateinit var stepTitles: Array<TextView>
    private lateinit var stepSubtitles: Array<TextView>

    private val stepTitlesArray = arrayOf(
        "Memuat gambar",
        "Koreksi perspektif",
        "Menerapkan rotasi",
        "Terapkan filter",
        "Membuat PDF",
        "Menyimpan ke riwayat"
    )

    private val stepSubtitlesArray = arrayOf(
        "Mempersiapkan gambar resolusi penuh",
        "Meratakan sudut dokumen",
        "Memutar gambar sesuai orientasi",
        "Menerapkan filter dan penyesuaian",
        "Menghasilkan file PDF",
        "Menyimpan riwayat dan thumbnail"
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProsesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Step indicator header
        binding.stepIndicator.setCurrent(3)

        // Cache step views (include layouts return their root view via binding)
        cacheStepViews()

        // Disable back button during processing
        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Snackbar.make(binding.root, R.string.proses_wait, Snackbar.LENGTH_SHORT).show()
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, callback)

        // Set initial step states (all pending)
        updateStepStates(0)

        // Observe export state
        lifecycleScope.launch {
            viewModel.exportState.collect { state ->
                when (state) {
                    is ScanViewModel.ExportState.Loading -> {
                        binding.errorContainer.visibility = View.GONE
                        binding.scrollContent.visibility = View.VISIBLE
                        handleLoadingState(state)
                    }
                    is ScanViewModel.ExportState.Success -> {
                        handleSuccessState(state)
                    }
                    is ScanViewModel.ExportState.Error -> {
                        handleErrorState(state)
                    }
                    is ScanViewModel.ExportState.Idle -> {
                        binding.scrollContent.visibility = View.GONE
                        binding.errorContainer.visibility = View.GONE
                    }
                }
            }
        }

        // Observe processedPreview for thumbnail
        lifecycleScope.launch {
            viewModel.processedPreview.collect { bitmap ->
                bitmap?.let { setPreviewThumbnail(it) }
            }
        }
    }

    private fun cacheStepViews() {
        stepContainers = arrayOf(
            binding.step1.root, binding.step2.root, binding.step3.root,
            binding.step4.root, binding.step5.root, binding.step6.root
        )
        stepCircles = stepContainers.map { it.findViewById<View>(R.id.stepCircleBg) }.toTypedArray()
        stepNumbers = stepContainers.map { it.findViewById<TextView>(R.id.tvStepNumber) }.toTypedArray()
        stepChecks = stepContainers.map { it.findViewById<ImageView>(R.id.ivStepCheck) }.toTypedArray()
        stepSpinners = stepContainers.map { it.findViewById<ProgressBar>(R.id.pbStepActive) }.toTypedArray()
        stepTitles = stepContainers.map { it.findViewById<TextView>(R.id.tvStepTitle) }.toTypedArray()
        stepSubtitles = stepContainers.map { it.findViewById<TextView>(R.id.tvStepSubtitle) }.toTypedArray()

        // Set static texts
        for (i in stepTitlesArray.indices) {
            stepTitles[i].text = stepTitlesArray[i]
            stepSubtitles[i].text = stepSubtitlesArray[i]
        }
    }

    private fun handleLoadingState(state: ScanViewModel.ExportState.Loading) {
        val step = state.step.coerceIn(1, 6)
        val totalSteps = state.totalSteps

        // Update overall progress
        val progressPercent = (step * 100 / totalSteps)
        binding.progressBarOverall.progress = progressPercent
        binding.tvProgressPercent.text = "$progressPercent%"
        binding.tvProgressLabel.text = if (step < totalSteps) "Proses pembuatan PDF" else "Menyelesaikan..."
        binding.tvStatusMessage.text = state.message

        // Update step states
        updateStepStates(step)
    }

    private fun updateStepStates(currentStep: Int) {
        for (i in 0 until 6) {
            val stepNum = i + 1
            val circle = stepCircles[i]
            val number = stepNumbers[i]
            val check = stepChecks[i]
            val spinner = stepSpinners[i]

            when {
                stepNum < currentStep -> {
                    // Completed
                    circle.isSelected = true
                    circle.isActivated = false
                    number.visibility = View.GONE
                    check.visibility = View.VISIBLE
                    spinner.visibility = View.GONE
                }
                stepNum == currentStep -> {
                    // Active
                    circle.isSelected = false
                    circle.isActivated = true
                    number.visibility = View.GONE
                    check.visibility = View.GONE
                    spinner.visibility = View.VISIBLE
                }
                else -> {
                    // Pending
                    circle.isSelected = false
                    circle.isActivated = false
                    number.visibility = View.VISIBLE
                    number.text = stepNum.toString()
                    check.visibility = View.GONE
                    spinner.visibility = View.GONE
                }
            }
        }
    }

    private fun setPreviewThumbnail(bitmap: Bitmap) {
        binding.ivProcessPreview.setImageBitmap(bitmap)
        // Start scan line animation
        binding.scanLine.setAnimate(true)
    }

    private fun handleSuccessState(state: ScanViewModel.ExportState.Success) {
        // Mark all steps complete
        updateStepStates(7)
        binding.progressBarOverall.progress = 100
        binding.tvProgressPercent.text = "100%"
        binding.tvProgressLabel.text = "Selesai"
        binding.tvStatusMessage.text = "PDF berhasil dibuat"
        binding.scanLine.setAnimate(false)

        // Navigate to Hasil after brief delay
        binding.root.postDelayed({
            findNavController().navigate(R.id.action_prosesFragment_to_hasilFragment)
        }, 500)
    }

    private fun handleErrorState(state: ScanViewModel.ExportState.Error) {
        binding.scanLine.setAnimate(false)
        binding.scrollContent.visibility = View.GONE
        binding.errorContainer.visibility = View.VISIBLE
        binding.errorMessage.text = state.message

        binding.errorPrimaryAction.setOnClickListener {
            viewModel.exportPdf()
        }
        binding.errorSecondaryAction.setOnClickListener {
            findNavController().navigate(R.id.action_prosesFragment_to_editFragment)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}