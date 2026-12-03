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

object ImageProcessor {

    private const val MAX_PREVIEW_SIDE = 1280
    private const val MAX_FULL_SIDE = 1600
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

        val (topLeft, topRight, bottomRight, bottomLeft) = corners

        val width = (distance(topLeft, topRight) + distance(bottomLeft, bottomRight)) / 2
        val height = (distance(topLeft, bottomLeft) + distance(topRight, bottomRight)) / 2

        val srcPoints = floatArrayOf(
            topLeft.x, topLeft.y,
            topRight.x, topRight.y,
            bottomRight.x, bottomRight.y,
            bottomLeft.x, bottomLeft.y
        )

        val dstPoints = floatArrayOf(
            0f, 0f,
            width, 0f,
            width, height,
            0f, height
        )

        val matrix = Matrix()
        matrix.setPolyToPoly(srcPoints, 0, dstPoints, 0, 4)

        val result = Bitmap.createBitmap(width.toInt(), height.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        canvas.drawBitmap(src, matrix, paint)
        result
    }

    private fun distance(p1: PointF, p2: PointF): Float {
        val dx = p2.x - p1.x
        val dy = p2.y - p1.y
        return Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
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

    suspend fun applyFilter(
        src: Bitmap,
        filter: ScanFilter,
        brightness: Float,
        contrast: Float
    ): Bitmap = withContext(Dispatchers.Default) {
        var workingBitmap = src.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(workingBitmap)
        val paint = Paint()

        when (filter) {
            ScanFilter.ASLI -> {
                val cm = createColorMatrix(1f, contrast, brightness)
                paint.colorFilter = ColorMatrixColorFilter(cm)
                canvas.drawBitmap(workingBitmap, 0f, 0f, paint)
            }
            ScanFilter.GRAYSCALE -> {
                workingBitmap = applyGrayscaleOptimized(workingBitmap, brightness, contrast)
            }
            ScanFilter.WARNA_TAJAM -> {
                val cm = ColorMatrix().apply {
                    setSaturation(1.15f)
                    setScale(1.25f, 1.25f, 1.25f, 1f)
                }
                val temp = ColorMatrix()
                temp.setScale(1.02f, 1.0f, 0.98f, 1f)
                cm.postConcat(temp)

                paint.colorFilter = ColorMatrixColorFilter(cm)
                canvas.drawBitmap(workingBitmap, 0f, 0f, paint)

                val cm2 = createColorMatrix(1f, contrast, brightness)
                paint.colorFilter = ColorMatrixColorFilter(cm2)
                canvas.drawBitmap(workingBitmap, 0f, 0f, paint)
            }
            ScanFilter.HITAM_PUTIH -> {
                workingBitmap = applyBlackWhiteOptimized(workingBitmap, brightness, contrast)
            }
            ScanFilter.MAGIC_COLOR -> {
                val cm = ColorMatrix().apply {
                    setSaturation(1.3f)
                    setScale(1.15f, 1.15f, 1.15f, 1f)
                }
                val wb = ColorMatrix()
                wb.setScale(1.0f, 1.0f, 1.0f, 1f)
                cm.postConcat(wb)

                paint.colorFilter = ColorMatrixColorFilter(cm)
                canvas.drawBitmap(workingBitmap, 0f, 0f, paint)

                val cm2 = createColorMatrix(1f, contrast, brightness)
                paint.colorFilter = ColorMatrixColorFilter(cm2)
                canvas.drawBitmap(workingBitmap, 0f, 0f, paint)
            }
            ScanFilter.MAGIC_WEAK -> {
                val cm = ColorMatrix().apply {
                    setSaturation(1.15f)
                    setScale(1.08f, 1.08f, 1.08f, 1f)
                }
                paint.colorFilter = ColorMatrixColorFilter(cm)
                canvas.drawBitmap(workingBitmap, 0f, 0f, paint)

                val cm2 = createColorMatrix(1f, contrast, brightness)
                paint.colorFilter = ColorMatrixColorFilter(cm2)
                canvas.drawBitmap(workingBitmap, 0f, 0f, paint)
            }
            ScanFilter.BLACKBOARD -> {
                workingBitmap = applyBlackboardOptimized(workingBitmap, brightness, contrast)
            }
            ScanFilter.BLACKBOARD_REVERSE -> {
                workingBitmap = applyBlackboardReverseOptimized(workingBitmap, brightness, contrast)
            }
            ScanFilter.ECONOMY -> {
                val cm = createColorMatrix(0.9f, contrast, brightness)
                paint.colorFilter = ColorMatrixColorFilter(cm)
                canvas.drawBitmap(workingBitmap, 0f, 0f, paint)
            }
        }

        workingBitmap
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

        val radius = max(4, min(w, h) / 40)
        val k = 0.35f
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

    /** Cleanup binary: fill white holes in strokes (>=7 black neighbors), remove isolated black specks (<=2) */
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
                cleaned[idx] = when {
                    isBlack && blackNeighbors <= 2 -> white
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