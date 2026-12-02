package com.example.athenix_apps.ui.view

import android.content.Context
import android.content.res.TypedArray
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.example.athenix_apps.R

class StepIndicatorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // All sizes are dp/sp converted to px (raw px was tiny on high-density screens)
    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        textSize = 14f * scaledDensity
        isFakeBoldText = false
        textAlign = Paint.Align.CENTER
    }

    private var currentStep = 1
    private val segmentHeight = 6f * density
    private val segmentCornerRadius = 3f * density
    private val gap = 8f * density
    private var text = "Langkah 1 dari 3"

    init {
        attrs?.let { a ->
            context.obtainStyledAttributes(a, R.styleable.StepIndicatorView).use { ta ->
                currentStep = ta.getInteger(R.styleable.StepIndicatorView_current, 1)
            }
        }
        updateText()
    }

    fun setCurrent(current: Int) {
        currentStep = current.coerceIn(1, 3)
        updateText()
        invalidate()
    }

    private fun updateText() {
        text = "Langkah $currentStep dari 3"
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredHeight = (segmentHeight * 3).toInt() + (gap * 2).toInt() + (textPaint.textSize + 8).toInt()
        val heightMode = MeasureSpec.getMode(heightMeasureSpec)
        val heightSize = MeasureSpec.getSize(heightMeasureSpec)

        val height = when (heightMode) {
            MeasureSpec.EXACTLY -> heightSize
            MeasureSpec.AT_MOST -> Math.min(desiredHeight, heightSize)
            else -> desiredHeight
        }

        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), height)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val width = measuredWidth.toFloat()
        val height = measuredHeight.toFloat()

        val segmentWidth = (width - gap * 2) / 3
        val startY = (height - (segmentHeight * 3 + gap * 2 + textPaint.textSize + 8)) / 2
        var y = startY

        // Draw text
        paint.color = ContextCompat.getColor(context, R.color.ink)
        canvas.drawText(text, width / 2, y + textPaint.textSize, textPaint)
        y += textPaint.textSize + 8

        // Draw 3 segments
        for (i in 1..3) {
            val x = gap + (i - 1) * (segmentWidth + gap)
            val rect = RectF(x, y, x + segmentWidth, y + segmentHeight)

            if (i < currentStep) {
                // Done - teal
                paint.color = ContextCompat.getColor(context, R.color.fresh_teal)
            } else if (i == currentStep) {
                // Current - teal
                paint.color = ContextCompat.getColor(context, R.color.fresh_teal)
            } else {
                // Upcoming - outline_variant
                paint.color = ContextCompat.getColor(context, R.color.outline_variant)
            }

            canvas.drawRoundRect(rect, segmentCornerRadius, segmentCornerRadius, paint)
        }
    }
}