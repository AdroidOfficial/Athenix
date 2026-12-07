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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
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

    private val _detectedCorners = MutableStateFlow<Array<PointF>?>(null)
    val detectedCorners = _detectedCorners.asStateFlow()

    private val _rotation = MutableStateFlow<Int>(0)
    val rotation = _rotation.asStateFlow()

    private val _filter = MutableStateFlow<ScanFilter>(ScanFilter.HITAM_PUTIH)
    val filter = _filter.asStateFlow()

    private val _brightness = MutableStateFlow<Float>(1.0f)
    val brightness = _brightness.asStateFlow()

    private val _contrast = MutableStateFlow<Float>(1.0f)
    val contrast = _contrast.asStateFlow()

    private val _showOriginal = MutableStateFlow<Boolean>(false)
    val showOriginal = _showOriginal.asStateFlow()

    private val _pendingOpenCrop = MutableStateFlow<Boolean>(false)
    val pendingOpenCrop = _pendingOpenCrop.asStateFlow()

    fun markPendingOpenCrop() {
        _pendingOpenCrop.value = true
    }

    fun consumePendingOpenCrop() {
        _pendingOpenCrop.value = false
    }

    private val _imageProcessingComplete = MutableStateFlow<Boolean>(false)
    val imageProcessingComplete = _imageProcessingComplete.asStateFlow()

    private val _processedPreview = MutableStateFlow<Bitmap?>(null)
    val processedPreview = _processedPreview.asStateFlow()

    sealed interface ExportState {
        data object Idle : ExportState
        data class Loading(
            val step: Int = 0,
            val totalSteps: Int = 6,
            val message: String = "Memproses..."
        ) : ExportState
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
        _filter.value = ScanFilter.HITAM_PUTIH
        _brightness.value = 1.0f
        _contrast.value = 1.0f
        _showOriginal.value = false
        _corners.value = emptyList()
        _detectedCorners.value = null

        // Load preview bitmap (uncropped) - no OpenCV auto-crop here to avoid slow native processing
        // that can cause app to be killed by system before navigation completes
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val displayName = ImageProcessor.queryDisplayName(getApplication(), uri)
                _originalFileName.value = displayName

                val bitmap = ImageProcessor.loadBitmap(getApplication(), uri, 1280)
                _previewBitmap.value = bitmap

                // Default corners (inset from edges) - auto-crop done manually in EditFragment
                val w = bitmap.width.toFloat()
                val h = bitmap.height.toFloat()
                val inset = 20f
                _corners.value = listOf(
                    PointF(inset, inset),
                    PointF(w - inset, inset),
                    PointF(w - inset, h - inset),
                    PointF(inset, h - inset)
                )
                _detectedCorners.value = null

                // Signal that image processing is complete
                _imageProcessingComplete.value = true
            } catch (e: Exception) {
                _previewBitmap.value = null
                _imageProcessingComplete.value = true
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
        _showOriginal.value = false // Always show processed preview when filter changes
        // Auto-set brightness & contrast based on selected filter
        when (newFilter) {
            ScanFilter.HITAM_PUTIH -> {
                _brightness.value = 1.0f
                _contrast.value = 1.4f
            }
            ScanFilter.GRAYSCALE -> {
                _brightness.value = 1.0f
                _contrast.value = 1.1f
            }
            ScanFilter.WARNA_TAJAM -> {
                _brightness.value = 1.0f
                _contrast.value = 1.2f
            }
            ScanFilter.MAGIC_COLOR -> {
                _brightness.value = 1.05f
                _contrast.value = 1.1f
            }
            ScanFilter.MAGIC_WEAK -> {
                _brightness.value = 1.0f
                _contrast.value = 1.0f
            }
            ScanFilter.BLACKBOARD -> {
                _brightness.value = 0.9f
                _contrast.value = 1.3f
            }
            ScanFilter.BLACKBOARD_REVERSE -> {
                _brightness.value = 1.0f
                _contrast.value = 1.2f
            }
            ScanFilter.ECONOMY -> {
                _brightness.value = 1.0f
                _contrast.value = 0.9f
            }
            ScanFilter.ASLI -> {
                _brightness.value = 1.0f
                _contrast.value = 1.0f
            }
        }
        _brightness.value = _brightness.value
        _contrast.value = _contrast.value
        debouncePreview()
    }

    fun debugFilter() {
        // Debug method to trace filter changes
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
            // Trigger preview regeneration with current values
            val params = PreviewParams(
                _previewBitmap.value,
                _corners.value,
                _rotation.value,
                _filter.value,
                _brightness.value,
                _contrast.value,
                _showOriginal.value
            )
            if (params.bitmap != null) {
                generatePreview(params)
            }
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

    // Cache for flatten+rotate result to avoid recomputation on filter changes
    private data class BaseKey(
        val bitmap: Bitmap,
        val corners: List<PointF>,
        val rotation: Int
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is BaseKey) return false
            // Compare by identity and content properties
            if (bitmap !== other.bitmap) return false
            if (rotation != other.rotation) return false
            if (corners.size != other.corners.size) return false
            for (i in corners.indices) {
                if (corners[i].x != other.corners[i].x || corners[i].y != other.corners[i].y) return false
            }
            return true
        }

        override fun hashCode(): Int {
            var result = System.identityHashCode(bitmap)
            result = 31 * result + rotation
            for (corner in corners) {
                result = 31 * result + corner.x.hashCode() + corner.y.hashCode()
            }
            return result
        }
    }

    private val requestId = AtomicInteger(0)

    private fun generatePreview(params: PreviewParams) {
        // Skip processing entirely when showing original - just use previewBitmap directly
        if (params.showOriginal) {
            return
        }

        val currentRequestId = requestId.incrementAndGet()

        viewModelScope.launch(Dispatchers.Default) {
            // Compute flatten + rotate (always compute fresh to avoid recycled bitmap crash)
            var workingBitmap = params.bitmap!!.copy(Bitmap.Config.ARGB_8888, true)

            // Apply perspective correction FIRST (before rotation)
            if (params.corners.size == 4) {
                workingBitmap = ImageProcessor.flattenDocument(workingBitmap, params.corners)
            }

            // Apply rotation
            if (params.rotation != 0) {
                workingBitmap = ImageProcessor.rotate(workingBitmap, params.rotation)
            }

            // Check if a newer request has superseded this one
            if (requestId.get() != currentRequestId) {
                if (workingBitmap !== params.bitmap) workingBitmap.recycle()
                return@launch
            }

            // baseBitmap should not be null here
            val finalBaseBitmap = workingBitmap
            
            try {
                // Apply filter on the cached base bitmap
                val processedBitmap = ImageProcessor.applyFilter(
                    finalBaseBitmap, params.filter, params.brightness, params.contrast, fastMode = true
                )

                // Check again if still the latest request
                if (requestId.get() != currentRequestId) {
                    if (processedBitmap !== finalBaseBitmap) processedBitmap.recycle()
                    return@launch
                }

                _processedPreview.value = processedBitmap
                // DO NOT recycle old processedPreview - let GC handle it to avoid ImageView crash
            } catch (e: Exception) {
                if (requestId.get() == currentRequestId) {
                    _processedPreview.value = params.bitmap
                }
            }
        }
    }

    fun exportPdf() {
        _exportState.value = ExportState.Loading(step = 0, message = "Menyiapkan...")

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

                // Step 1: Load full resolution bitmap
                _exportState.value = ExportState.Loading(step = 1, message = "Memuat gambar...")
                val fullBitmap = ImageProcessor.loadBitmap(getApplication(), _selectedUri.value!!, 1600)

                // Scale corners from preview (1280) to full (1600) bitmap space
                val scaleX = fullBitmap.width.toFloat() / originalBitmap.width
                val scaleY = fullBitmap.height.toFloat() / originalBitmap.height
                val exportCorners = corners.map { PointF(it.x * scaleX, it.y * scaleY) }

                var processedBitmap = fullBitmap

                // Step 2: Perspective correction
                _exportState.value = ExportState.Loading(step = 2, message = "Koreksi perspektif...")
                if (!showOriginal && exportCorners.size == 4) {
                    processedBitmap = ImageProcessor.flattenDocument(processedBitmap, exportCorners)
                }

                // Step 3: Rotation
                _exportState.value = ExportState.Loading(step = 3, message = "Menerapkan rotasi...")
                if (rotation != 0) {
                    processedBitmap = ImageProcessor.rotate(processedBitmap, rotation)
                }

                // Step 4: Apply filter
                _exportState.value = ExportState.Loading(step = 4, message = "Terapkan filter...")
                if (!showOriginal) {
                    processedBitmap = ImageProcessor.applyFilter(processedBitmap, filter, brightness, contrast, fastMode = false)
                } else {
                    processedBitmap = ImageProcessor.applyFilter(processedBitmap, ScanFilter.ASLI, brightness, contrast, fastMode = false)
                }

                // Step 5: Generate PDF
                _exportState.value = ExportState.Loading(step = 5, message = "Membuat PDF...")
                val pdfFileName = PdfExporter.generateFileName()
                _pdfFileName.value = pdfFileName

                val pdfUri = PdfExporter.export(getApplication(), processedBitmap, pdfFileName)

                // Step 6: Save to history
                _exportState.value = ExportState.Loading(step = 6, message = "Menyimpan ke riwayat...")
                val pagePreview = ImageProcessor.makeThumbnail(processedBitmap, 300)
                val thumbnailPath = ImageProcessor.saveThumbnail(getApplication(), pagePreview)

                val historyEntity = HistoryEntity(
                    originalFileName = _originalFileName.value,
                    accessedAt = _accessedAt.value,
                    pdfFileName = pdfFileName,
                    pdfUri = pdfUri.toString(),
                    thumbnailPath = thumbnailPath
                )
                repository.insert(historyEntity)

                // Recycle bitmaps to free memory
                if (processedBitmap !== fullBitmap) {
                    processedBitmap.recycle()
                }
                fullBitmap.recycle()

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


    fun renamePdf(newName: String, onResult: (Boolean) -> Unit = {}) {
        var sanitized = PdfExporter.sanitizeFileName(newName)
        if (!sanitized.endsWith(".pdf", ignoreCase = true)) sanitized += ".pdf"
        // "." or ".pdf" alone is not a usable base name
        if (sanitized.length <= 4) {
            onResult(false)
            return
        }

        _pdfFileName.value = sanitized

        viewModelScope.launch(Dispatchers.IO) {
            var success = false
            try {
                val currentState = _exportState.value
                if (currentState is ExportState.Success) {
                    val app = getApplication<Application>()
                    val resolver = app.contentResolver
                    val uri: Uri = currentState.pdfUri
                    val values = ContentValues()
                    values.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, sanitized)
                    val updated = resolver.update(uri, values, null, null)
                    if (updated > 0) {
                        repository.renamePdf(uri.toString(), sanitized)
                        _exportState.value = currentState.copy(pdfFileName = sanitized)
                        success = true
                    }
                }
            } catch (e: Exception) {
                success = false
            }
            withContext(Dispatchers.Main) { onResult(success) }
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
        _detectedCorners.value = null
        _rotation.value = 0
        _filter.value = ScanFilter.HITAM_PUTIH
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