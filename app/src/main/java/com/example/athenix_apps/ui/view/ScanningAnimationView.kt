package com.example.athenix_apps.ui.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import com.example.athenix_apps.R
import kotlin.math.cos
import kotlin.math.sin

class ScanningAnimationView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = ContextCompat.getColor(context, R.color.fresh_teal)
        strokeCap = Paint.Cap.ROUND
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = ContextCompat.getColor(context, R.color.fresh_teal)
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(20f, 20f), 0f)
    }

    private val scanLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.fresh_teal)
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.fresh_teal)
    }

    private var animationProgress = 0f
    private var cornerAngle = 0f
    private var scanLineY = 0f
    private var scanDirection = 1

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { animation ->
            animationProgress = animation.animatedValue as Float
            cornerAngle = (animationProgress * 360f) % 360f
            
            // Scan line moves up and down
            scanLineY += scanDirection * 8f
            if (scanLineY > width * 0.8f) scanDirection = -1
            else if (scanLineY < width * 0.2f) scanDirection = 1
            
            invalidate()
        }
    }

    init {
        animator.start()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        
        val w = width.toFloat()
        val h = height.toFloat()
        val cx: Float = w / 2f
        val cy: Float = h / 2f
        val rectSize: Float = kotlin.math.min(w, h) * 0.7f
        val half: Float = rectSize / 2f
        val cornerLength: Float = rectSize * 0.15f

        // Draw animated corners (rotating)
        canvas.save()
        canvas.rotate(cornerAngle, cx, cy)
        
        val corners = arrayOf(
            RectF(cx - half, cy - half, cx - half + cornerLength, cy - half + cornerLength), // TL
            RectF(cx + half - cornerLength, cy - half, cx + half, cy - half + cornerLength), // TR
            RectF(cx + half - cornerLength, cy + half - cornerLength, cx + half, cy + half), // BR
            RectF(cx - half, cy + half - cornerLength, cx - half + cornerLength, cy + half)  // BL
        )

        for (corner in corners) {
            // Draw corner brackets
            val path = Path()
            if (corner == corners[0]) { // TL
                path.moveTo(corner.right, corner.top)
                path.lineTo(corner.left, corner.top)
                path.lineTo(corner.left, corner.bottom)
            } else if (corner == corners[1]) { // TR
                path.moveTo(corner.left, corner.top)
                path.lineTo(corner.right, corner.top)
                path.lineTo(corner.right, corner.bottom)
            } else if (corner == corners[2]) { // BR
                path.moveTo(corner.right, corner.bottom)
                path.lineTo(corner.left, corner.bottom)
                path.lineTo(corner.right, corner.top)
            } else { // BL
                path.moveTo(corner.left, corner.bottom)
                path.lineTo(corner.right, corner.bottom)
                path.lineTo(corner.left, corner.top)
            }
            canvas.drawPath(path, cornerPaint)
        }
        
        // Draw connecting lines (dashed)
        val linePath = Path()
        linePath.moveTo(cx - half, cy - half)
        linePath.lineTo(cx + half, cy - half)
        linePath.lineTo(cx + half, cy + half)
        linePath.lineTo(cx - half, cy + half)
        linePath.close()
        canvas.drawPath(linePath, linePaint)
        
        canvas.restore()

        // Draw scanning line
        val scanY = cy - half + scanLineY
        if (scanY >= cy - half && scanY <= cy + half) {
            // Glow effect
            val glowRect = RectF(cx - half - 10, scanY - 15, cx + half + 10, scanY + 15)
            glowPaint.alpha = 60
            canvas.drawRect(glowRect, glowPaint)
            
            // Main scan line
            scanLinePaint.alpha = 255
            canvas.drawLine(cx - half, scanY, cx + half, scanY, scanLinePaint)
        }

        // Draw corner markers (static)
        canvas.save()
        canvas.rotate(-cornerAngle, cx, cy)
        for (corner in corners) {
            // Small dot at each corner
            canvas.drawCircle(corner.centerX(), corner.centerY(), 6f, cornerPaint)
        }
        canvas.restore()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator.cancel()
    }

    fun setProgress(progress: Float) {
        animationProgress = progress
        invalidate()
    }
}