package com.example.athenix_apps

import android.app.Application
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.PointF
import android.net.Uri
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.example.athenix_apps.data.AppDatabase
import com.example.athenix_apps.data.HistoryEntity
import com.example.athenix_apps.data.HistoryItem
import com.example.athenix_apps.data.HistoryRepository
import com.example.athenix_apps.scan.DocumentScannerHelper
import com.example.athenix_apps.scan.ImageProcessor
import com.example.athenix_apps.scan.PdfExporter
import com.example.athenix_apps.scan.ScanFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference

class ScanViewModel(application: Application) : AndroidViewModel(application) {

    // Repository
    private val repository = HistoryRepository(AppDatabase.getInstance(application).historyDao())

    // State
    private val _selectedUri = MutableStateFlow<Uri?>(null)
    val selectedUri = _selectedUri.asStateFlow()

    private val _originalFileName = MutableStateFlow<String>("")
    val originalFileName = _originalFileName.asStateFlow()

    private val _accessedAt = MutableStateFlow<Long>(0)
    val accessedAt = _accessedAt.asStateFlow()

    private val _previewBitmap = MutableStateFlow<Bitmap?>(null)
    val previewBitmap = _previewBitmap.asStateFlow()

    private val _corners = MutableStateFlow<List<PointF>>(emptyList())
    val corners = _corners.asStateFlow()

    private val _rotation = MutableStateFlow<Int>(0)
    val rotation = _rotation.asStateFlow()

    private val _filter = MutableStateFlow<ScanFilter>(ScanFilter.GRAYSCALE)
    val filter = _filter.asStateFlow()

    private val _brightness = MutableStateFlow<Float>(1.0f)
    val brightness = _brightness.asStateFlow()

    private val _contrast = MutableStateFlow<Float>(1.0f)
    val contrast = _contrast.asStateFlow()

    private val _showOriginal = MutableStateFlow<Boolean>(false)
    val showOriginal = _showOriginal.asStateFlow()

    private val _processedPreview = MutableStateFlow<Bitmap?>(null)
    val processedPreview = _processedPreview.asStateFlow()

    sealed interface ExportState {
        data object Idle : ExportState
        data object Loading : ExportState
        data class Success(
            val pdfUri: Uri,
            val pdfFileName: String,
            val pagePreview: Bitmap
        ) : ExportState
        data class Error(val message: String) : ExportState
    }

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState = _exportState.asStateFlow()

    private val _pdfFileName = MutableStateFlow<String>("")
    val pdfFileName = _pdfFileName.asStateFlow()

    // History
    val history: LiveData<List<HistoryItem>> = repository.allHistory.asLiveData()
    private val _searchQuery = MutableStateFlow<String>("")
    val searchQuery = _searchQuery.asStateFlow()

    // Debounce job reference for slider changes
    private val debounceJobRef = AtomicReference<Job?>(null)

    fun onImageChosen(uri: Uri) {
        _selectedUri.value = uri
        _rotation.value = 0
        _filter.value = ScanFilter.GRAYSCALE
        _brightness.value = 1.0f
        _contrast.value = 1.0f
        _showOriginal.value = false
        _corners.value = emptyList()

        // Load preview bitmap
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val displayName = ImageProcessor.queryDisplayName(getApplication(), uri)
                _originalFileName.value = displayName

                val bitmap = ImageProcessor.loadBitmap(getApplication(), uri, 1280)
                
                // Auto-crop document detection
                val croppedBitmap = DocumentScannerHelper.scanAndCrop(getApplication(), bitmap)
                val finalBitmap = croppedBitmap ?: bitmap
                _previewBitmap.value = finalBitmap

                // Set default corners (inset from edges)
                val w = finalBitmap.width.toFloat()
                val h = finalBitmap.height.toFloat()
                val inset = 20f
                _corners.value = listOf(
                    PointF(inset, inset),
                    PointF(w - inset, inset),
                    PointF(w - inset, h - inset),
                    PointF(inset, h - inset)
                )
            } catch (e: Exception) {
                _previewBitmap.value = null
            }
        }
    }

    fun onContinueFromPicker() {
        _accessedAt.value = System.currentTimeMillis()
    }

    fun updateCorners(newCorners: List<PointF>) {
        _corners.value = newCorners
    }

    fun rotate() {
        _rotation.value = (_rotation.value + 90) % 360
    }

    fun setFilter(newFilter: ScanFilter) {
        _filter.value = newFilter
    }

    fun setBrightness(value: Float) {
        _brightness.value = value.coerceIn(0.5f, 1.5f)
        debouncePreview()
    }

    fun setContrast(value: Float) {
        _contrast.value = value.coerceIn(0.5f, 2.0f)
        debouncePreview()
    }

    fun toggleOriginal() {
        _showOriginal.value = !_showOriginal.value
    }

    fun setShowOriginal(value: Boolean) {
        _showOriginal.value = value
    }

    fun setRotation(value: Int) {
        _rotation.value = value
    }

    private fun debouncePreview() {
        val oldJob = debounceJobRef.getAndSet(null)
        oldJob?.cancel()

        val newJob = viewModelScope.launch(Dispatchers.Default) {
            delay(150)
            // The preview pipeline will automatically pick up the new values
        }
        debounceJobRef.set(newJob)
    }

    // Combine preview with settings for live preview using nested combine (max 5 flows per combine)
    private val combined1 = combine(previewBitmap, corners, rotation, filter) { bitmap, corners, rotation, filter ->
        PreviewParams(bitmap, corners, rotation, filter, 1.0f, 1.0f, false)
    }
    private val combined2 = combine(combined1, brightness, contrast, showOriginal) { params, brightness, contrast, showOriginal ->
        params.copy(brightness = brightness, contrast = contrast, showOriginal = showOriginal)
    }

    private val previewPipeline = combined2
        .distinctUntilChanged()
        .onEach { params ->
            if (params.bitmap != null) {
                generatePreview(params)
            } else {
                _processedPreview.value = null
            }
        }
        .launchIn(viewModelScope)

    private data class PreviewParams(
        val bitmap: Bitmap?,
        val corners: List<PointF>,
        val rotation: Int,
        val filter: ScanFilter,
        val brightness: Float = 1.0f,
        val contrast: Float = 1.0f,
        val showOriginal: Boolean = false
    )

    private fun generatePreview(params: PreviewParams) {
        viewModelScope.launch(Dispatchers.Default) {
            try {
                var workingBitmap = params.bitmap!!

                // Apply rotation
                if (params.rotation != 0) {
                    workingBitmap = ImageProcessor.rotate(workingBitmap, params.rotation)
                }

                // Apply perspective correction if we have corners
                if (!params.showOriginal && params.corners.size == 4) {
                    workingBitmap = ImageProcessor.flattenDocument(workingBitmap, params.corners)
                }

                // Apply filter
                if (!params.showOriginal) {
                    workingBitmap = ImageProcessor.applyFilter(workingBitmap, params.filter, params.brightness, params.contrast)
                } else {
                    // For original view, just apply brightness/contrast
                    workingBitmap = ImageProcessor.applyFilter(workingBitmap, ScanFilter.ASLI, params.brightness, params.contrast)
                }

                _processedPreview.value = workingBitmap
            } catch (e: Exception) {
                _processedPreview.value = params.bitmap
            }
        }
    }

    fun exportPdf() {
        _exportState.value = ExportState.Loading

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val originalBitmap = _previewBitmap.value
                    ?: throw IllegalStateException("No preview bitmap")

                val corners = _corners.value
                val rotation = _rotation.value
                val filter = _filter.value
                val brightness = _brightness.value
                val contrast = _contrast.value
                val showOriginal = _showOriginal.value

                // Load full resolution bitmap (3000px max side)
                val fullBitmap = ImageProcessor.loadBitmap(getApplication(), _selectedUri.value!!, 3000)

                var processedBitmap = fullBitmap

                // Apply same pipeline
                if (rotation != 0) {
                    processedBitmap = ImageProcessor.rotate(processedBitmap, rotation)
                }

                if (!showOriginal && corners.size == 4) {
                    processedBitmap = ImageProcessor.flattenDocument(processedBitmap, corners)
                }

                if (!showOriginal) {
                    processedBitmap = ImageProcessor.applyFilter(processedBitmap, filter, brightness, contrast)
                } else {
                    processedBitmap = ImageProcessor.applyFilter(processedBitmap, ScanFilter.ASLI, brightness, contrast)
                }

                // Generate PDF file name
                val pdfFileName = PdfExporter.generateFileName()
                _pdfFileName.value = pdfFileName

                // Export PDF
                val pdfUri = PdfExporter.export(getApplication(), processedBitmap, pdfFileName)

                // Create page preview for result screen
                val pagePreview = ImageProcessor.makeThumbnail(processedBitmap, 300)

                // Save thumbnail for history
                val thumbnailPath = ImageProcessor.saveThumbnail(getApplication(), pagePreview)

                // Save to history
                val historyEntity = HistoryEntity(
                    originalFileName = _originalFileName.value,
                    accessedAt = _accessedAt.value,
                    pdfFileName = pdfFileName,
                    pdfUri = pdfUri.toString(),
                    thumbnailPath = thumbnailPath
                )
                repository.insert(historyEntity)

                _exportState.value = ExportState.Success(pdfUri, pdfFileName, pagePreview)
            } catch (e: Exception) {
                val message = when (e) {
                    is IllegalStateException -> "Gambar tidak valid"
                    is IOException -> "Gagal menyimpan PDF"
                    else -> "PDF gagal dibuat: ${e.message ?: "Error tidak diketahui"}"
                }
                _exportState.value = ExportState.Error(message)
            }
        }
    }

    fun renamePdf(newName: String) {
        val sanitized = PdfExporter.sanitizeFileName(newName)
        if (sanitized.isEmpty() || !sanitized.endsWith(".pdf")) return

        _pdfFileName.value = sanitized

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val currentState = _exportState.value
                if (currentState is ExportState.Success) {
                    val app = getApplication<Application>()
                    val resolver = app.contentResolver
                    val uri: Uri = currentState.pdfUri
                    val values = ContentValues()
                    values.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, sanitized)
                    resolver.update(uri, values, null, null)
                    // ignore return value
                }
            } catch (e: Exception) {
                // Ignore rename errors
            }
        }
    }

    fun setPdfFileName(name: String) {
        _pdfFileName.value = name
    }

    fun resetForNewScan() {
        _selectedUri.value = null
        _originalFileName.value = ""
        _accessedAt.value = 0
        _previewBitmap.value = null
        _corners.value = emptyList()
        _rotation.value = 0
        _filter.value = ScanFilter.GRAYSCALE
        _brightness.value = 1.0f
        _contrast.value = 1.0f
        _showOriginal.value = false
        _processedPreview.value = null
        _exportState.value = ExportState.Idle
        _pdfFileName.value = ""
        _searchQuery.value = ""
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun deleteFromHistory(entity: com.example.athenix_apps.data.HistoryEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.delete(entity)
        }
    }

    fun insertToHistory(entity: com.example.athenix_apps.data.HistoryEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.insert(entity)
        }
    }
}