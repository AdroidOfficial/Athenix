package com.example.athenix_apps.ui.pilih

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import com.example.athenix_apps.R
import com.example.athenix_apps.ScanViewModel
import com.example.athenix_apps.databinding.FragmentPilihGambarBinding
import com.example.athenix_apps.ui.adapter.PhotoAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class PilihGambarFragment : Fragment() {

    private var _binding: FragmentPilihGambarBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ScanViewModel by activityViewModels()

    private val photoAdapter = PhotoAdapter()

    // Permission launcher
    private val requestPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            loadPhotos()
        } else {
            showPermissionDenied()
        }
    }

    // System gallery picker fallback - using StartActivityForResult with Intent.ACTION_PICK
    private val pickFromGallery = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                viewModel.onImageChosen(uri)
                viewModel.onContinueFromPicker()
                // Wait for image processing to complete before navigating
                lifecycleScope.launch {
                    viewModel.imageProcessingComplete.collect { completed ->
                        if (completed && viewModel.previewBitmap.value != null) {
                            findNavController().navigate(R.id.action_pilihGambarFragment_to_editFragment)
                        }
                    }
                }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPilihGambarBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Toolbar
        binding.toolbar.title = getString(R.string.pilih_title)
        binding.toolbar.setNavigationOnClickListener {
            findNavController().navigateUp()
        }

        // Step indicator
        binding.stepIndicator.setCurrent(1)

        // RecyclerView 3 columns
        binding.rvPhotos.layoutManager = GridLayoutManager(requireContext(), 3)
        binding.rvPhotos.adapter = photoAdapter

        // Lanjutkan button
        binding.btnLanjutkan.setOnClickListener {
            photoAdapter.currentSelectedUri?.let { uri ->
                viewModel.onImageChosen(uri)
                viewModel.onContinueFromPicker()
                // Wait for image processing to complete before navigating
                lifecycleScope.launch {
                    viewModel.imageProcessingComplete.collect { completed ->
                        if (completed && viewModel.previewBitmap.value != null) {
                            findNavController().navigate(R.id.action_pilihGambarFragment_to_editFragment)
                        }
                    }
                }
            }
        }

        // Buka galeri sistem button
        binding.btnBukaGaleri.setOnClickListener {
            val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            pickFromGallery.launch(intent)
        }

        // Observe selected photo
        photoAdapter.onSelectionChanged = { uri ->
            binding.btnLanjutkan.isEnabled = uri != null
        }

        // Load photos
        checkPermissionAndLoad()
    }

    private fun checkPermissionAndLoad() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (requireContext().checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED) {
                loadPhotos()
            } else {
                requestPermission.launch(Manifest.permission.READ_MEDIA_IMAGES)
            }
        } else {
            if (requireContext().checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
                loadPhotos()
            } else {
                requestPermission.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
    }

    private fun loadPhotos() {
        binding.progressBar.visibility = View.VISIBLE
        binding.rvPhotos.visibility = View.GONE
        binding.emptyStateContainer.visibility = View.GONE
        binding.permissionDeniedContainer.visibility = View.GONE

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.selectedUri.collect { uri ->
                    // Update selection in adapter
                    photoAdapter.updateSelectedUri(uri)
                }
            }
        }

        // Query MediaStore on IO thread
        lifecycleScope.launch(Dispatchers.IO) {
            val photos = queryPhotos()
            requireActivity().runOnUiThread {
                binding.progressBar.visibility = View.GONE
                if (photos.isEmpty()) {
                    binding.rvPhotos.visibility = View.GONE
                    binding.emptyStateContainer.visibility = View.VISIBLE
                    
                    // Find views in empty state container
                    val emptyTitle = binding.emptyStateContainer.findViewById<android.widget.TextView>(R.id.emptyTitle)
                    val emptyActionButton = binding.emptyStateContainer.findViewById<com.google.android.material.button.MaterialButton>(R.id.emptyActionButton)
                    
                    emptyTitle.text = getString(R.string.pilih_empty_title)
                    emptyActionButton.text = getString(R.string.pilih_open_gallery)
                    emptyActionButton.visibility = View.VISIBLE
                    emptyActionButton.setOnClickListener {
                        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                        pickFromGallery.launch(intent)
                    }
                } else {
                    binding.rvPhotos.visibility = View.VISIBLE
                    photoAdapter.submitList(photos)
                }
            }
        }
    }

    private fun showPermissionDenied() {
        binding.progressBar.visibility = View.GONE
        binding.rvPhotos.visibility = View.GONE
        binding.emptyStateContainer.visibility = View.GONE
        binding.permissionDeniedContainer.visibility = View.VISIBLE
        
        // Find views in permission denied container
        val errorMessage = binding.permissionDeniedContainer.findViewById<android.widget.TextView>(R.id.errorMessage)
        val errorPrimaryAction = binding.permissionDeniedContainer.findViewById<com.google.android.material.button.MaterialButton>(R.id.errorPrimaryAction)
        val errorSecondaryAction = binding.permissionDeniedContainer.findViewById<com.google.android.material.button.MaterialButton>(R.id.errorSecondaryAction)
        
        errorMessage.text = getString(R.string.pilih_permission_denied)
        errorPrimaryAction.apply {
            text = getString(R.string.pilih_allow_access)
            setOnClickListener { checkPermissionAndLoad() }
        }
        errorSecondaryAction.apply {
            text = getString(R.string.pilih_open_settings)
            visibility = View.VISIBLE
            setOnClickListener {
                val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", requireContext().packageName, null)
                }
                startActivity(intent)
            }
        }
    }

    private fun queryPhotos(): List<PhotoItem> {
        val resolver = requireContext().contentResolver
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED
        )
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

        val cursor = resolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            sortOrder
        )

        android.util.Log.d("PilihGambar", "MediaStore query cursor: ${if (cursor != null) "not null, count=${cursor.count}" else "null"}")

        val photos = mutableListOf<PhotoItem>()
        cursor?.use {
            val idCol = it.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameCol = it.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val dateCol = it.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)

            var count = 0
            while (it.moveToNext() && count < 300) {
                val id = it.getLong(idCol)
                val name = it.getString(nameCol) ?: "image.jpg"
                val dateAdded = it.getLong(dateCol)
                val uri = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id.toString())
                photos.add(PhotoItem(uri, name, dateAdded))
                count++
            }
        }
        return photos
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}