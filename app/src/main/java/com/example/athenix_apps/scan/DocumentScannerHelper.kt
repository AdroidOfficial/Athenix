package com.example.athenix_apps.scan

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object DocumentScannerHelper {

    private val TAG = "DocScannerHelper"

    /**
     * Auto-crop document from bitmap using OpenCV edge detection.
     * Returns cropped & perspective-corrected bitmap, or null if no document detected.
     */
    suspend fun scanAndCrop(context: Context, sourceBitmap: Bitmap): Bitmap? = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "Starting document detection")
            val croppedBitmap = DocumentDetector.scanAndCrop(sourceBitmap)

            if (croppedBitmap != null) {
                Log.d(TAG, "Document detected and cropped successfully")
                croppedBitmap
            } else {
                Log.d(TAG, "No document detected")
                null
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Document scanning failed", e)
            null
        }
    }

    /**
     * Auto-crop document and return both cropped bitmap and detected corners.
     */
    suspend fun scanAndCropWithCorners(context: Context, sourceBitmap: Bitmap): DocumentDetector.DetectionResult = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "Starting document detection with corners")
            DocumentDetector.scanAndCropWithCorners(sourceBitmap)
        } catch (e: Throwable) {
            Log.e(TAG, "Document scanning failed", e)
            DocumentDetector.DetectionResult(null, null)
        }
    }

    /**
     * Check if document scanner is available on device.
     */
    fun isAvailable(context: Context): Boolean {
        return true // OpenCV is bundled
    }
}