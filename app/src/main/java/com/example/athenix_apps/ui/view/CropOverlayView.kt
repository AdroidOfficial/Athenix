package com.example.athenix_apps.ui.view

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.example.athenix_apps.R
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class CropOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val dashedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = ContextCompat.getColor(context, R.color.fresh_teal)
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(10f, 10f), 0f)
    }

    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.fresh_teal)
    }

    private val handlePaintSnapped = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.blue_600)
    }

    private val handleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = ContextCompat.getColor(context, R.color.ink)
    }

    private val snapIndicatorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = ContextCompat.getColor(context, R.color.blue_600)
    }

    // Magnifying glass
    private val loupePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        isAntiAlias = true
    }
    private val loupeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = ContextCompat.getColor(context, R.color.blue_600)
    }
    private val loupeCrosshairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
        color = ContextCompat.getColor(context, R.color.ink)
    }

    private var corners: List<PointF> = emptyList()
    private var imageRect: Rect = Rect()
    private var bitmapWidth = 0
    private var bitmapHeight = 0
    private var selectedCorner = -1
    private val handleRadius = 14f
    private val touchSlop = 24f
    private val snapThreshold = 60f

    // Detected document corners for magnetic snapping
    private var detectedCorners: Array<PointF>? = null

    // Magnifying glass state
    private var showLoupe = false
    private var loupeCenterX = 0f
    private var loupeCenterY = 0f
    private val loupeRadius = 70f
    private val loupeZoom = 2.5f
    private var sourceBitmap: Bitmap? = null

    var onCornersChanged: ((List<PointF>) -> Unit)? = null

    fun setCorners(corners: List<PointF>, imageRect: Rect, bitmapWidth: Int, bitmapHeight: Int) {
        this.corners = corners
        this.imageRect = imageRect
        this.bitmapWidth = bitmapWidth
        this.bitmapHeight = bitmapHeight
        invalidate()
    }

    fun setCorners(corners: List<PointF>) {
        this.corners = corners
        invalidate()
    }

    /** Set detected document corners for magnetic snapping */
    fun setDetectedCorners(detectedCorners: Array<PointF>?) {
        this.detectedCorners = detectedCorners
    }

    /** Set source bitmap for magnifying glass */
    fun setSourceBitmap(bitmap: Bitmap?) {
        this.sourceBitmap = bitmap
    }

    // Corners are stored in bitmap coordinates; the view shows the bitmap
    // scaled into [imageRect], so drawing/touch must map between the two.
    private fun bitmapToView(p: PointF): PointF {
        if (bitmapWidth <= 0 || bitmapHeight <= 0 || imageRect.width() <= 0 || imageRect.height() <= 0) return p
        return PointF(
            imageRect.left + p.x / bitmapWidth * imageRect.width(),
            imageRect.top + p.y / bitmapHeight * imageRect.height()
        )
    }

    private fun viewToBitmap(x: Float, y: Float): PointF {
        if (bitmapWidth <= 0 || bitmapHeight <= 0 || imageRect.width() <= 0 || imageRect.height() <= 0) {
            return PointF(x, y)
        }
        return PointF(
            (x - imageRect.left) / imageRect.width() * bitmapWidth,
            (y - imageRect.top) / imageRect.height() * bitmapHeight
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (corners.size != 4) return

        val viewCorners = corners.map { bitmapToView(it) }

        // Draw dashed lines connecting corners
        val path = Path()
        path.moveTo(viewCorners[0].x, viewCorners[0].y)
        for (i in 1 until viewCorners.size) {
            path.lineTo(viewCorners[i].x, viewCorners[i].y)
        }
        path.close()
        canvas.drawPath(path, dashedPaint)

        // Draw handles
        for (i in corners.indices) {
            val corner = viewCorners[i]
            val isSnapped = isCornerSnapped(i)
            
            // Draw snap indicator ring when snapped
            if (isSnapped) {
                canvas.drawCircle(corner.x, corner.y, handleRadius + 8, snapIndicatorPaint)
            }
            
            // Draw handle
            val paint = if (isSnapped) handlePaintSnapped else handlePaint
            canvas.drawCircle(corner.x, corner.y, handleRadius, paint)
            canvas.drawCircle(corner.x, corner.y, handleRadius, handleStrokePaint)
        }

        // Draw magnifying glass (loupe)
        if (showLoupe && sourceBitmap != null) {
            drawLoupe(canvas)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (corners.size != 4) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                selectedCorner = findTouchedCorner(event.x, event.y)
                if (selectedCorner != -1) {
                    // Show magnifying glass when dragging
                    showLoupe = true
                    loupeCenterX = event.x
                    loupeCenterY = event.y - loupeRadius - 40 // Position above finger
                    invalidate()
                    return true
                }
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (selectedCorner != -1) {
                    val bitmapPoint = viewToBitmap(event.x, event.y)
                    val maxX = if (bitmapWidth > 0) bitmapWidth.toFloat() else imageRect.right.toFloat()
                    val maxY = if (bitmapHeight > 0) bitmapHeight.toFloat() else imageRect.bottom.toFloat()
                    val newX = bitmapPoint.x.coerceIn(0f, maxX)
                    val newY = bitmapPoint.y.coerceIn(0f, maxY)

                    // Update loupe position
                    loupeCenterX = event.x
                    loupeCenterY = event.y - loupeRadius - 40

                    // Check for magnetic snapping to detected corners
                    val snapped = trySnapToDetectedCorner(selectedCorner, newX, newY)
                    
                    val finalPoint = if (snapped) {
                        val detectedIndex = findNearestDetectedCorner(newX, newY)
                        if (detectedIndex != -1) {
                            val detected = detectedCorners!![detectedIndex]
                            PointF(detected.x, detected.y)
                        } else {
                            PointF(newX, newY)
                        }
                    } else {
                        PointF(newX, newY)
                    }

                    val updatedCorners = corners.toMutableList()
                    updatedCorners[selectedCorner] = finalPoint

                    constrainCorners(updatedCorners)

                    corners = updatedCorners
                    invalidate()
                    onCornersChanged?.invoke(corners)
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                selectedCorner = -1
                showLoupe = false
                invalidate()
            }
        }
        return true
    }

    private fun findTouchedCorner(x: Float, y: Float): Int {
        for (i in corners.indices) {
            val viewCorner = bitmapToView(corners[i])
            val dx = x - viewCorner.x
            val dy = y - viewCorner.y
            if (dx * dx + dy * dy <= touchSlop * touchSlop) {
                return i
            }
        }
        return -1
    }

    private fun isCornerSnapped(cornerIndex: Int): Boolean {
        detectedCorners?.let { detected ->
            val corner = corners[cornerIndex]
            for (detectedCorner in detected) {
                val dx = corner.x - detectedCorner.x
                val dy = corner.y - detectedCorner.y
                val distance = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                if (distance <= snapThreshold) {
                    return true
                }
            }
        }
        return false
    }

    private fun trySnapToDetectedCorner(cornerIndex: Int, x: Float, y: Float): Boolean {
        detectedCorners?.let { detected ->
            for (i in detected.indices) {
                val dx = x - detected[i].x
                val dy = y - detected[i].y
                val distance = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                
                if (distance <= snapThreshold) {
                    return true
                }
            }
        }
        return false
    }

    private fun findNearestDetectedCorner(x: Float, y: Float): Int {
        detectedCorners?.let { detected ->
            var nearestIndex = -1
            var minDistance = Float.MAX_VALUE
            
            for (i in detected.indices) {
                val dx = x - detected[i].x
                val dy = y - detected[i].y
                val distance = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                
                if (distance <= snapThreshold && distance < minDistance) {
                    minDistance = distance
                    nearestIndex = i
                }
            }
            return nearestIndex
        }
        return -1
    }

    private fun constrainCorners(corners: MutableList<PointF>) {
        // Corners live in bitmap space; clamp to bitmap bounds.
        val maxX = if (bitmapWidth > 0) bitmapWidth.toFloat() else imageRect.right.toFloat()
        val maxY = if (bitmapHeight > 0) bitmapHeight.toFloat() else imageRect.bottom.toFloat()
        for (corner in corners) {
            corner.x = corner.x.coerceIn(0f, maxX)
            corner.y = corner.y.coerceIn(0f, maxY)
        }

        corners[0].x = corners[0].x.coerceAtMost(corners[1].x - 20)
        corners[0].y = corners[0].y.coerceAtMost(corners[3].y - 20)

        corners[1].x = corners[1].x.coerceAtLeast(corners[0].x + 20)
        corners[1].y = corners[1].y.coerceAtMost(corners[2].y - 20)

        corners[2].x = corners[2].x.coerceAtLeast(corners[3].x + 20)
        corners[2].y = corners[2].y.coerceAtLeast(corners[1].y + 20)

        corners[3].x = corners[3].x.coerceAtMost(corners[2].x - 20)
        corners[3].y = corners[3].y.coerceAtLeast(corners[0].y + 20)
    }

    /** Draw magnifying glass (loupe) */
    private fun drawLoupe(canvas: Canvas) {
        val bitmap = sourceBitmap!!
        val bitmapRect = Rect(0, 0, bitmap.width, bitmap.height)
        
        // Calculate source rect in bitmap coordinates
        val scaleX = bitmap.width.toFloat() / imageRect.width()
        val scaleY = bitmap.height.toFloat() / imageRect.height()
        
        val srcLeft = (loupeCenterX - imageRect.left) * scaleX - loupeRadius / loupeZoom * scaleX
        val srcTop = (loupeCenterY - imageRect.top) * scaleY - loupeRadius / loupeZoom * scaleY
        val srcRight = srcLeft + loupeRadius * 2 / loupeZoom * scaleX
        val srcBottom = srcTop + loupeRadius * 2 / loupeZoom * scaleY
        
        val srcRect = Rect(
            max(0, srcLeft.toInt()),
            max(0, srcTop.toInt()),
            min(bitmap.width, srcRight.toInt()),
            min(bitmap.height, srcBottom.toInt())
        )
        
        val dstRect = RectF(
            loupeCenterX - loupeRadius,
            loupeCenterY - loupeRadius,
            loupeCenterX + loupeRadius,
            loupeCenterY + loupeRadius
        )
        
        // Save canvas state
        canvas.save()
        
        // Clip to circle
        canvas.clipPath(Path().apply { addCircle(loupeCenterX, loupeCenterY, loupeRadius, Path.Direction.CW) })
        
        // Draw zoomed bitmap
        canvas.drawBitmap(bitmap, srcRect, dstRect as RectF, loupePaint)
        
        // Draw loupe border
        canvas.drawCircle(loupeCenterX, loupeCenterY, loupeRadius, loupeBorderPaint)
        
        // Draw crosshair
        canvas.drawLine(
            loupeCenterX - loupeRadius * 0.3f, loupeCenterY,
            loupeCenterX + loupeRadius * 0.3f, loupeCenterY,
            loupeCrosshairPaint
        )
        canvas.drawLine(
            loupeCenterX, loupeCenterY - loupeRadius * 0.3f,
            loupeCenterX, loupeCenterY + loupeRadius * 0.3f,
            loupeCrosshairPaint
        )
        
        canvas.restore()
    }
}