package com.example.athenix_apps.ui.beranda

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.athenix_apps.R
import com.example.athenix_apps.ScanViewModel
import com.example.athenix_apps.data.HistoryItem
import com.example.athenix_apps.databinding.FragmentBerandaBinding
import com.example.athenix_apps.scan.DocumentScannerHelper
import com.example.athenix_apps.scan.ImageProcessor
import com.example.athenix_apps.ui.adapter.HistoryAdapter
import java.io.File
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class BerandaFragment : Fragment() {

    private var _binding: FragmentBerandaBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ScanViewModel by activityViewModels()

    private val historyAdapter = HistoryAdapter { item: HistoryItem ->
        openPdf(item)
    }

    // Gallery picker - direct from Beranda with auto-crop
    private val pickFromGallery = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                processSelectedImage(uri)
            }
        }
    }

    private fun processSelectedImage(uri: android.net.Uri) {
        lifecycleScope.launch {
            try {
                // Show loading state
                binding.btnPilihGambar.isEnabled = false
                
                // Load full bitmap
                val bitmap = ImageProcessor.loadBitmap(requireContext(), uri, 3000)
                
                // Auto-crop with ML Kit Document Scanner
                val croppedBitmap = DocumentScannerHelper.scanAndCrop(requireContext(), bitmap)
                
                val finalBitmap = croppedBitmap ?: bitmap
                
                // Save cropped bitmap to temp file
                val tempFile = File(requireContext().cacheDir, "scan_cropped_${System.currentTimeMillis()}.jpg")
                tempFile.outputStream().use { out ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
                
                val finalUri = androidx.core.content.FileProvider.getUriForFile(
                    requireContext(),
                    "${requireContext().packageName}.fileprovider",
                    tempFile
                )
                
                viewModel.onImageChosen(finalUri)
                viewModel.onContinueFromPicker()
                findNavController().navigate(R.id.action_berandaFragment_to_editFragment)
                
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(requireContext(), "Gagal memproses gambar: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                binding.btnPilihGambar.isEnabled = true
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBerandaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Toolbar
        binding.toolbar.setNavigationOnClickListener {
            requireActivity().finish()
        }

        // Hero card button - langsung buka galeri
        binding.btnPilihGambar.setOnClickListener {
            val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            pickFromGallery.launch(intent)
        }

        // Lihat Semua -> Riwayat
        binding.tvLihatSemua.setOnClickListener {
            findNavController().navigate(R.id.action_berandaFragment_to_riwayatFragment)
        }

        // RecyclerView
        binding.rvRiwayat.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRiwayat.adapter = historyAdapter

        // Observe history (LiveData)
        viewModel.history.observe(viewLifecycleOwner) { items ->
            updateHistoryUi(items)
        }
    }

    private fun updateHistoryUi(items: List<HistoryItem>) {
        if (items.isEmpty()) {
            binding.rvRiwayat.visibility = View.GONE
            binding.tvLihatSemua.visibility = View.GONE
            binding.emptyState.visibility = View.VISIBLE
            binding.emptyTitle.text = getString(R.string.beranda_empty_title)
            binding.emptyMessage.text = getString(R.string.beranda_empty_message)
            binding.emptyActionButton.visibility = View.GONE
        } else {
            binding.emptyState.visibility = View.GONE
            binding.rvRiwayat.visibility = View.VISIBLE
            binding.tvLihatSemua.visibility = View.VISIBLE

            // First item gets large variant, rest normal
            val displayItems = items.take(3)
            historyAdapter.submitList(displayItems)
        }
    }

    private fun openPdf(item: HistoryItem) {
        val uri = android.net.Uri.parse(item.pdfUri)
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            com.google.android.material.snackbar.Snackbar.make(
                binding.root,
                R.string.hasil_no_pdf_app,
                com.google.android.material.snackbar.Snackbar.LENGTH_SHORT
            ).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}