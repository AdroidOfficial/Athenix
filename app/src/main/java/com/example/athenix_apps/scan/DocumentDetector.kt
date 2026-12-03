package com.example.athenix_apps.scan

import android.graphics.Bitmap
import android.graphics.PointF
import android.util.Log
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.util.ArrayList
import java.util.Comparator

object DocumentDetector {

    private const val TAG = "DocumentDetector"
    private const val MIN_CONTOUR_AREA_RATIO = 0.05
    private const val MAX_CONTOUR_AREA_RATIO = 0.95
    private const val APPROX_POLY_DP_RATIO = 0.02

    // Load OpenCV native library once when this object is first accessed
    private val isOpenCVLoaded = OpenCVLoader.initDebug()

    init {
        if (!isOpenCVLoaded) {
            Log.e(TAG, "OpenCV native library failed to load")
        } else {
            Log.d(TAG, "OpenCV native library loaded successfully")
        }
    }

    data class DetectionResult(
        val croppedBitmap: Bitmap?,
        val corners: Array<PointF>?
    )

    /**
     * Detects document corners in a bitmap using OpenCV edge detection and contour analysis.
     * Returns 4 corners in clockwise order starting from top-left, or null if no document found.
     */
    fun detectDocumentCorners(bitmap: Bitmap): Array<PointF>? {
        val srcMat = Mat()
        Utils.bitmapToMat(bitmap, srcMat)

        val grayMat = Mat()
        val blurredMat = Mat()
        val edgesMat = Mat()
        val morphedMat = Mat()
        val hierarchy = Mat()
        val contours = ArrayList<MatOfPoint>()

        try {
            // Convert to grayscale
            Imgproc.cvtColor(srcMat, grayMat, Imgproc.COLOR_RGBA2GRAY)

            // Apply Gaussian blur to reduce noise
            Imgproc.GaussianBlur(grayMat, blurredMat, Size(5.0, 5.0), 0.0)

            // Auto Canny thresholds using Otsu
            val otsuThresh = Imgproc.threshold(blurredMat, Mat(), 0.0, 255.0, Imgproc.THRESH_OTSU)
            val lowThresh = (0.5 * otsuThresh).coerceIn(20.0, 100.0)
            val highThresh = (otsuThresh * 1.5).coerceIn(100.0, 255.0)
            Imgproc.Canny(blurredMat, edgesMat, lowThresh, highThresh)

            // Morphology close (dilate + erode) to close gaps in edges
            val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0))
            Imgproc.morphologyEx(edgesMat, morphedMat, Imgproc.MORPH_CLOSE, kernel)

            // Find contours
            val contours = ArrayList<MatOfPoint>()
            val hierarchy = Mat()
            Imgproc.findContours(morphedMat, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

            // Find the largest 4-sided contour that could be a document
            val documentContour = findDocumentContour(contours, srcMat.width(), srcMat.height())

            if (documentContour == null) {
                Log.d("DocumentDetector", "No document contour found")
                return null
            }

            // Get the 4 corners of the document
            val corners = getOrderedCorners(documentContour)

            // Scale corners back to original bitmap coordinates (if we downscaled)
            return corners
        } finally {
            // Release all Mats to prevent memory leaks
            srcMat.release()
            grayMat.release()
            blurredMat.release()
            edgesMat.release()
            morphedMat.release()
            hierarchy.release()
            for (contour in contours) {
                contour.release()
            }
        }
    }

    private fun findDocumentContour(contours: ArrayList<MatOfPoint>, imgWidth: Int, imgHeight: Int): MatOfPoint? {
        val imgArea = imgWidth.toDouble() * imgHeight.toDouble()
        var bestContour: MatOfPoint? = null
        var bestArea = 0.0

        for (contour in contours) {
            val area = Imgproc.contourArea(contour)
            val areaRatio = area / imgArea

            // Filter by area ratio
            if (areaRatio < MIN_CONTOUR_AREA_RATIO || areaRatio > MAX_CONTOUR_AREA_RATIO) {
                continue
            }

            // Approximate contour to polygon
            val contourPoints = contour.toArray()
            val contour2f = MatOfPoint2f()
            contour2f.fromArray(*contourPoints)
            
            val perimeter = Imgproc.arcLength(contour2f, true)
            val approx = MatOfPoint2f()
            Imgproc.approxPolyDP(contour2f, approx, APPROX_POLY_DP_RATIO * perimeter, true)

            // Check if it's a quadrilateral (4 corners)
            if (approx.rows() == 4) {
                if (area > bestArea) {
                    bestArea = area
                    // Convert approx MatOfPoint2f to MatOfPoint
                    val points = approx.toArray()
                    val matOfPoint = MatOfPoint()
                    matOfPoint.fromArray(*points)
                    bestContour = matOfPoint
                }
            }
        }

        return bestContour
    }

    private fun getOrderedCorners(contour: MatOfPoint): Array<PointF> {
        val points = contour.toArray()
        val points2f = points.map { PointF(it.x.toFloat(), it.y.toFloat()) }.toTypedArray()

        // Sort points: top-left, top-right, bottom-right, bottom-left
        val centerX = points2f.map { it.x }.average()
        val centerY = points2f.map { it.y }.average()

        return points2f.sortedWith(Comparator { p1, p2 ->
            val angle1 = Math.atan2(p1.y - centerY, p1.x - centerX)
            val angle2 = Math.atan2(p2.y - centerY, p2.x - centerX)
            angle1.compareTo(angle2)
        }).toTypedArray()
    }

    /**
     * Detects document and returns cropped & perspective-corrected bitmap.
     */
    suspend fun scanAndCrop(bitmap: Bitmap): Bitmap? {
        val corners = detectDocumentCorners(bitmap)
        if (corners == null) return null

        return ImageProcessor.flattenDocument(bitmap, corners.toList())
    }

    /**
     * Detects document and returns both cropped bitmap and detected corners.
     */
    suspend fun scanAndCropWithCorners(bitmap: Bitmap): DetectionResult {
        val corners = detectDocumentCorners(bitmap)
        val croppedBitmap = corners?.let { ImageProcessor.flattenDocument(bitmap, it.toList()) }
        return DetectionResult(croppedBitmap, corners)
    }
}