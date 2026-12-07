package com.example.athenix_apps.ui.scan

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ScanFragment : Fragment() {

    private var _binding: FragmentScanBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ScanViewModel by activityViewModels()
    private var photoFile: File? = null
    private var photoUri: Uri? = null

    companion object {
        private const val TAG = "ScanFragment"
        private const val REQUEST_CAMERA = 1001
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

        // Hide step indicator
        binding.stepIndicator.visibility = View.GONE

        // Check if image already selected from gallery (via ViewModel)
        if (viewModel.selectedUri.value != null) {
            // Image already chosen from gallery, show scanning animation then process
            showScanningAndProcess()
        } else {
            // No image yet, launch camera
            openCamera()
        }
    }

    private fun showScanningAndProcess() {
        // Show scanning overlay
        binding.scanningOverlay.visibility = View.VISIBLE
        binding.cameraPreviewContainer.visibility = View.GONE
        
        // Process image immediately, then wait for completion
        val uri = viewModel.selectedUri.value
        uri?.let {
            viewModel.onImageChosen(it)
            viewModel.onContinueFromPicker()
            
            // Wait for image processing to complete, then navigate
            lifecycleScope.launch {
                // Wait minimum 1.5s for scanning animation feel
                delay(1500)
                
                // Wait for processing to complete
                viewModel.imageProcessingComplete.collect { complete ->
                    if (complete) {
                        binding.scanningOverlay.visibility = View.GONE
                        findNavController().navigate(R.id.action_scanFragment_to_editFragment)
                    }
                }
            }
        }
    }

    private fun openCamera() {
        if (requireContext().checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchCameraIntent()
        } else {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), 100)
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

            // Build explicit camera intent with FULL URI permissions
            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, photoUri)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            // Grant URI permission to all camera apps explicitly (MIUI workaround)
            val cameraApps = requireActivity().packageManager.queryIntentActivities(intent, 0)
            for (resolveInfo in cameraApps) {
                val packageName = resolveInfo.activityInfo.packageName
                requireActivity().grantUriPermission(
                    packageName,
                    photoUri,
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                Log.d(TAG, "Granted URI permission to $packageName")
            }

            if (cameraApps.isNotEmpty()) {
                Log.d(TAG, "Launching camera with URI: $photoUri")
                // Use classic startActivityForResult - more reliable on MIUI
                startActivityForResult(intent, REQUEST_CAMERA)
            } else {
                Log.e(TAG, "No camera app found")
                Toast.makeText(requireContext(), "Tidak ada aplikasi kamera", Toast.LENGTH_SHORT).show()
                findNavController().navigateUp()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Camera launch failed", e)
            e.printStackTrace()
            Toast.makeText(requireContext(), "Gagal membuka kamera: ${e.message}", Toast.LENGTH_SHORT).show()
            findNavController().navigateUp()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        Log.d(TAG, "onActivityResult: requestCode=$requestCode, resultCode=$resultCode")

        if (requestCode == REQUEST_CAMERA) {
            if (resultCode == Activity.RESULT_OK) {
                // Verify the photo file actually exists and has content
                val file = photoFile
                if (file != null && file.exists() && file.length() > 0) {
                    Log.d(TAG, "Photo captured: ${file.length()} bytes")
                    photoUri?.let {
                        viewModel.onImageChosen(it)
                        // Show scanning animation then process
                        showScanningAndProcess()
                    }
                } else {
                    Log.e(TAG, "Photo file missing or empty: ${file?.absolutePath}")
                    Toast.makeText(requireContext(), "Foto gagal disimpan", Toast.LENGTH_SHORT).show()
                    findNavController().navigateUp()
                }
            } else {
                Log.d(TAG, "Camera cancelled by user")
                findNavController().navigateUp()
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                launchCameraIntent()
            } else {
                // Permission denied, go back
                Toast.makeText(requireContext(), "Izin kamera ditolak", Toast.LENGTH_SHORT).show()
                findNavController().navigateUp()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}