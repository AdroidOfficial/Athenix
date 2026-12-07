package com.example.athenix_apps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.pdf.PdfRenderer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.athenix_apps.scan.ImageProcessor
import com.example.athenix_apps.scan.PdfExporter
import com.example.athenix_apps.scan.ScanFilter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class ImageProcessorTest {

    /** Synthetic document: white paper, shadow gradient, dark text lines, sensor noise. */
    private fun documentBitmap(w: Int = 800, h: Int = 1000): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val rnd = Random(42)
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        for (y in 0 until h) {
            // Vertical shadow: top 0.75 -> bottom 1.0 brightness
            val shade = (0.75f + 0.25f * y / h)
            for (x in 0 until w) {
                val v = (255 * shade).toInt().coerceIn(0, 255)
                px[y * w + x] = Color.rgb(v, v, v)
            }
        }
        // Text lines: strokes with varying darkness
        for (line in 0 until 30) {
            val y = 40 + line * 30
            if (y >= h - 20) break
            val darkness = 40 + rnd.nextInt(80)
            var x = 30
            while (x < w - 30) {
                val run = 4 + rnd.nextInt(60)
                for (i in 0 until run.coerceAtMost(w - 30 - x)) {
                    val xx = x + i
                    px[y * w + xx] = Color.rgb(darkness, darkness, darkness)
                    px[(y + 1) * w + xx] = Color.rgb(darkness, darkness, darkness)
                }
                x += run + 8 + rnd.nextInt(20)
            }
        }
        // Salt-and-pepper noise
        repeat(w * h / 500) {
            val x = rnd.nextInt(w)
            val y = rnd.nextInt(h)
            val v = if (rnd.nextBoolean()) 0 else 255
            px[y * w + x] = Color.rgb(v, v, v)
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h)
        return bmp
    }

    private fun stats(bmp: Bitmap): Triple<Float, Float, Float> {
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        var black = 0
        var white = 0
        var isolated = 0
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val i = y * w + x
                val isBlack = px[i] == Color.BLACK
                if (isBlack) {
                    black++
                    val allNeighboursWhite = px[i - 1] != Color.BLACK && px[i + 1] != Color.BLACK &&
                        px[i - w] != Color.BLACK && px[i + w] != Color.BLACK
                    if (allNeighboursWhite) isolated++
                } else if (px[i] == Color.WHITE) {
                    white++
                }
            }
        }
        val total = (w - 2) * (h - 2).toFloat()
        return Triple(black / total, white / total, isolated / total)
    }

    @Test
    fun blackWhiteFastIsCleanAndBalanced() = runBlocking {
        val src = documentBitmap()
        val out = ImageProcessor.applyFilter(src, ScanFilter.HITAM_PUTIH, 1f, 1f, fastMode = true)
        val (blackRatio, whiteRatio, isolatedRatio) = stats(out)
        println("BW fast: black=$blackRatio white=$whiteRatio isolated=$isolatedRatio")
        assertTrue("too little ink: $blackRatio", blackRatio > 0.01f)
        assertTrue("too much ink: $blackRatio", blackRatio < 0.35f)
        assertTrue("paper lost: $whiteRatio", whiteRatio > 0.55f)
        assertTrue("speckle noise: $isolatedRatio", isolatedRatio < 0.01f)
    }

    /** Counts fully transparent pixels and pixels darker than [darkBelow]. */
    private fun flattenStats(bmp: Bitmap, darkBelow: Int = 200): Pair<Float, Float> {
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        var transparent = 0
        var dark = 0
        for (p in px) {
            if (Color.alpha(p) < 255) transparent++
            if (Color.red(p) < darkBelow) dark++
        }
        val total = px.size.toFloat()
        return transparent / total to dark / total
    }

    @Test
    fun flattenDocumentMapsCornersIntoBounds() = runBlocking {
        val src = documentBitmap()
        val corners = listOf(
            android.graphics.PointF(20f, 20f),
            android.graphics.PointF(780f, 20f),
            android.graphics.PointF(780f, 980f),
            android.graphics.PointF(20f, 980f)
        )
        val out = ImageProcessor.flattenDocument(src, corners)
        val (transparentRatio, darkRatio) = flattenStats(out)
        println("flatten: transparent=$transparentRatio dark=$darkRatio size=${out.width}x${out.height}")
        assertTrue("out of bounds samples: $transparentRatio", transparentRatio < 0.001f)
        assertTrue("no content in flattened output: $darkRatio", darkRatio > 0.005f)

        val filtered = ImageProcessor.applyFilter(out, ScanFilter.HITAM_PUTIH, 1f, 1f, fastMode = true)
        val (filteredTransparent, _) = flattenStats(filtered)
        assertTrue("filter after flatten produced empty image", filtered.width > 0 && filtered.height > 0)
        assertTrue("filter after flatten transparent: $filteredTransparent", filteredTransparent < 0.001f)
    }

    @Test
    fun allFiltersFastModeDoNotCrash() = runBlocking {
        val src = documentBitmap()
        for (filter in ScanFilter.values()) {
            val out = ImageProcessor.applyFilter(src, filter, 1f, 1f, fastMode = true)
            assertTrue("empty output for $filter", out.width > 0 && out.height > 0)
        }
    }

    @Test
    fun exportFilterMatchesPreviewFilterForEveryFilter() = runBlocking {
        // Small enough that fastMode does not downscale: both pipelines must match pixel-for-pixel.
        val src = documentBitmap(240, 180)
        val w = src.width
        val h = src.height
        // Add colour so grayscale/color divergences are visible.
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val p = px[i]
            px[i] = Color.argb(255, Color.red(p), (Color.green(p) * 0.7f).toInt(), (Color.blue(p) * 0.5f).toInt())
        }
        src.setPixels(px, 0, w, 0, 0, w, h)

        for (filter in ScanFilter.values()) {
            val preview = ImageProcessor.applyFilter(src, filter, 1.1f, 1.2f, fastMode = true)
            val exported = ImageProcessor.applyFilter(src, filter, 1.1f, 1.2f, fastMode = false)
            assertEquals("size mismatch for $filter", preview.width, exported.width)
            assertEquals("size mismatch for $filter", preview.height, exported.height)
            val a = IntArray(w * h)
            val b = IntArray(w * h)
            preview.getPixels(a, 0, w, 0, 0, w, h)
            exported.getPixels(b, 0, w, 0, 0, w, h)
            var diff = 0
            for (i in a.indices) if (a[i] != b[i]) diff++
            assertEquals("PDF filter differs from preview for $filter: $diff pixels", 0, diff)
        }
    }

    @Test
    fun exportPipelineWritesVisiblePdfPage() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val src = documentBitmap()
        val corners = listOf(
            PointF(20f, 20f),
            PointF(780f, 20f),
            PointF(780f, 980f),
            PointF(20f, 980f)
        )

        val flat = ImageProcessor.flattenDocument(src, corners)
        val filtered = ImageProcessor.applyFilter(flat, ScanFilter.HITAM_PUTIH, 1f, 1f, fastMode = false)
        val (filteredTransparent, filteredDark) = flattenStats(filtered)
        println("export filter: transparent=$filteredTransparent dark=$filteredDark ${filtered.width}x${filtered.height}")
        assertTrue("filtered bitmap transparent: $filteredTransparent", filteredTransparent < 0.001f)
        assertTrue("filtered bitmap has no ink: $filteredDark", filteredDark > 0.005f)

        val uri = PdfExporter.export(context, filtered, "athenix_test_${System.currentTimeMillis()}.pdf")
        try {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw AssertionError("PDF descriptor null for $uri")
            val renderer = PdfRenderer(pfd)
            try {
                assertEquals("unexpected page count", 1, renderer.pageCount)
                val page = renderer.openPage(0)
                val rendered = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                try {
                    page.render(rendered, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                } finally {
                    page.close()
                }

                val px = IntArray(rendered.width * rendered.height)
                rendered.getPixels(px, 0, rendered.width, 0, 0, rendered.width, rendered.height)
                var dark = 0
                var white = 0
                for (p in px) {
                    if (Color.red(p) < 200) dark++
                    if (p == Color.WHITE) white++
                }
                val total = px.size.toFloat()
                println("rendered PDF: dark=${dark / total} white=${white / total} ${rendered.width}x${rendered.height}")
                assertTrue("PDF page is blank white", dark / total > 0.002f)
                assertTrue("PDF page lost paper background", white / total > 0.3f)
            } finally {
                renderer.close()
            }
            pfd.close()
        } finally {
            context.contentResolver.delete(uri, null, null)
        }
    }
}
