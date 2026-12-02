package com.example.athenix_apps.ui.scan

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.athenix_apps.R
import com.example.athenix_apps.ScanViewModel
import com.example.athenix_apps.databinding.FragmentScanBinding
import com.example.athenix_apps.scan.DocumentScannerHelper
import com.example.athenix_apps.scan.ImageProcessor
import java.io.File
import kotlinx.coroutines.launch

class ScanFragment : Fragment() {

    private var _binding: FragmentScanBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ScanViewModel by activityViewModels()
    private var photoFile: File? = null
    private var photoUri: Uri? = null

    // Camera intent - using TakePicture contract with a file URI from FileProvider
    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && photoUri != null) {
            // Load bitmap, auto-crop, then navigate to edit
            processCapturedImage(photoUri!!)
        } else {
            // User cancelled camera or failed, go back to beranda
            findNavController().navigateUp()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentScanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // Hide step indicator since we go straight to camera
        binding.stepIndicator.visibility = View.GONE
        
        // Launch camera immediately
        openCamera()
    }

    private fun openCamera() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (requireContext().checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                launchCameraIntent()
            } else {
                requestPermissions(arrayOf(Manifest.permission.CAMERA), 100)
            }
        } else {
            if (requireContext().checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                launchCameraIntent()
            } else {
                requestPermissions(arrayOf(Manifest.permission.CAMERA), 100)
            }
        }
    }

    private fun launchCameraIntent() {
        try {
            // Create a temporary file for the camera to save to
            photoFile = File(requireActivity().cacheDir, "scan_${System.currentTimeMillis()}.jpg")
            photoUri = FileProvider.getUriForFile(
                requireContext(),
                "${requireContext().packageName}.fileprovider",
                photoFile!!
            )

            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, photoUri)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            if (intent.resolveActivity(requireActivity().packageManager) != null) {
                takePicture.launch(photoUri!!)
            } else {
                findNavController().navigateUp()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            findNavController().navigateUp()
        }
    }

    private fun processCapturedImage(uri: Uri) {
        lifecycleScope.launch {
            try {
                // Show loading
                showLoading(true)
                
                // Load full bitmap
                val bitmap = ImageProcessor.loadBitmap(requireContext(), uri, 3000)
                
                // Auto-crop with ML Kit Document Scanner
                val croppedBitmap = DocumentScannerHelper.scanAndCrop(requireContext(), bitmap)
                
                showLoading(false)
                
                val finalBitmap = croppedBitmap ?: bitmap
                
                // Save cropped bitmap to ViewModel via temporary file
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
                findNavController().navigate(R.id.action_scanFragment_to_editFragment)
                
            } catch (e: Exception) {
                showLoading(false)
                e.printStackTrace()
                Toast.makeText(requireContext(), "Gagal memproses gambar: ${e.message}", Toast.LENGTH_SHORT).show()
                findNavController().navigateUp()
            }
        }
    }

    private fun showLoading(show: Boolean) {
        // Could show a progress indicator here if needed
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                launchCameraIntent()
            } else {
                // Permission denied, go back
                findNavController().navigateUp()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}