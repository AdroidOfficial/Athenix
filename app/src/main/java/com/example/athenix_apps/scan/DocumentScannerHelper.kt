package com.example.athenix_apps.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.abs
import kotlin.math.sqrt

object DocumentScannerHelper {

    private val TAG = "DocScannerHelper"

    /**
     * Auto-crop document from bitmap using edge detection and contour approximation.
     * Returns cropped and perspective-corrected bitmap, or null if no document detected.
     */
    suspend fun scanAndCrop(context: Context, sourceBitmap: Bitmap): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val corners = detectDocumentCorners(sourceBitmap)
            if (corners != null && corners.size == 4) {
                Log.d(TAG, "Document detected with 4 corners")
                return@withContext ImageProcessor.flattenDocument(sourceBitmap, corners)
            }
            Log.d(TAG, "No document detected, returning null")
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
        return true // Pure Kotlin implementation, always available
    }

    /**
     * Detect document corners using Sobel edge detection + contour approximation.
     * Returns 4 corners in order: top-left, top-right, bottom-right, bottom-left.
     */
    private fun detectDocumentCorners(bitmap: Bitmap): List<PointF>? {
        val w = bitmap.width
        val h = bitmap.height
        
        // Downscale for faster processing (max 800px)
        val scale = min(1f, 800f / max(w, h).toFloat())
        val procW = (w * scale).toInt()
        val procH = (h * scale).toInt()
        
        val scaledBitmap = Bitmap.createScaledBitmap(bitmap, procW, procH, true)
        
        // Convert to grayscale
        val gray = ByteArray(procW * procH)
        val pixels = IntArray(procW * procH)
        scaledBitmap.getPixels(pixels, 0, procW, 0, 0, procW, procH)
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16 and 0xFF).toFloat()
            val g = (p shr 8 and 0xFF).toFloat()
            val b = (p and 0xFF).toFloat()
            gray[i] = (0.2126f * r + 0.7152f * g + 0.0722f * b).toInt().toByte()
        }
        
        // Sobel edge detection
        val edges = sobelEdgeDetection(gray, procW, procH)
        
        // Threshold edges
        val binary = thresholdEdges(edges, procW, procH)
        
        // Find contours and approximate to quadrilateral
        val corners = findDocumentQuadrilateral(binary, procW, procH)
        
        if (corners != null) {
            // Scale corners back to original image coordinates
            return corners.map { PointF(it.x / scale, it.y / scale) }
        }
        
        return null
    }

    /**
     * Sobel edge detection on grayscale image.
     */
    private fun sobelEdgeDetection(gray: ByteArray, w: Int, h: Int): FloatArray {
        val edges = FloatArray(w * h)
        val gx = IntArray(w * h)
        val gy = IntArray(w * h)
        
        // Sobel kernels
        // Gx: [-1 0 1; -2 0 2; -1 0 1]
        // Gy: [-1 -2 -1; 0 0 0; 1 2 1]
        
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val idx = y * w + x
                var sumX = 0
                var sumY = 0
                
                // Top row
                sumX += -(gray[(y - 1) * w + (x - 1)].toInt() and 0xFF)
                sumX += (gray[(y - 1) * w + (x + 1)].toInt() and 0xFF)
                sumY += -(gray[(y - 1) * w + (x - 1)].toInt() and 0xFF)
                sumY += -2 * (gray[(y - 1) * w + x].toInt() and 0xFF)
                sumY += -(gray[(y - 1) * w + (x + 1)].toInt() and 0xFF)
                
                // Middle row
                sumX += -2 * (gray[y * w + (x - 1)].toInt() and 0xFF)
                sumX += 2 * (gray[y * w + (x + 1)].toInt() and 0xFF)
                
                // Bottom row
                sumX += -(gray[(y + 1) * w + (x - 1)].toInt() and 0xFF)
                sumX += (gray[(y + 1) * w + (x + 1)].toInt() and 0xFF)
                sumY += (gray[(y + 1) * w + (x - 1)].toInt() and 0xFF)
                sumY += 2 * (gray[(y + 1) * w + x].toInt() and 0xFF)
                sumY += (gray[(y + 1) * w + (x + 1)].toInt() and 0xFF)
                
                gx[idx] = sumX
                gy[idx] = sumY
                edges[idx] = sqrt((sumX * sumX + sumY * sumY).toFloat())
            }
        }
        return edges
    }

    /**
     * Threshold edge magnitudes to binary.
     */
    private fun thresholdEdges(edges: FloatArray, w: Int, h: Int): BooleanArray {
        // Find max edge value for adaptive threshold
        var maxEdge = 0f
        for (v in edges) if (v > maxEdge) maxEdge = v
        
        val threshold = maxEdge * 0.3f // 30% of max
        val binary = BooleanArray(w * h)
        for (i in edges.indices) {
            binary[i] = edges[i] >= threshold
        }
        return binary
    }

    /**
     * Find document quadrilateral using contour approximation.
     * Uses a simple approach: find largest contour with 4 corners.
     */
    private fun findDocumentQuadrilateral(binary: BooleanArray, w: Int, h: Int): List<PointF>? {
        val visited = BooleanArray(w * h)
        var bestContour: List<PointF>? = null
        var bestArea = 0f
        
        // Find contours using border following
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val idx = y * w + x
                if (binary[idx] && !visited[idx]) {
                    val contour = traceContour(binary, visited, w, h, x, y)
                    if (contour.size >= 10) { // Minimum contour length
                        val approx = approximateContour(contour)
                        if (approx.size == 4) {
                            val area = contourArea(approx)
                            // Document should be reasonably large (at least 10% of image)
                            if (area > bestArea && area > (w * h * 0.1f)) {
                                bestArea = area
                                bestContour = orderCorners(approx)
                            }
                        }
                    }
                }
            }
        }
        
        return bestContour
    }

    /**
     * Trace contour using Moore-Neighbor algorithm.
     */
    private fun traceContour(
        binary: BooleanArray, visited: BooleanArray,
        w: Int, h: Int, startX: Int, startY: Int
    ): List<PointF> {
        val contour = mutableListOf<PointF>()
        var x = startX
        var y = startY
        var dir = 0 // 0=right, 1=down-right, 2=down, 3=down-left, 4=left, 5=up-left, 6=up, 7=up-right
        val dirs = intArrayOf(1, 1, 0, -1, -1, -1, 0, 1, // dx
                              0, 1, 1, 1, 0, -1, -1, -1) // dy
        
        val startIdx = y * w + x
        visited[startIdx] = true
        contour.add(PointF(x.toFloat(), y.toFloat()))
        
        var steps = 0
        val maxSteps = w * h // Prevent infinite loop
        
        while (steps < maxSteps) {
            var found = false
            // Try 8 directions starting from (dir + 6) % 8 (left of current direction)
            for (i in 0..7) {
                val ndir = (dir + 6 + i) % 8
                val nx = x + dirs[ndir]
                val ny = y + dirs[ndir + 8]
                
                if (nx >= 0 && nx < w && ny >= 0 && ny < h) {
                    val nidx = ny * w + nx
                    if (binary[nidx]) {
                        if (!visited[nidx]) {
                            visited[nidx] = true
                            contour.add(PointF(nx.toFloat(), ny.toFloat()))
                        }
                        x = nx
                        y = ny
                        dir = ndir
                        found = true
                        break
                    }
                }
            }
            if (!found) break
            if (x == startX && y == startY) break
            steps++
        }
        
        return contour
    }

    /**
     * Approximate contour to polygon using Ramer-Douglas-Peucker algorithm.
     */
    private fun approximateContour(contour: List<PointF>): List<PointF> {
        if (contour.size < 4) return contour
        
        // Ramer-Douglas-Peucker with epsilon = 2% of contour perimeter
        val perimeter = calculatePerimeter(contour)
        val epsilon = perimeter * 0.02f
        
        return rdp(contour, 0, contour.size - 1, epsilon)
    }

    /**
     * Ramer-Douglas-Peucker recursive implementation.
     */
    private fun rdp(points: List<PointF>, start: Int, end: Int, epsilon: Float): List<PointF> {
        if (end <= start + 1) return listOf(points[start], points[end])
        
        var maxDist = 0f
        var maxIdx = start
        
        val startPt = points[start]
        val endPt = points[end]
        
        for (i in start + 1 until end) {
            val dist = pointLineDistance(points[i], startPt, endPt)
            if (dist > maxDist) {
                maxDist = dist
                maxIdx = i
            }
        }
        
        if (maxDist > epsilon && maxIdx != start && maxIdx != end) {
            val left = rdp(points, start, maxIdx, epsilon)
            val right = rdp(points, maxIdx, end, epsilon)
            return left.dropLast(1) + right
        }
        
        return listOf(startPt, endPt)
    }

    /**
     * Distance from point to line segment.
     */
    private fun pointLineDistance(pt: PointF, lineStart: PointF, lineEnd: PointF): Float {
        val dx = lineEnd.x - lineStart.x
        val dy = lineEnd.y - lineStart.y
        
        if (dx == 0f && dy == 0f) {
            return sqrt((pt.x - lineStart.x).pow(2) + (pt.y - lineStart.y).pow(2))
        }
        
        val t = ((pt.x - lineStart.x) * dx + (pt.y - lineStart.y) * dy) / (dx * dx + dy * dy)
        val clampedT = t.coerceIn(0f, 1f)
        
        val projX = lineStart.x + clampedT * dx
        val projY = lineStart.y + clampedT * dy
        
        return sqrt((pt.x - projX).pow(2) + (pt.y - projY).pow(2))
    }

    /**
     * Calculate perimeter of polygon.
     */
    private fun calculatePerimeter(polygon: List<PointF>): Float {
        var perimeter = 0f
        for (i in 0 until polygon.size) {
            val p1 = polygon[i]
            val p2 = polygon[(i + 1) % polygon.size]
            perimeter += sqrt((p1.x - p2.x).pow(2) + (p1.y - p2.y).pow(2))
        }
        return perimeter
    }

    /**
     * Calculate area of polygon using shoelace formula.
     */
    private fun contourArea(polygon: List<PointF>): Float {
        var area = 0f
        for (i in 0 until polygon.size) {
            val p1 = polygon[i]
            val p2 = polygon[(i + 1) % polygon.size]
            area += p1.x * p2.y - p2.x * p1.y
        }
        return abs(area) / 2f
    }

    /**
     * Order corners as: top-left, top-right, bottom-right, bottom-left.
     */
    private fun orderCorners(corners: List<PointF>): List<PointF> {
        if (corners.size != 4) return corners
        
        // Find center
        val cx = corners.map { it.x }.average()
        val cy = corners.map { it.y }.average()
        
        // Sort by angle from center
        val sorted = corners.sortedBy { atan2(it.y - cy, it.x - cx) }
        
        // Find top-left (minimum x + y)
        var startIdx = 0
        var minSum = Float.MAX_VALUE
        for (i in 0..3) {
            val sum = sorted[i].x + sorted[i].y
            if (sum < minSum) {
                minSum = sum
                startIdx = i
            }
        }
        
        // Rotate to start from top-left
        return (0..3).map { idx -> sorted[(startIdx + idx) % 4] }
    }
}