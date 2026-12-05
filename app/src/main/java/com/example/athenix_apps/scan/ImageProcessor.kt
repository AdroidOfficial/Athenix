package com.example.athenix_apps.scan

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns

import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.math.roundToInt
import kotlin.math.floor
import kotlin.math.pow

object ImageProcessor {

    private const val MAX_PREVIEW_SIDE = 1280
    private const val MAX_FULL_SIDE = 1600
    private const val FAST_PREVIEW_SIDE = 480  // Fast filter preview (smaller = faster)
    private const val BW_PREVIEW_SIDE = 960    // Adaptive threshold needs more pixels to keep thin strokes
    private const val BLUR_RADIUS = 15f

    suspend fun loadBitmap(context: Context, uri: Uri, maxSide: Int = MAX_PREVIEW_SIDE): Bitmap = withContext(Dispatchers.IO) {
        val inputStream: InputStream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Cannot open input stream for $uri")

        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeStream(inputStream, null, options)
        inputStream.close()

        var inSampleSize = 1
        if (options.outHeight > maxSide || options.outWidth > maxSide) {
            val halfHeight = options.outHeight / 2
            val halfWidth = options.outWidth / 2
            while ((halfHeight / inSampleSize) >= maxSide && (halfWidth / inSampleSize) >= maxSide) {
                inSampleSize *= 2
            }
        }

        val inputStream2: InputStream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Cannot open input stream for $uri")
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bitmap = BitmapFactory.decodeStream(inputStream2, null, decodeOptions)
            ?: throw IOException("Failed to decode bitmap")
        inputStream2.close()

        bitmap = fixOrientation(context, uri, bitmap)
        bitmap = scaleBitmap(bitmap, maxSide)
        bitmap
    }

    private fun fixOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val exif = try {
            val inputStream = context.contentResolver.openInputStream(uri)
            ExifInterface(inputStream!!).also { inputStream.close() }
        } catch (e: Exception) {
            return bitmap
        }

        val orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()

        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }

        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true) ?: bitmap
    }

    private fun scaleBitmap(bitmap: Bitmap, maxSide: Int): Bitmap {
        if (bitmap.width <= maxSide && bitmap.height <= maxSide) return bitmap

        val scale = maxSide.toFloat() / max(bitmap.width.toFloat(), bitmap.height.toFloat())
        val matrix = Matrix().apply { postScale(scale, scale) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true) ?: bitmap
    }

    suspend fun flattenDocument(src: Bitmap, corners: List<PointF>): Bitmap = withContext(Dispatchers.Default) {
        require(corners.size == 4) { "Need exactly 4 corners" }

        // Work on a copy to avoid crashes if source bitmap gets recycled externally
        val workingSrc = src.copy(Bitmap.Config.ARGB_8888, true)

        val (topLeft, topRight, bottomRight, bottomLeft) = corners

        val width = (distance(topLeft, topRight) + distance(bottomLeft, bottomRight)) / 2
        val height = (distance(topLeft, bottomLeft) + distance(topRight, bottomRight)) / 2

        // Clamp output size to 0.5x .. 2x source dimensions
        val maxW = (workingSrc.width * 2).toFloat()
        val maxH = (workingSrc.height * 2).toFloat()
        val minW = (workingSrc.width * 0.5f).toFloat()
        val minH = (workingSrc.height * 0.5f).toFloat()
        val outW = width.coerceIn(minW, maxW).toInt()
        val outH = height.coerceIn(minH, maxH).toInt()

        // Compute homography: dstRect (0,0)-(outW,outH) -> srcCorners
        val H = computeHomography(
            floatArrayOf(0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat()),
            floatArrayOf(topLeft.x, topLeft.y, topRight.x, topRight.y, bottomRight.x, bottomRight.y, bottomLeft.x, bottomLeft.y)
        )

        val result: Bitmap
        if (H != null) {
            result = applyHomography(workingSrc, H, outW, outH)
        } else {
            // Fallback to setPolyToPoly
            val srcPoints = floatArrayOf(
                topLeft.x, topLeft.y,
                topRight.x, topRight.y,
                bottomRight.x, bottomRight.y,
                bottomLeft.x, bottomLeft.y
            )
            val dstPoints = floatArrayOf(0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat())
            val matrix = Matrix()
            matrix.setPolyToPoly(srcPoints, 0, dstPoints, 0, 4)
            val fallbackResult = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(fallbackResult)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
            canvas.drawBitmap(workingSrc, matrix, paint)
            result = fallbackResult
        }

        workingSrc.recycle()
        result
    }

    private fun distance(p1: PointF, p2: PointF): Float {
        val dx = p2.x - p1.x
        val dy = p2.y - p1.y
        return Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
    }

    // Compute 3x3 homography matrix mapping dstPoints -> srcPoints (both 8 elements: x0,y0,x1,y1,...)
    // Using Direct Linear Transform (DLT) with 8-point Gauss-Jordan elimination
    private fun computeHomography(dstPoints: FloatArray, srcPoints: FloatArray): FloatArray? {
        // Build 8x9 matrix A for Ah = 0
        val A = Array(8) { FloatArray(9) }
        for (i in 0..3) {
            val xd = dstPoints[i * 2]
            val yd = dstPoints[i * 2 + 1]
            val xs = srcPoints[i * 2]
            val ys = srcPoints[i * 2 + 1]

            val row = i * 2
            // x equation
            A[row][0] = xd
            A[row][1] = yd
            A[row][2] = 1f
            A[row][3] = 0f
            A[row][4] = 0f
            A[row][5] = 0f
            A[row][6] = -xd * xs
            A[row][7] = -yd * xs
            A[row][8] = -xs
            // y equation
            A[row + 1][0] = 0f
            A[row + 1][1] = 0f
            A[row + 1][2] = 0f
            A[row + 1][3] = xd
            A[row + 1][4] = yd
            A[row + 1][5] = 1f
            A[row + 1][6] = -xd * ys
            A[row + 1][7] = -yd * ys
            A[row + 1][8] = -ys
        }

        // Gauss-Jordan elimination to solve for h[0..7], h[8] = 1
        val n = 8
        val m = 9
        for (col in 0 until n) {
            // Find pivot
            var pivot = col
            while (pivot < n && Math.abs(A[pivot][col]) < 1e-6f) {
                pivot++
            }
            if (pivot == n) return null // Singular
            if (pivot != col) {
                val tmp = A[col]
                A[col] = A[pivot]
                A[pivot] = tmp
            }
            // Normalize pivot row
            val pivVal = A[col][col]
            for (j in col until m) {
                A[col][j] /= pivVal
            }
            // Eliminate other rows
            for (row in 0 until n) {
                if (row != col) {
                    val factor = A[row][col]
                    if (Math.abs(factor) > 1e-6f) {
                        for (j in col until m) {
                            A[row][j] -= factor * A[col][j]
                        }
                    }
                }
            }
        }

        // Rows are of the form [.., -xs] and the system solved is M * h = -u,
        // so the augmented column holds -h. Negate it back.
        val h = FloatArray(9)
        for (i in 0 until 8) {
            h[i] = -A[i][8]
        }
        h[8] = 1f
        return h
    }

    // Apply homography with bilinear sampling
    private fun applyHomography(src: Bitmap, H: FloatArray, outW: Int, outH: Int): Bitmap {
        val srcW = src.width
        val srcH = src.height
        val srcPixels = IntArray(srcW * srcH)
        src.getPixels(srcPixels, 0, srcW, 0, 0, srcW, srcH)

        val dstPixels = IntArray(outW * outH)

        // H maps dst -> src: [xs, ys, ws]^T = H * [xd, yd, 1]^T
        for (yd in 0 until outH) {
            val baseIdx = yd * outW
            for (xd in 0 until outW) {
                // Homogeneous coordinates
                val w = H[6] * xd + H[7] * yd + H[8]
                if (Math.abs(w) < 1e-6f) {
                    dstPixels[baseIdx + xd] = -1
                    continue
                }
                val invW = 1f / w
                val xs = (H[0] * xd + H[1] * yd + H[2]) * invW
                val ys = (H[3] * xd + H[4] * yd + H[5]) * invW

                // Bilinear sampling
                val x0 = floor(xs).toInt()
                val y0 = floor(ys).toInt()
                val x1 = x0 + 1
                val y1 = y0 + 1
                val fx = xs - x0.toFloat()
                val fy = ys - y0.toFloat()

                if (x0 >= 0 && x1 < srcW && y0 >= 0 && y1 < srcH) {
                    val p00 = srcPixels[y0 * srcW + x0]
                    val p10 = srcPixels[y0 * srcW + x1]
                    val p01 = srcPixels[y1 * srcW + x0]
                    val p11 = srcPixels[y1 * srcW + x1]

                    val r = bilinearInterp(fx, fy,
                        (p00 shr 16) and 0xFF, (p10 shr 16) and 0xFF,
                        (p01 shr 16) and 0xFF, (p11 shr 16) and 0xFF
                    )
                    val g = bilinearInterp(fx, fy,
                        (p00 shr 8) and 0xFF, (p10 shr 8) and 0xFF,
                        (p01 shr 8) and 0xFF, (p11 shr 8) and 0xFF
                    )
                    val b = bilinearInterp(fx, fy,
                        p00 and 0xFF, p10 and 0xFF,
                        p01 and 0xFF, p11 and 0xFF
                    )
                    val pixel = (0xFF.toInt() shl 24) or (r shl 16) or (g shl 8) or b
                    dstPixels[baseIdx + xd] = pixel
                } else if (xs >= 0f && xs < srcW && ys >= 0f && ys < srcH) {
                    // Nearest neighbor for edge pixels
                    val xi = xs.roundToInt().coerceIn(0, srcW - 1)
                    val yi = ys.roundToInt().coerceIn(0, srcH - 1)
                    dstPixels[baseIdx + xd] = srcPixels[yi * srcW + xi]
                } else {
                    dstPixels[baseIdx + xd] = -1
                }
            }
        }

        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        result.setPixels(dstPixels, 0, outW, 0, 0, outW, outH)
        return result
    }

    private fun bilinearInterp(fx: Float, fy: Float, v00: Int, v10: Int, v01: Int, v11: Int): Int {
        val fx1 = 1f - fx
        val fy1 = 1f - fy
        return (fx1 * fy1 * v00 + fx * fy1 * v10 + fx1 * fy * v01 + fx * fy * v11).roundToInt()
    }

    suspend fun rotate(src: Bitmap, degrees: Int): Bitmap = withContext(Dispatchers.Default) {
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true) ?: src
    }

    private fun createColorMatrix(
        saturation: Float = 1f,
        contrast: Float = 1f,
        brightness: Float = 1f
    ): ColorMatrix {
        val cm = ColorMatrix()
        val arr = FloatArray(20)
        val s = saturation
        val c = contrast
        val b = (brightness - 1f) * 255

        arr[0] = s * c; arr[1] = 0f; arr[2] = 0f; arr[3] = 0f; arr[4] = b
        arr[5] = 0f; arr[6] = s * c; arr[7] = 0f; arr[8] = 0f; arr[9] = b
        arr[10] = 0f; arr[11] = 0f; arr[12] = s * c; arr[13] = 0f; arr[14] = b
        arr[15] = 0f; arr[16] = 0f; arr[17] = 0f; arr[18] = 1f; arr[19] = 0f

        cm.set(arr)
        return cm
    }

    private fun createGrayscaleMatrix(brightness: Float, contrast: Float): ColorMatrix {
        val cm = ColorMatrix()
        val c = contrast
        val b = (brightness - 1f) * 255

        val arr = FloatArray(20)
        arr[0] = 0.2126f * c; arr[1] = 0.7152f * c; arr[2] = 0.0722f * c; arr[3] = 0f; arr[4] = b
        arr[5] = 0.2126f * c; arr[6] = 0.7152f * c; arr[7] = 0.0722f * c; arr[8] = 0f; arr[9] = b
        arr[10] = 0.2126f * c; arr[11] = 0.7152f * c; arr[12] = 0.0722f * c; arr[13] = 0f; arr[14] = b
        arr[15] = 0f; arr[16] = 0f; arr[17] = 0f; arr[18] = 1f; arr[19] = 0f

        cm.set(arr)
        return cm
    }

    // Fast mode for preview/thumbnails (downsampled processing)
    suspend fun applyFilter(
        src: Bitmap,
        filter: ScanFilter,
        brightness: Float,
        contrast: Float,
        fastMode: Boolean = false
    ): Bitmap = withContext(Dispatchers.Default) {
        val previewSide = if (filter == ScanFilter.HITAM_PUTIH) BW_PREVIEW_SIDE else FAST_PREVIEW_SIDE
        if (fastMode && (src.width > previewSide || src.height > previewSide)) {
            val smallBitmap = makeThumbnailSync(src, previewSide)
            val processed = applyFilterInternal(smallBitmap, filter, brightness, contrast, fastMode = true)
            if (smallBitmap !== src) smallBitmap.recycle()

            if (processed.width == src.width && processed.height == src.height) {
                processed
            } else {
                // Scale filtered result back to the preview size for display
                val scaled = Bitmap.createScaledBitmap(processed, src.width, src.height, true)
                processed.recycle()
                if (filter == ScanFilter.HITAM_PUTIH || filter == ScanFilter.BLACKBOARD_REVERSE) {
                    binarizeInPlace(scaled)
                }
                scaled
            }
        } else {
            applyFilterInternal(src, filter, brightness, contrast, fastMode = fastMode)
        }
    }

    private fun applyFilterInternal(
        src: Bitmap,
        filter: ScanFilter,
        brightness: Float,
        contrast: Float,
        fastMode: Boolean = false
    ): Bitmap {
        val input = src.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(input)
        val paint = Paint()

        val result = when (filter) {
            ScanFilter.ASLI -> {
                val cm = createColorMatrix(1f, contrast, brightness)
                paint.colorFilter = ColorMatrixColorFilter(cm)
                canvas.drawBitmap(input, 0f, 0f, paint)
                input
            }
            ScanFilter.GRAYSCALE -> {
                if (fastMode) applyGrayscaleFast(input, brightness, contrast)
                else applyGrayscaleEnhanced(input, brightness, contrast)
            }
            ScanFilter.WARNA_TAJAM -> {
                if (fastMode) applyColorFast(input, brightness, contrast, 1.25f, 1.15f)
                else applyColorEnhanced(input, brightness, contrast, 1.25f, 1.15f)
            }
            ScanFilter.HITAM_PUTIH -> {
                if (fastMode) applyBlackWhiteFast(input, brightness, contrast)
                else applyBlackWhiteEnhanced(input, brightness, contrast)
            }
            ScanFilter.MAGIC_COLOR -> {
                if (fastMode) applyColorFast(input, brightness, contrast, 1.3f, 1.2f)
                else applyColorEnhanced(input, brightness, contrast, 1.3f, 1.2f)
            }
            ScanFilter.MAGIC_WEAK -> {
                if (fastMode) applyColorFast(input, brightness, contrast, 1.15f, 1.08f)
                else applyColorEnhanced(input, brightness, contrast, 1.15f, 1.08f)
            }
            ScanFilter.BLACKBOARD -> {
                if (fastMode) applyBlackboardFast(input, brightness, contrast)
                else applyBlackboardEnhanced(input, brightness, contrast)
            }
            ScanFilter.BLACKBOARD_REVERSE -> {
                if (fastMode) applyBlackboardReverseFast(input, brightness, contrast)
                else applyBlackboardReverseEnhanced(input, brightness, contrast)
            }
            ScanFilter.ECONOMY -> {
                val cm = createColorMatrix(0.9f, contrast, brightness)
                paint.colorFilter = ColorMatrixColorFilter(cm)
                canvas.drawBitmap(input, 0f, 0f, paint)
                input
            }
        }

        if (result !== input) input.recycle()
        return result
    }

    // Synchronous thumbnail for fast mode internal use
    private fun makeThumbnailSync(src: Bitmap, size: Int): Bitmap {
        val scale = size.toFloat() / max(src.width.toFloat(), src.height.toFloat())
        val matrix = Matrix().apply { postScale(scale, scale) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true) ?: src
    }

    // ===== Optimized implementations using RenderScript =====

    private fun applyGrayscaleOptimized(bitmap: Bitmap, brightness: Float, contrast: Float): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = ByteArray(w * h)
        val c = contrast
        val b = (brightness - 1f) * 255

        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16 and 0xFF).toFloat()
            val g = (p shr 8 and 0xFF).toFloat()
            val bl = (p and 0xFF).toFloat()
            var gval = (0.2126f * r + 0.7152f * g + 0.0722f * bl) * c + b
            gval = max(0f, min(255f, gval))
            gray[i] = gval.toInt().toByte()
        }

        val normalized = estimateBackgroundAndNormalizeOptimized(gray, w, h)

        val result = IntArray(w * h)
        for (i in normalized.indices) {
            val v = (normalized[i].toInt() and 0xFF).toFloat()
            val boosted = 255f * (1f / (1f + exp(-(v - 128f) * 0.02f)))
            val finalV = (v * 0.7f + boosted * 0.3f).coerceIn(0f, 255f)
            val iv = finalV.toInt()
            result[i] = (0xFF shl 24) or (iv shl 16) or (iv shl 8) or iv
        }

        val outBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        outBitmap.setPixels(result, 0, w, 0, 0, w, h)
        return outBitmap
    }

    private fun applyBlackWhiteOptimized(bitmap: Bitmap, brightness: Float, contrast: Float): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = ByteArray(w * h)
        val c = contrast
        val b = (brightness - 1f) * 255

        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16 and 0xFF).toFloat()
            val g = (p shr 8 and 0xFF).toFloat()
            val bl = (p and 0xFF).toFloat()
            var gval = (0.2126f * r + 0.7152f * g + 0.0722f * bl) * c + b
            gval = max(0f, min(255f, gval))
            gray[i] = gval.toInt().toByte()
        }

        val normalized = estimateBackgroundAndNormalizeOptimized(gray, w, h)
        val bw = otsuThreshold(normalized, w, h)

        val cleaned = cleanupBinary(bw, w, h)

        val bwBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bwBitmap.setPixels(cleaned, 0, w, 0, 0, w, h)
        return bwBitmap
    }

    private fun applyBlackboardOptimized(bitmap: Bitmap, brightness: Float, contrast: Float): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = ByteArray(w * h)
        val c = contrast
        val b = (brightness - 1f) * 255

        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16 and 0xFF).toFloat()
            val g = (p shr 8 and 0xFF).toFloat()
            val bl = (p and 0xFF).toFloat()
            var gval = (0.2126f * r + 0.7152f * g + 0.0722f * bl) * c + b
            gval = max(0f, min(255f, gval))
            gray[i] = gval.toInt().toByte()
        }

        val normalized = estimateBackgroundAndNormalizeOptimized(gray, w, h)

        val inverted = ByteArray(w * h)
        for (i in normalized.indices) {
            inverted[i] = (255 - (normalized[i].toInt() and 0xFF)).toByte()
        }

        val bw = otsuThreshold(inverted, w, h)
        val cleaned = cleanupBinary(bw, w, h)

        val bwBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bwBitmap.setPixels(cleaned, 0, w, 0, 0, w, h)
        return bwBitmap
    }

    private fun applyBlackboardReverseOptimized(bitmap: Bitmap, brightness: Float, contrast: Float): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = ByteArray(w * h)
        val c = contrast
        val b = (brightness - 1f) * 255

        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16 and 0xFF).toFloat()
            val g = (p shr 8 and 0xFF).toFloat()
            val bl = (p and 0xFF).toFloat()
            var gval = (0.2126f * r + 0.7152f * g + 0.0722f * bl) * c + b
            gval = max(0f, min(255f, gval))
            gray[i] = gval.toInt().toByte()
        }

        val normalized = estimateBackgroundAndNormalizeOptimized(gray, w, h)
        val bw = otsuThreshold(normalized, w, h)
        val cleaned = cleanupBinary(bw, w, h)

        val bwBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bwBitmap.setPixels(cleaned, 0, w, 0, 0, w, h)
        return bwBitmap
    }

    // ===== Enhanced Filter Implementations (CamScanner quality) =====

    /** Enhanced grayscale: adaptive background + text sharpening */
    private fun applyGrayscaleEnhanced(bitmap: Bitmap, brightness: Float, contrast: Float): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = ByteArray(w * h)
        val c = contrast
        val b = (brightness - 1f) * 255

        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16 and 0xFF).toFloat()
            val g = (p shr 8 and 0xFF).toFloat()
            val bl = (p and 0xFF).toFloat()
            var gval = (0.2126f * r + 0.7152f * g + 0.0722f * bl) * c + b
            gval = max(0f, min(255f, gval))
            gray[i] = gval.toInt().toByte()
        }

        // Remove shadows (paper folds)
        val noShadow = removeShadowsAndHighlights(gray, w, h)
        
        // Adaptive background normalization with larger radius for smoother background
        val normalized = estimateBackgroundAndNormalizeAdaptive(noShadow, w, h)
        
        // Text sharpening (unsharp mask)
        val sharpened = sharpenText(normalized, w, h)

        val result = IntArray(w * h)
        for (i in sharpened.indices) {
            val v = (sharpened[i].toInt() and 0xFF).toFloat()
            // Gentle sigmoid boost for midtones
            val boosted = 255f * (1f / (1f + exp(-(v - 128f) * 0.015f)))
            val finalV = (v * 0.6f + boosted * 0.4f).coerceIn(0f, 255f)
            val iv = finalV.toInt()
            result[i] = (0xFF shl 24) or (iv shl 16) or (iv shl 8) or iv
        }

        val outBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        outBitmap.setPixels(result, 0, w, 0, 0, w, h)
        return outBitmap
    }

    /** Enhanced B&W: Sauvola adaptive threshold + shadow removal + text cleanup */
    private fun applyBlackWhiteEnhanced(bitmap: Bitmap, brightness: Float, contrast: Float): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = ByteArray(w * h)
        val c = contrast
        val b = (brightness - 1f) * 255

        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16 and 0xFF).toFloat()
            val g = (p shr 8 and 0xFF).toFloat()
            val bl = (p and 0xFF).toFloat()
            var gval = (0.2126f * r + 0.7152f * g + 0.0722f * bl) * c + b
            gval = max(0f, min(255f, gval))
            gray[i] = gval.toInt().toByte()
        }

        // Remove shadows first
        val noShadow = removeShadowsAndHighlights(gray, w, h)
        
        // Adaptive background normalization
        val normalized = estimateBackgroundAndNormalizeAdaptive(noShadow, w, h)
        
        // Sauvola adaptive threshold (handles uneven lighting)
        val bw = sauvolaThreshold(normalized, w, h, contrast, brightness)
        
        // Morphological cleanup: close (connect broken strokes) then open (remove noise)
        val closed = morphClose(bw, w, h, 1)
        val cleaned = morphOpen(closed, w, h, 1)

        val bwBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bwBitmap.setPixels(cleaned, 0, w, 0, 0, w, h)
        return bwBitmap
    }

    /** Enhanced color: clean background + enhance saturation/contrast */
    private fun applyColorEnhanced(bitmap: Bitmap, brightness: Float, contrast: Float, saturation: Float, scale: Float): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        
        // First, create grayscale for background estimation
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        
        val gray = ByteArray(w * h)
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16 and 0xFF).toFloat()
            val g = (p shr 8 and 0xFF).toFloat()
            val bl = (p and 0xFF).toFloat()
            val gval = (0.2126f * r + 0.7152f * g + 0.0722f * bl)
            gray[i] = gval.toInt().toByte()
        }
        
        // Remove shadows from luminance
        val noShadow = removeShadowsAndHighlights(gray, w, h)
        val normalized = estimateBackgroundAndNormalizeAdaptive(noShadow, w, h)
        
        // Apply background normalization to each color channel
        val result = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val p = pixels[idx]
                val r = (p shr 16 and 0xFF).toFloat()
                val g = (p shr 8 and 0xFF).toFloat()
                val bl = (p and 0xFF).toFloat()
                
                // Normalize each channel by background
                val bg = max(1, (normalized[idx].toInt() and 0xFF))
                val normR = min(255f, r * 255f / bg)
                val normG = min(255f, g * 255f / bg)
                val normB = min(255f, bl * 255f / bg)
                
                // Enhance saturation
                val luminance = 0.2126f * normR + 0.7152f * normG + 0.0722f * normB
                val satR = luminance + saturation * (normR - luminance)
                val satG = luminance + saturation * (normG - luminance)
                val satB = luminance + saturation * (normB - luminance)
                
                // Apply contrast/brightness
                val c = contrast
                val b = (brightness - 1f) * 255
                val finalR = (satR * c + b).coerceIn(0f, 255f)
                val finalG = (satG * c + b).coerceIn(0f, 255f)
                val finalB = (satB * c + b).coerceIn(0f, 255f)
                
                // Scale for vividness
                val scaledR = (finalR * scale).coerceIn(0f, 255f)
                val scaledG = (finalG * scale).coerceIn(0f, 255f)
                val scaledB = (finalB * scale).coerceIn(0f, 255f)
                
                result[idx] = (0xFF shl 24) or (scaledR.toInt() shl 16) or (scaledG.toInt() shl 8) or scaledB.toInt()
            }
        }
        
        val outBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        outBitmap.setPixels(result, 0, w, 0, 0, w, h)
        return outBitmap
    }

    /** Enhanced blackboard: white text on dark background */
    private fun applyBlackboardEnhanced(bitmap: Bitmap, brightness: Float, contrast: Float): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = ByteArray(w * h)
        val c = contrast
        val b = (brightness - 1f) * 255

        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16 and 0xFF).toFloat()
            val g = (p shr 8 and 0xFF).toFloat()
            val bl = (p and 0xFF).toFloat()
            var gval = (0.2126f * r + 0.7152f * g + 0.0722f * bl) * c + b
            gval = max(0f, min(255f, gval))
            gray[i] = gval.toInt().toByte()
        }

        val noShadow = removeShadowsAndHighlights(gray, w, h)
        val normalized = estimateBackgroundAndNormalizeAdaptive(noShadow, w, h)

        // Invert for white-on-black
        val inverted = ByteArray(w * h)
        for (i in normalized.indices) {
            inverted[i] = (255 - (normalized[i].toInt() and 0xFF)).toByte()
        }

        // Sauvola threshold on inverted
        val bw = sauvolaThreshold(inverted, w, h, contrast, brightness)
        // Morphological cleanup: close then open
        val closed = morphClose(bw, w, h, 1)
        val cleaned = morphOpen(closed, w, h, 1)

        val bwBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bwBitmap.setPixels(cleaned, 0, w, 0, 0, w, h)
        return bwBitmap
    }

    /** Enhanced blackboard reverse: black text on white from whiteboard */
    private fun applyBlackboardReverseEnhanced(bitmap: Bitmap, brightness: Float, contrast: Float): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = ByteArray(w * h)
        val c = contrast
        val b = (brightness - 1f) * 255

        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16 and 0xFF).toFloat()
            val g = (p shr 8 and 0xFF).toFloat()
            val bl = (p and 0xFF).toFloat()
            var gval = (0.2126f * r + 0.7152f * g + 0.0722f * bl) * c + b
            gval = max(0f, min(255f, gval))
            gray[i] = gval.toInt().toByte()
        }

        val noShadow = removeShadowsAndHighlights(gray, w, h)
        val normalized = estimateBackgroundAndNormalizeAdaptive(noShadow, w, h)
        
        // Sauvola threshold (not inverted)
        val bw = sauvolaThreshold(normalized, w, h, contrast, brightness)
        // Morphological cleanup: close then open
        val closed = morphClose(bw, w, h, 1)
        val cleaned = morphOpen(closed, w, h, 1)

        val bwBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bwBitmap.setPixels(cleaned, 0, w, 0, 0, w, h)
        return bwBitmap
    }

    // ===== Helper Methods for Enhanced Filters =====

    /** Remove shadows + highlights using multi-scale background estimation */
    private fun removeShadowsAndHighlights(gray: ByteArray, w: Int, h: Int): ByteArray {
        // Multi-scale background: combine small (texture), medium (shadows), large (global illumination)
        val rSmall = max(5, min(w, h) / 100)   // Paper texture
        val rMedium = max(15, min(w, h) / 30)  // Shadows/folds
        val rLarge = max(40, min(w, h) / 15)   // Global illumination
        
        val bgSmall = boxBlurGray(gray, w, h, rSmall)
        val bgMedium = boxBlurGray(gray, w, h, rMedium)
        val bgLarge = boxBlurGray(gray, w, h, rLarge)
        
        // Weighted combination: emphasize medium for shadows
        val combinedBg = ByteArray(w * h)
        for (i in gray.indices) {
            val v = (bgSmall[i].toInt() * 1 + bgMedium[i].toInt() * 3 + bgLarge[i].toInt() * 1) / 5
            combinedBg[i] = v.toByte()
        }
        
        // Normalize with highlight/shadow compression
        val result = ByteArray(w * h)
        for (i in gray.indices) {
            val g = gray[i].toInt() and 0xFF
            val bg = max(1, combinedBg[i].toInt() and 0xFF)
            val ratio = g.toFloat() / bg
            
            // Compress both shadows (ratio < 1) and highlights (ratio > 1)
            val corrected = when {
                ratio < 0.88f -> (g + (bg - g) * 0.7f).coerceIn(0f, 255f)  // Shadow lift
                ratio > 1.12f -> (g - (g - bg) * 0.5f).coerceIn(0f, 255f)   // Highlight compress
                else -> g.toFloat()
            }
            result[i] = corrected.toInt().toByte()
        }
        return result
    }

    /** Multi-scale adaptive background normalization with white-point calibration */
    private fun estimateBackgroundAndNormalizeAdaptive(gray: ByteArray, w: Int, h: Int): ByteArray {
        // Two-pass: coarse (shadows) + fine (texture)
        val rCoarse = max(30, min(w, h) / 25)
        val rFine = max(5, min(w, h) / 80)
        
        val bgCoarse = boxBlurGray(gray, w, h, rCoarse)
        val bgFine = boxBlurGray(gray, w, h, rFine)
        
        // Combine: coarse for large-scale, fine for local contrast
        val combinedBg = ByteArray(w * h)
        for (i in gray.indices) {
            val v = (bgCoarse[i].toInt() * 2 + bgFine[i].toInt() * 1) / 3
            combinedBg[i] = v.toByte()
        }
        
        // White-point normalization: find 99th percentile as "paper white"
        val histogram = IntArray(256)
        for (v in combinedBg) histogram[v.toInt() and 0xFF]++
        
        var total = 0
        var whitePoint = 255
        for (i in 255 downTo 0) {
            total += histogram[i]
            if (total >= (w * h) / 100) { // Top 1%
                whitePoint = i
                break
            }
        }
        whitePoint = whitePoint.coerceIn(200, 255) // Clamp
        
        val normalized = ByteArray(w * h)
        for (i in gray.indices) {
            val g = gray[i].toInt() and 0xFF
            val bg = max(1, combinedBg[i].toInt() and 0xFF)
            
            // Normalize to white point
            var n = (g * whitePoint / bg).coerceIn(0, whitePoint)
            
            // Gamma correction for paper-like response
            n = (255f * Math.pow((n / 255f).toDouble(), 0.9)).toInt().coerceIn(0, 255)
            normalized[i] = n.toByte()
        }
        return normalized
    }

    /** Text sharpening using unsharp mask */
    private fun sharpenText(gray: ByteArray, w: Int, h: Int): ByteArray {
        // Create blurred version
        val blurRadius = 2
        val blurred = boxBlurGray(gray, w, h, blurRadius)
        
        val result = ByteArray(w * h)
        val amount = 0.6f // Sharpening strength
        for (i in gray.indices) {
            val g = gray[i].toInt() and 0xFF
            val b = blurred[i].toInt() and 0xFF
            val sharpened = (g + (g - b) * amount).coerceIn(0f, 255f)
            result[i] = sharpened.toInt().toByte()
        }
        return result
    }

    /** Enhanced binary cleanup: preserve thin strokes, better noise removal */
    private fun cleanupBinaryEnhanced(bw: IntArray, w: Int, h: Int): IntArray {
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        val cleaned = IntArray(w * h)
        
        // First pass: count neighbors
        val neighborCount = IntArray(w * h)
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val isBlack = bw[idx] == black
                var blackNeighbors = 0
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        if (dy == 0 && dx == 0) continue
                        if (bw[(y + dy) * w + (x + dx)] == black) blackNeighbors++
                    }
                }
                neighborCount[idx] = blackNeighbors
            }
        }
        
        // Second pass: smart cleanup
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val isBlack = bw[idx] == black
                val blackNeighbors = neighborCount[idx]
                
                cleaned[idx] = when {
                    // Remove isolated black noise (1-2 neighbors)
                    isBlack && blackNeighbors <= 2 -> white
                    // Fill small white holes in strokes (7-8 neighbors)
                    !isBlack && blackNeighbors >= 7 -> black
                    // Preserve thin lines (3-4 neighbors = stroke)
                    isBlack && blackNeighbors >= 3 && blackNeighbors <= 4 -> black
                    else -> bw[idx]
                }
            }
        }
        // Copy borders
        for (x in 0 until w) { cleaned[x] = bw[x]; cleaned[(h - 1) * w + x] = bw[(h - 1) * w + x] }
        for (y in 0 until h) { cleaned[y * w] = bw[y * w]; cleaned[y * w + w - 1] = bw[y * w + w - 1] }
        return cleaned
    }

    /** Morphological operations for binary cleanup */
    private fun morphClose(bw: IntArray, w: Int, h: Int, radius: Int): IntArray {
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        // Dilate then erode
        val dilated = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var hasBlack = false
                for (dy in -radius..radius) {
                    for (dx in -radius..radius) {
                        val ny = (y + dy).coerceIn(0, h - 1)
                        val nx = (x + dx).coerceIn(0, w - 1)
                        if (bw[ny * w + nx] == black) { hasBlack = true; break }
                    }
                    if (hasBlack) break
                }
                dilated[y * w + x] = if (hasBlack) black else white
            }
        }
        val eroded = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var allBlack = true
                for (dy in -radius..radius) {
                    for (dx in -radius..radius) {
                        val ny = (y + dy).coerceIn(0, h - 1)
                        val nx = (x + dx).coerceIn(0, w - 1)
                        if (dilated[ny * w + nx] == white) { allBlack = false; break }
                    }
                    if (!allBlack) break
                }
                eroded[y * w + x] = if (allBlack) black else white
            }
        }
        return eroded
    }

    private fun morphOpen(bw: IntArray, w: Int, h: Int, radius: Int): IntArray {
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        // Erode then dilate
        val eroded = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var allBlack = true
                for (dy in -radius..radius) {
                    for (dx in -radius..radius) {
                        val ny = (y + dy).coerceIn(0, h - 1)
                        val nx = (x + dx).coerceIn(0, w - 1)
                        if (bw[ny * w + nx] == white) { allBlack = false; break }
                    }
                    if (!allBlack) break
                }
                eroded[y * w + x] = if (allBlack) black else white
            }
        }
        val dilated = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var hasBlack = false
                for (dy in -radius..radius) {
                    for (dx in -radius..radius) {
                        val ny = (y + dy).coerceIn(0, h - 1)
                        val nx = (x + dx).coerceIn(0, w - 1)
                        if (eroded[ny * w + nx] == black) { hasBlack = true; break }
                    }
                    if (hasBlack) break
                }
                dilated[y * w + x] = if (hasBlack) black else white
            }
        }
        return dilated
    }

    // ===== Fast Filter Implementations (for preview/thumbnails) =====

    /** Fast grayscale: simple ColorMatrix (no pixel loops) */
    private fun applyGrayscaleFast(bitmap: Bitmap, brightness: Float, contrast: Float): Bitmap {
        val cm = createGrayscaleMatrix(brightness, contrast)
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return result
    }

    /** Fast B&W: local adaptive (Sauvola) threshold, tuned for preview */
    private fun applyBlackWhiteFast(bitmap: Bitmap, brightness: Float, contrast: Float): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = ByteArray(w * h)
        val b = (brightness - 1f) * 255f
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val bl = p and 0xFF
            val lum = (0.2126f * r + 0.7152f * g + 0.0722f * bl) * contrast + b
            gray[i] = lum.coerceIn(0f, 255f).toInt().toByte()
        }

        // Integral images for local mean/variance
        val stride = w + 1
        val integral = LongArray(stride * (h + 1))
        val integralSq = LongArray(stride * (h + 1))
        for (y in 0 until h) {
            var rowSum = 0L
            var rowSumSq = 0L
            val srcRow = y * w
            val dstRow = (y + 1) * stride
            val prevRow = y * stride
            for (x in 0 until w) {
                val v = (gray[srcRow + x].toInt() and 0xFF).toLong()
                rowSum += v
                rowSumSq += v * v
                integral[dstRow + x + 1] = integral[prevRow + x + 1] + rowSum
                integralSq[dstRow + x + 1] = integralSq[prevRow + x + 1] + rowSumSq
            }
        }

        val radius = (min(w, h) / 24).coerceIn(8, 40)
        val k = 0.2f
        val R = 128f
        // Brighter -> lower threshold (more paper), higher contrast -> stronger ink
        val shift = (1f - brightness) * 40f + (contrast - 1f) * 25f
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        val bw = IntArray(w * h)

        for (y in 0 until h) {
            val y0 = max(0, y - radius)
            val y1 = min(h - 1, y + radius)
            val top = y0 * stride
            val bottom = (y1 + 1) * stride
            val srcRow = y * w
            for (x in 0 until w) {
                val x0 = max(0, x - radius)
                val x1 = min(w - 1, x + radius)
                val area = (y1 - y0 + 1) * (x1 - x0 + 1).toFloat()

                val sum = integral[bottom + x1 + 1] - integral[bottom + x0] -
                    integral[top + x1 + 1] + integral[top + x0]
                val sumSq = integralSq[bottom + x1 + 1] - integralSq[bottom + x0] -
                    integralSq[top + x1 + 1] + integralSq[top + x0]

                val mean = sum / area
                val variance = max(0f, sumSq / area - mean * mean)
                val stdDev = sqrt(variance)

                var threshold = mean * (1f + k * (stdDev / R - 1f)) + shift
                threshold = threshold.coerceIn(20f, 235f)

                bw[srcRow + x] = if ((gray[srcRow + x].toInt() and 0xFF) >= threshold) white else black
            }
        }

        val cleaned = cleanupBinary(bw, w, h)
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(cleaned, 0, w, 0, 0, w, h)
        return result
    }

    /** Fast color: ColorMatrix only */
    private fun applyColorFast(bitmap: Bitmap, brightness: Float, contrast: Float, saturation: Float, scale: Float): Bitmap {
        val cm = ColorMatrix().apply {
            setSaturation(saturation)
            setScale(scale, scale, scale, 1f)
        }
        val cm2 = createColorMatrix(1f, contrast, brightness)
        cm.postConcat(cm2)
        
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return result
    }

    /** Fast blackboard: inverted high-contrast grayscale */
    private fun applyBlackboardFast(bitmap: Bitmap, brightness: Float, contrast: Float): Bitmap {
        // Inverted high contrast grayscale
        val cm = ColorMatrix().apply {
            setSaturation(0f)
            setScale(-3.0f, -3.0f, -3.0f, 1f)  // Invert + high contrast
        }
        val cm2 = createColorMatrix(1f, contrast * 2.5f, brightness)
        cm.postConcat(cm2)
        
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return result
    }

    /** Fast blackboard reverse: high contrast grayscale (not inverted) */
    private fun applyBlackboardReverseFast(bitmap: Bitmap, brightness: Float, contrast: Float): Bitmap {
        return applyBlackWhiteFast(bitmap, brightness, contrast)
    }

    // ===== Optimized background estimation (uses fallback Kotlin implementation) =====

    private fun estimateBackgroundAndNormalizeOptimized(gray: ByteArray, w: Int, h: Int): ByteArray {
        // Use fallback Kotlin implementation (no RenderScript/Context needed)
        return estimateBackgroundAndNormalize(gray, w, h)
    }

    // Fallback background estimation using pure Kotlin (dilate + box blur + normalize)
    private fun estimateBackgroundAndNormalize(gray: ByteArray, w: Int, h: Int): ByteArray {
        val radius = max(15, min(w, h) / 60)
        val dilated = dilateGray(gray, w, h, radius)
        val blurred = boxBlurGray(dilated, w, h, radius)

        val normalized = ByteArray(w * h)
        for (i in gray.indices) {
            val g = gray[i].toInt() and 0xFF
            val bg = max(1, blurred[i].toInt() and 0xFF)
            val n = (g * 255 / bg).coerceIn(0, 255)
            normalized[i] = n.toByte()
        }
        return normalized
    }

    /** Dilate grayscale (max filter) with given radius - fallback */
    private fun dilateGray(src: ByteArray, w: Int, h: Int, radius: Int): ByteArray {
        val dst = ByteArray(w * h)
        for (y in 0 until h) {
            val y0 = max(0, y - radius)
            val y1 = min(h - 1, y + radius)
            for (x in 0 until w) {
                val x0 = max(0, x - radius)
                val x1 = min(w - 1, x + radius)
                var maxVal = 0
                for (yy in y0..y1) {
                    val row = yy * w
                    for (xx in x0..x1) {
                        val v = src[row + xx].toInt() and 0xFF
                        if (v > maxVal) maxVal = v
                    }
                }
                dst[y * w + x] = maxVal.toByte()
            }
        }
        return dst
    }

    /** Box blur (mean filter) on grayscale - fallback */
    private fun boxBlurGray(src: ByteArray, w: Int, h: Int, radius: Int): ByteArray {
        val dst = ByteArray(w * h)
        val kernelSize = (2 * radius + 1).toFloat()
        val invKernel = 1f / (kernelSize * kernelSize)

        val horiz = IntArray(w * h)
        for (y in 0 until h) {
            var sum = 0
            val row = y * w
            for (x in 0..min(radius, w - 1)) sum += src[row + x].toInt() and 0xFF
            for (x in 0 until w) {
                val xAdd = min(w - 1, x + radius)
                val xRem = max(0, x - radius - 1)
                if (xAdd != xRem) sum += (src[row + xAdd].toInt() and 0xFF) - (src[row + xRem].toInt() and 0xFF)
                horiz[row + x] = sum
            }
        }

        for (x in 0 until w) {
            var sum = 0
            for (y in 0..min(radius, h - 1)) sum += horiz[y * w + x]
            for (y in 0 until h) {
                val yAdd = min(h - 1, y + radius)
                val yRem = max(0, y - radius - 1)
                if (yAdd != yRem) sum += horiz[yAdd * w + x] - horiz[yRem * w + x]
                dst[y * w + x] = (sum * invKernel).roundToInt().toByte()
            }
        }
        return dst
    }

    // ===== Otsu threshold (much faster than Sauvola) =====

    private fun otsuThreshold(gray: ByteArray, w: Int, h: Int): IntArray {
        val histogram = IntArray(256)
        for (v in gray) {
            histogram[v.toInt() and 0xFF]++
        }

        val total = w * h
        var sum = 0
        for (i in 0..255) sum += i * histogram[i]

        var sumB = 0
        var wB = 0
        var maxVar = 0.0
        var threshold = 0

        for (t in 0..255) {
            wB += histogram[t]
            if (wB == 0) continue
            val wF = total - wB
            if (wF == 0) break

            sumB += t * histogram[t]
            val mB = sumB.toDouble() / wB
            val mF = (sum - sumB).toDouble() / wF
            val varBetween = wB.toDouble() * wF * (mB - mF) * (mB - mF)

            if (varBetween > maxVar) {
                maxVar = varBetween
                threshold = t
            }
        }

        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        val bw = IntArray(w * h)
        for (i in gray.indices) {
            bw[i] = if ((gray[i].toInt() and 0xFF) >= threshold) white else black
        }
        return bw
    }

    // Keep Sauvola as fallback for high-quality needs
    private fun sauvolaThreshold(
        gray: ByteArray, w: Int, h: Int,
        contrast: Float, brightness: Float
    ): IntArray {
        val stride = w + 1
        val integral = LongArray(stride * (h + 1))
        val integralSq = LongArray(stride * (h + 1))

        for (y in 0 until h) {
            var rowSum = 0L
            var rowSumSq = 0L
            val srcRow = y * w
            val dstRow = (y + 1) * stride
            val prevRow = y * stride
            for (x in 0 until w) {
                val v = (gray[srcRow + x].toInt() and 0xFF).toLong()
                rowSum += v
                rowSumSq += v * v
                integral[dstRow + x + 1] = integral[prevRow + x + 1] + rowSum
                integralSq[dstRow + x + 1] = integralSq[prevRow + x + 1] + rowSumSq
            }
        }

        // Tuned for document text: lower k for high-contrast text, larger radius for stroke width
        val radius = max(6, min(w, h) / 30)
        val k = 0.25f
        val R = 128f
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        val bw = IntArray(w * h)

        val contrastShift = ((contrast - 1f) * 30f).toInt()
        val brightnessShift = ((1f - brightness) * 20f).toInt()

        for (y in 0 until h) {
            val y0 = max(0, y - radius)
            val y1 = min(h - 1, y + radius)
            val top = y0 * stride
            val bottom = (y1 + 1) * stride
            val srcRow = y * w
            val dstRow = y * w
            for (x in 0 until w) {
                val x0 = max(0, x - radius)
                val x1 = min(w - 1, x + radius)
                val area = (y1 - y0 + 1) * (x1 - x0 + 1).toFloat()

                val sum = integral[bottom + x1 + 1] - integral[bottom + x0] -
                    integral[top + x1 + 1] + integral[top + x0]
                val sumSq = integralSq[bottom + x1 + 1] - integralSq[bottom + x0] -
                    integralSq[top + x1 + 1] + integralSq[top + x0]

                val mean = sum / area
                val meanSq = sumSq / area
                val variance = max(0f, meanSq - mean * mean)
                val stdDev = sqrt(variance)

                var threshold = mean * (1f + k * (stdDev / R - 1f))
                threshold += contrastShift + brightnessShift
                threshold = threshold.coerceIn(20f, 235f)

                bw[dstRow + x] = if ((gray[srcRow + x].toInt() and 0xFF) >= threshold) white else black
            }
        }
        return bw
    }

    /** Re-threshold an upscaled binary result so bilinear filtering cannot leave grey halos or isolated stroke cores. */
    private fun binarizeInPlace(bitmap: Bitmap) {
        val w = bitmap.width
        val h = bitmap.height
        val px = IntArray(w * h)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        for (i in px.indices) {
            val c = px[i]
            val lum = ((c shr 16 and 0xFF) * 77 + (c shr 8 and 0xFF) * 150 + (c and 0xFF) * 29) shr 8
            px[i] = if (lum >= 128) white else black
        }
        val cleaned = cleanupBinary(px, w, h)
        bitmap.setPixels(cleaned, 0, w, 0, 0, w, h)
    }

    /** Cleanup binary: fill white holes in strokes (>=7 black neighbors), remove isolated black specks (<=1) */
    private fun cleanupBinary(bw: IntArray, w: Int, h: Int): IntArray {
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        val cleaned = IntArray(w * h)
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val isBlack = bw[idx] == black
                var blackNeighbors = 0
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        if (dy == 0 && dx == 0) continue
                        if (bw[(y + dy) * w + (x + dx)] == black) blackNeighbors++
                    }
                }
                // 4-connected neighbours: a speck touching the stroke only diagonally is still noise
                var orthogonalBlack = 0
                if (bw[idx - 1] == black) orthogonalBlack++
                if (bw[idx + 1] == black) orthogonalBlack++
                if (bw[idx - w] == black) orthogonalBlack++
                if (bw[idx + w] == black) orthogonalBlack++
                cleaned[idx] = when {
                    isBlack && blackNeighbors <= 1 -> white
                    isBlack && orthogonalBlack == 0 -> white
                    !isBlack && blackNeighbors >= 7 -> black
                    else -> bw[idx]
                }
            }
        }
        for (x in 0 until w) { cleaned[x] = bw[x]; cleaned[(h - 1) * w + x] = bw[(h - 1) * w + x] }
        for (y in 0 until h) { cleaned[y * w] = bw[y * w]; cleaned[y * w + w - 1] = bw[y * w + w - 1] }
        return cleaned
    }

    suspend fun makeThumbnail(src: Bitmap, size: Int = 200): Bitmap = withContext(Dispatchers.Default) {
        val scale = size.toFloat() / max(src.width.toFloat(), src.height.toFloat())
        val matrix = Matrix().apply { postScale(scale, scale) }
        Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true) ?: src
    }

    suspend fun saveThumbnail(context: Context, bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val thumbsDir = File(context.filesDir, "thumbs")
        if (!thumbsDir.exists()) thumbsDir.mkdirs()

        val fileName = "thumb_${System.currentTimeMillis()}.jpg"
        val file = File(thumbsDir, fileName)

        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
        }

        file.absolutePath
    }

    suspend fun queryDisplayName(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        var cursor: Cursor? = null
        try {
            cursor = context.contentResolver.query(uri, null, null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0) cursor.getString(nameIndex) else "gambar.jpg"
            } else {
                "gambar.jpg"
            }
        } finally {
            cursor?.close()
        }
    }
}