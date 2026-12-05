package com.example.athenix_apps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.athenix_apps.scan.ImageProcessor
import com.example.athenix_apps.scan.ScanFilter
import kotlinx.coroutines.runBlocking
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
}
