package com.example.athenix_apps.ui.proses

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
import com.example.athenix_apps.databinding.FragmentProsesBinding
import com.google.android.material.snackbar.Snackbar
import androidx.activity.OnBackPressedCallback
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class ProsesFragment : Fragment() {

    private var _binding: FragmentProsesBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ScanViewModel by activityViewModels()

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

        // Step indicator
        binding.stepIndicator.setCurrent(3)

        // Disable back button during processing
        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Snackbar.make(binding.root, R.string.proses_wait, Snackbar.LENGTH_SHORT).show()
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, callback)

        // Observe export state
        lifecycleScope.launch {
            viewModel.exportState.collect { state ->
                when (state) {
                    is ScanViewModel.ExportState.Loading -> {
                        binding.loadingContainer.visibility = View.VISIBLE
                        binding.errorContainer.visibility = View.GONE
                        // Start scan line animation
                        binding.scanLine.setAnimate(true)
                    }
                    is ScanViewModel.ExportState.Success -> {
                        binding.scanLine.setAnimate(false)
                        // Navigate to Hasil, pop Proses from back stack
                        findNavController().navigate(R.id.action_prosesFragment_to_hasilFragment)
                    }
                    is ScanViewModel.ExportState.Error -> {
                        binding.scanLine.setAnimate(false)
                        binding.loadingContainer.visibility = View.GONE
                        binding.errorContainer.visibility = View.VISIBLE
                        binding.errorMessage.text = state.message
                        binding.errorPrimaryAction.setOnClickListener {
                            viewModel.exportPdf()
                        }
                        binding.errorSecondaryAction.setOnClickListener {
                            findNavController().navigate(R.id.action_prosesFragment_to_editFragment)
                        }
                    }
                    is ScanViewModel.ExportState.Idle -> {
                        binding.loadingContainer.visibility = View.GONE
                        binding.errorContainer.visibility = View.GONE
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}