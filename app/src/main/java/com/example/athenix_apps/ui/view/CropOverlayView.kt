package com.example.athenix_apps.ui.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.example.athenix_apps.R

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

    private val handleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = ContextCompat.getColor(context, R.color.ink)
    }

    private var corners: List<PointF> = emptyList()
    private var imageRect: Rect = Rect()
    private var bitmapWidth = 0
    private var bitmapHeight = 0
    private var selectedCorner = -1
    private val handleRadius = 14f // 28dp diameter
    private val touchSlop = 24f // 48dp touch area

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

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (corners.size != 4) return

        // Draw dashed lines connecting corners
        val path = Path()
        path.moveTo(corners[0].x, corners[0].y)
        for (i in 1 until corners.size) {
            path.lineTo(corners[i].x, corners[i].y)
        }
        path.close()
        canvas.drawPath(path, dashedPaint)

        // Draw handles
        for (corner in corners) {
            canvas.drawCircle(corner.x, corner.y, handleRadius, handlePaint)
            canvas.drawCircle(corner.x, corner.y, handleRadius, handleStrokePaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (corners.size != 4) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                selectedCorner = findTouchedCorner(event.x, event.y)
                return selectedCorner != -1
            }
            MotionEvent.ACTION_MOVE -> {
                if (selectedCorner != -1) {
                    val newX = event.x.coerceIn(imageRect.left.toFloat(), imageRect.right.toFloat())
                    val newY = event.y.coerceIn(imageRect.top.toFloat(), imageRect.bottom.toFloat())

                    val updatedCorners = corners.toMutableList()
                    updatedCorners[selectedCorner] = PointF(newX, newY)

                    // Constrain corners to maintain convex quadrilateral
                    constrainCorners(updatedCorners)

                    corners = updatedCorners
                    invalidate()
                    onCornersChanged?.invoke(corners)
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                selectedCorner = -1
            }
        }
        return true
    }

    private fun findTouchedCorner(x: Float, y: Float): Int {
        for (i in corners.indices) {
            val dx = x - corners[i].x
            val dy = y - corners[i].y
            if (dx * dx + dy * dy <= touchSlop * touchSlop) {
                return i
            }
        }
        return -1
    }

    private fun constrainCorners(corners: MutableList<PointF>) {
        // Ensure corners don't go outside image bounds
        for (corner in corners) {
            corner.x = corner.x.coerceIn(imageRect.left.toFloat(), imageRect.right.toFloat())
            corner.y = corner.y.coerceIn(imageRect.top.toFloat(), imageRect.bottom.toFloat())
        }

        // Basic convexity check - ensure corners form a reasonable quadrilateral
        // Order: 0=top-left, 1=top-right, 2=bottom-right, 3=bottom-left
        // Just ensure no crossing edges by clamping positions
        corners[0].x = corners[0].x.coerceAtMost(corners[1].x - 20)
        corners[0].y = corners[0].y.coerceAtMost(corners[3].y - 20)

        corners[1].x = corners[1].x.coerceAtLeast(corners[0].x + 20)
        corners[1].y = corners[1].y.coerceAtMost(corners[2].y - 20)

        corners[2].x = corners[2].x.coerceAtLeast(corners[3].x + 20)
        corners[2].y = corners[2].y.coerceAtLeast(corners[1].y + 20)

        corners[3].x = corners[3].x.coerceAtMost(corners[2].x - 20)
        corners[3].y = corners[3].y.coerceAtLeast(corners[0].y + 20)
    }
}