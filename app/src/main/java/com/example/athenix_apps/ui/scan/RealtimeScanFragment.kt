package com.example.athenix_apps.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.example.athenix_apps.R
import com.example.athenix_apps.ScanViewModel
import com.example.athenix_apps.databinding.FragmentRealtimeScanBinding
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class RealtimeScanFragment : Fragment() {

    private var _binding: FragmentRealtimeScanBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ScanViewModel by activityViewModels()
    private var imageCapture: ImageCapture? = null
    private lateinit var cameraExecutor: ExecutorService

    private val requestCameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startCamera()
            } else {
                Toast.makeText(requireContext(), R.string.realtime_permission_denied, Toast.LENGTH_SHORT).show()
                findNavController().navigateUp()
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRealtimeScanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setFullscreen(true)
        cameraExecutor = Executors.newSingleThreadExecutor()

        binding.btnCloseRealtime.setOnClickListener {
            findNavController().navigateUp()
        }
        binding.btnCapture.setOnClickListener {
            takePhoto()
        }

        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            requestCameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext())
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(binding.previewView.surfaceProvider)
            }
            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(viewLifecycleOwner, cameraSelector, preview, imageCapture)
            } catch (e: Exception) {
                Toast.makeText(requireContext(), R.string.realtime_capture_failed, Toast.LENGTH_SHORT).show()
                findNavController().navigateUp()
            }
        }, ContextCompat.getMainExecutor(requireContext()))
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        val photoFile = File(requireActivity().cacheDir, "realtime_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
        capture.takePicture(
            outputOptions,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val uri = FileProvider.getUriForFile(
                        requireContext(),
                        "${requireContext().packageName}.fileprovider",
                        photoFile
                    )
                    viewModel.onImageChosen(uri)
                    viewModel.onContinueFromPicker()
                    viewModel.markPendingOpenCrop()
                    requireMainThreadNavigate()
                }

                override fun onError(exception: ImageCaptureException) {
                    requireActivity().runOnUiThread {
                        if (_binding != null) {
                            Toast.makeText(requireContext(), R.string.realtime_capture_failed, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        )
    }

    private fun requireMainThreadNavigate() {
        requireActivity().runOnUiThread {
            if (_binding != null) {
                findNavController().navigate(R.id.action_realtimeScanFragment_to_editFragment)
            }
        }
    }

    /** Immersive fullscreen while realtime scanning; restored on exit. */
    private fun setFullscreen(fullscreen: Boolean) {
        val window = requireActivity().window
        WindowCompat.setDecorFitsSystemWindows(window, !fullscreen)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (fullscreen) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onDestroyView() {
        setFullscreen(false)
        super.onDestroyView()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
        _binding = null
    }
}
