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

object ImageProcessor {

    suspend fun loadBitmap(context: Context, uri: Uri, maxSide: Int): Bitmap = withContext(Dispatchers.IO) {
        val inputStream: InputStream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Cannot open input stream for $uri")

        // First pass: get dimensions without loading full bitmap
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeStream(inputStream, null, options)
        inputStream.close()

        // Calculate inSampleSize
        var inSampleSize = 1
        if (options.outHeight > maxSide || options.outWidth > maxSide) {
            val halfHeight = options.outHeight / 2
            val halfWidth = options.outWidth / 2
            while ((halfHeight / inSampleSize) >= maxSide && (halfWidth / inSampleSize) >= maxSide) {
                inSampleSize *= 2
            }
        }

        // Second pass: load bitmap with calculated inSampleSize
        val inputStream2: InputStream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Cannot open input stream for $uri")
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bitmap = BitmapFactory.decodeStream(inputStream2, null, decodeOptions)
            ?: throw IOException("Failed to decode bitmap")
        inputStream2.close()

        // Fix EXIF orientation
        bitmap = fixOrientation(context, uri, bitmap)

        // Scale down if still too large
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
        // Build matrix manually for full control
        val arr = FloatArray(20)
        // Identity matrix with saturation, contrast, brightness
        val s = saturation
        val c = contrast
        val b = (brightness - 1f) * 255

        // Row 0 (Red)
        arr[0] = s * c; arr[1] = 0f; arr[2] = 0f; arr[3] = 0f; arr[4] = b
        // Row 1 (Green)
        arr[5] = 0f; arr[6] = s * c; arr[7] = 0f; arr[8] = 0f; arr[9] = b
        // Row 2 (Blue)
        arr[10] = 0f; arr[11] = 0f; arr[12] = s * c; arr[13] = 0f; arr[14] = b
        // Row 3 (Alpha)
        arr[15] = 0f; arr[16] = 0f; arr[17] = 0f; arr[18] = 1f; arr[19] = 0f

        cm.set(arr)
        return cm
    }

    private fun createGrayscaleMatrix(brightness: Float, contrast: Float): ColorMatrix {
        val cm = ColorMatrix()
        val c = contrast
        val b = (brightness - 1f) * 255

        val arr = FloatArray(20)
        // Grayscale conversion matrix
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
                // First convert to grayscale with luminance weights
                val cmGray = ColorMatrix()
                cmGray.setSaturation(0f)
                // Boost contrast slightly for document readability
                cmGray.setScale(1.1f, 1.1f, 1.1f, 1f)
                paint.colorFilter = ColorMatrixColorFilter(cmGray)
                canvas.drawBitmap(workingBitmap, 0f, 0f, paint)

                // Then apply brightness/contrast
                val cm2 = createGrayscaleMatrix(brightness, contrast)
                paint.colorFilter = ColorMatrixColorFilter(cm2)
                canvas.drawBitmap(workingBitmap, 0f, 0f, paint)
            }
            ScanFilter.WARNA_TAJAM -> {
                // Enhanced color mode: better contrast, slight saturation boost, white balance
                val cm = ColorMatrix().apply {
                    setSaturation(1.15f)
                    setScale(1.25f, 1.25f, 1.25f, 1f)
                }
                // Slight color temperature adjustment (warmer for documents)
                val temp = ColorMatrix()
                temp.setScale(1.02f, 1.0f, 0.98f, 1f)
                cm.postConcat(temp)
                
                paint.colorFilter = ColorMatrixColorFilter(cm)
                canvas.drawBitmap(workingBitmap, 0f, 0f, paint)

                // Apply brightness/contrast on top
                val cm2 = createColorMatrix(1f, contrast, brightness)
                paint.colorFilter = ColorMatrixColorFilter(cm2)
                canvas.drawBitmap(workingBitmap, 0f, 0f, paint)
            }
            ScanFilter.HITAM_PUTIH -> {
                val w = workingBitmap.width
                val h = workingBitmap.height
                val pixels = IntArray(w * h)
                workingBitmap.getPixels(pixels, 0, w, 0, 0, w, h)

                // 1) Grayscale + brightness/contrast (0-200% via slider)
                val gray = ByteArray(w * h)
                val c = contrast  // 0.5f - 2.0f
                val b = (brightness - 1f) * 255  // -127 - +127
                for (i in pixels.indices) {
                    val p = pixels[i]
                    val r = (p shr 16 and 0xFF).toFloat()
                    val g = (p shr 8 and 0xFF).toFloat()
                    val bl = (p and 0xFF).toFloat()
                    var gval = (0.2126f * r + 0.7152f * g + 0.0722f * bl) * c + b
                    gval = max(0f, min(255f, gval))
                    gray[i] = gval.toInt().toByte()
                }

                // 2) Otsu global threshold on the whole image
                val hist = IntArray(256)
                for (v in gray) hist[v.toInt() and 0xFF]++
                val total = w * h
                var sum = 0
                for (t in 0..255) sum += t * hist[t]
                var sumB = 0
                var wB = 0
                var maxVar = 0f
                var otsuT = 128
                for (t in 0..255) {
                    wB += hist[t]
                    if (wB == 0) continue
                    val wF = total - wB
                    if (wF == 0) break
                    sumB += t * hist[t]
                    val mB = sumB.toFloat() / wB
                    val mF = (sum - sumB).toFloat() / wF
                    val varBetween = wB.toFloat() * wF * (mB - mF) * (mB - mF)
                    if (varBetween > maxVar) {
                        maxVar = varBetween
                        otsuT = t
                    }
                }

                // 3) Bias threshold from sliders (contrast = ink thickness, brightness = bg cleanliness)
                //    contrast 0.5..2.0 -> threshold shift -40..+40
                //    brightness 0.5..1.5 -> threshold shift +30..-30
                val contrastShift = ((contrast - 1f) * 80f).toInt()   // -40 to +40
                val brightnessShift = ((1f - brightness) * 60f).toInt() // +30 to -30
                val finalT = (otsuT + contrastShift + brightnessShift).coerceIn(20, 235)

                // 4) Binarize
                val white = 0xFFFFFFFF.toInt()
                val black = 0xFF000000.toInt()
                val bw = IntArray(w * h)
                for (i in gray.indices) {
                    bw[i] = if ((gray[i].toInt() and 0xFF) >= finalT) white else black
                }

                // 5) Cleanup: fill small white holes inside ink (>=7 black neighbors) AND remove isolated black specks (<=2 black neighbors)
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
                            isBlack && blackNeighbors <= 2 -> white   // remove isolated specks
                            !isBlack && blackNeighbors >= 7 -> black  // fill holes in strokes
                            else -> bw[idx]
                        }
                    }
                }
                // Copy edges
                for (x in 0 until w) { cleaned[x] = bw[x]; cleaned[(h - 1) * w + x] = bw[(h - 1) * w + x] }
                for (y in 0 until h) { cleaned[y * w] = bw[y * w]; cleaned[y * w + w - 1] = bw[y * w + w - 1] }

                val bwBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bwBitmap.setPixels(cleaned, 0, w, 0, 0, w, h)
                workingBitmap = bwBitmap
            }
        }

        workingBitmap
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