package com.example.athenix_apps.ui.view

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.TypedArray
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.view.ViewCompat
import com.example.athenix_apps.R

class ScanLineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = context.getColor(R.color.coral)
    }

    private val path = Path()
    private val lineHeight = 3f
    private val cornerRadius = lineHeight / 2

    private var animator: ValueAnimator? = null
    private var animate = false
    private var currentProgress = 0f
    private var parentHeight = 0f

    init {
        attrs?.let { a ->
            val ta = context.obtainStyledAttributes(a, R.styleable.ScanLineView)
            try {
                animate = ta.getBoolean(R.styleable.ScanLineView_animate, false)
            } finally {
                ta.recycle()
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        parentHeight = measuredHeight.toFloat()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val width = measuredWidth.toFloat()
        val lineWidth = width * 0.8f
        val startX = (width - lineWidth) / 2

        path.reset()
        val rect = RectF(
            startX,
            currentProgress * parentHeight,
            startX + lineWidth,
            currentProgress * parentHeight + lineHeight
        )
        path.addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)

        canvas.drawPath(path, paint)
    }

    fun setAnimate(animate: Boolean) {
        this.animate = animate
        if (animate) {
            startAnimation()
        } else {
            stopAnimation()
            currentProgress = 0f
            invalidate()
        }
    }

    private fun startAnimation() {
        stopAnimation()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1800
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener { animation ->
                currentProgress = animation.animatedValue as Float
                invalidate()
            }
        }.also { it.start() }
    }

    private fun stopAnimation() {
        animator?.cancel()
        animator = null
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopAnimation()
    }

    companion object {
        @JvmStatic
        fun shouldAnimate(context: Context): Boolean {
            return android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0
        }
    }
}