package com.example.athenix_apps.scan

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

object PdfExporter {

    @Suppress("DEPRECATION")
    suspend fun export(context: Context, bitmap: Bitmap, fileName: String): Uri = withContext(Dispatchers.IO) {
        val pdfDocument = PdfDocument()

        val pageInfo = PdfDocument.PageInfo.Builder(
            595, // A4 width in points (72 dpi * 8.27 inch)
            842, // A4 height in points (72 dpi * 11.69 inch)
            1
        ).create()

        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        // White background
        canvas.drawColor(0xFFFFFFFF.toInt())

        // Calculate image position to center it with 24pt margins
        val margin = 24f
        val maxWidth = pageInfo.pageWidth - margin * 2
        val maxHeight = pageInfo.pageHeight - margin * 2

        val scale = min(
            maxWidth / bitmap.width.toFloat(),
            maxHeight / bitmap.height.toFloat()
        )

        val drawWidth = bitmap.width * scale
        val drawHeight = bitmap.height * scale
        val left = (pageInfo.pageWidth - drawWidth) / 2
        val top = (pageInfo.pageHeight - drawHeight) / 2

        canvas.drawBitmap(bitmap, null, android.graphics.RectF(left, top, left + drawWidth, top + drawHeight), null)

        pdfDocument.finishPage(page)

        // Save to Downloads/Athenix via MediaStore
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Athenix")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val resolver: ContentResolver = context.contentResolver
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, contentValues)
            ?: throw IOException("Failed to create MediaStore entry")

        try {
            resolver.openOutputStream(uri).use { outputStream ->
                pdfDocument.writeTo(outputStream)
            }
        } finally {
            // Mark as not pending
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val updateValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(uri, updateValues, null, null)
            }
        }

        pdfDocument.close()

        // Wait until MediaStore has indexed the file. Without this, viewers
        // opened immediately from the success screen can render a blank page
        // even though the file on disk is complete.
        val filePath = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "Athenix/$fileName"
        ).absolutePath
        val latch = CountDownLatch(1)
        MediaScannerConnection.scanFile(
            context,
            arrayOf(filePath),
            arrayOf("application/pdf")
        ) { _, _ -> latch.countDown() }
        latch.await(5, TimeUnit.SECONDS)

        uri
    }

    fun generateFileName(): String {
        val dateFormat = SimpleDateFormat("ddMMyyyy_HHmm", Locale.getDefault())
        val timestamp = dateFormat.format(Date())
        return "scan_$timestamp.pdf"
    }

    fun sanitizeFileName(fileName: String): String {
        return fileName
            .replace("\\", "")
            .replace("/", "")
            .replace(":", "")
            .replace("*", "")
            .replace("?", "")
            .replace("\"", "")
            .replace("<", "")
            .replace(">", "")
            .replace("|", "")
            .trim()
    }
}