package com.example.athenix_apps

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.athenix_apps.data.AppDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class RenamePdfTest {

    @Test
    fun renamePdfUpdatesMediaStoreHistoryAndState() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.applicationContext as Application
        val vm = ScanViewModel(app)

        // Source image file exposed through the app's FileProvider.
        val srcFile = File(context.cacheDir, "rename_source_${System.currentTimeMillis()}.png")
        val bmp = Bitmap.createBitmap(200, 280, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        canvas.drawRect(40f, 60f, 160f, 220f, Paint().apply { color = Color.BLACK })
        FileOutputStream(srcFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val srcUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            srcFile
        )

        vm.onImageChosen(srcUri)
        withTimeout(10_000) {
            while (!vm.imageProcessingComplete.value) delay(100)
        }

        vm.exportPdf()
        var success: ScanViewModel.ExportState.Success? = null
        withTimeout(15_000) {
            while (success == null) {
                success = vm.exportState.value as? ScanViewModel.ExportState.Success
                if (success == null) delay(100)
            }
        }
        val pdfUri = success!!.pdfUri

        try {
            val latch = CountDownLatch(1)
            val result = AtomicBoolean(false)
            // No ".pdf" suffix on purpose: rename must append it.
            vm.renamePdf("Nama Baru Hasil Scan") { ok ->
                result.set(ok)
                latch.countDown()
            }
            assertTrue("rename callback timeout", latch.await(10, TimeUnit.SECONDS))
            assertTrue("rename reported failure", result.get())

            // MediaStore display name actually changed on disk.
            var displayName: String? = null
            context.contentResolver.query(
                pdfUri,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) displayName = cursor.getString(0)
            }
            assertEquals("Nama Baru Hasil Scan.pdf", displayName)
            assertEquals("Nama Baru Hasil Scan.pdf", vm.pdfFileName.value)
            assertEquals(
                "Nama Baru Hasil Scan.pdf",
                (vm.exportState.value as ScanViewModel.ExportState.Success).pdfFileName
            )

            // History row renamed too.
            val dao = AppDatabase.getInstance(app).historyDao()
            val rows = withTimeout(5_000) { dao.search("Nama Baru Hasil Scan").first() }
            assertTrue("history row not renamed", rows.isNotEmpty())
            rows.filter { it.pdfUri == pdfUri.toString() }.forEach { dao.delete(it) }
        } finally {
            context.contentResolver.delete(pdfUri, null, null)
            srcFile.delete()
        }
    }
}
