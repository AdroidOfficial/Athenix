package com.example.athenix_apps.ui.hasil

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.athenix_apps.R
import com.example.athenix_apps.ScanViewModel
import com.example.athenix_apps.databinding.FragmentHasilBinding
import com.example.athenix_apps.scan.PdfExporter
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class HasilFragment : Fragment() {

    private var _binding: FragmentHasilBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ScanViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHasilBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Step indicator
        binding.stepIndicator.setCurrent(3)

        // System back button -> Beranda (not Proses)
        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                findNavController().navigate(R.id.action_hasilFragment_to_berandaFragment)
                viewModel.resetForNewScan()
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, callback)

        // Observe export state
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.exportState.collect { state ->
                if (state is ScanViewModel.ExportState.Success) {
                    // Update UI with success data
                    binding.ivPagePreview.setImageBitmap(state.pagePreview)
                    binding.etFileName.setText(state.pdfFileName)
                    binding.etFileName.setSelection(state.pdfFileName.lastIndexOf('.'))
                    viewModel.setPdfFileName(state.pdfFileName)
                }
            }
        }

        // File name editing
        binding.etFileName.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val text = s.toString()
                if (text != viewModel.pdfFileName.value) {
                    viewModel.setPdfFileName(text)
                }
            }
        })

        // Simpan Nama button - actually rename the file in MediaStore + history
        binding.btnSimpanNama.setOnClickListener {
            val newName = binding.etFileName.text?.toString().orEmpty()
            viewModel.renamePdf(newName) { success ->
                if (_binding == null) return@renamePdf
                val base = PdfExporter.sanitizeFileName(newName)
                val effective = if (base.endsWith(".pdf", true)) base else "$base.pdf"
                val msg = when {
                    effective.length <= 4 -> R.string.hasil_name_invalid
                    success -> {
                        binding.etFileName.setText(effective)
                        R.string.hasil_name_saved
                    }
                    else -> R.string.hasil_name_save_failed
                }
                Snackbar.make(binding.root, msg, Snackbar.LENGTH_SHORT).show()
            }
        }

        // Buka PDF button
        binding.btnBukaPdf.setOnClickListener {
            val currentState = viewModel.exportState.value
            if (currentState is ScanViewModel.ExportState.Success) {
                openPdf(currentState.pdfUri)
            }
        }

        // Bagikan button
        binding.btnBagikan.setOnClickListener {
            val currentState = viewModel.exportState.value
            if (currentState is ScanViewModel.ExportState.Success) {
                sharePdf(currentState.pdfUri)
            }
        }

        // Scan Gambar Lain button
        binding.btnScanLain.setOnClickListener {
            viewModel.resetForNewScan()
            findNavController().navigate(R.id.action_hasilFragment_to_berandaFragment)
        }
    }

    private fun openPdf(pdfUri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(pdfUri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            Snackbar.make(binding.root, R.string.hasil_no_pdf_app, Snackbar.LENGTH_SHORT).show()
        }
    }

    private fun sharePdf(pdfUri: Uri) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, pdfUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, getString(R.string.hasil_share_chooser))
        try {
            startActivity(chooser)
        } catch (e: android.content.ActivityNotFoundException) {
            Snackbar.make(binding.root, "Tidak ada aplikasi untuk berbagi", Snackbar.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}