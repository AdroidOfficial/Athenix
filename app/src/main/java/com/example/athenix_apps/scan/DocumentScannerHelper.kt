package com.example.athenix_apps.scan

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object DocumentScannerHelper {

    private val TAG = "DocScannerHelper"

    /**
     * Auto-crop document from bitmap.
     * Currently returns original bitmap (no auto-crop).
     * TODO: Integrate ML Kit Document Scanner when artifact is available.
     */
    suspend fun scanAndCrop(context: Context, sourceBitmap: Bitmap): Bitmap? = withContext(Dispatchers.IO) {
        try {
            // TODO: Replace with ML Kit Document Scanner when artifact is available
            // For now, return null to indicate no auto-crop, caller should use original bitmap
            Log.d(TAG, "Auto-crop not implemented yet, returning null")
            null
        } catch (e: Exception) {
            Log.e(TAG, "Document scanning failed", e)
            null
        }
    }

    /**
     * Check if document scanner is available on device.
     */
    fun isAvailable(context: Context): Boolean {
        return false // Not available yet
    }
}