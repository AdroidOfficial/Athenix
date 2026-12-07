package com.example.athenix_apps.ui.view

import android.content.Context
import android.content.res.TypedArray
import android.graphics.Canvas
import android.graphics.Paint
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

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        textSize = 15f * scaledDensity
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }

    private var currentStep = 1
    private val verticalPadding = 8f * density
    private var text = "1/3"

    private val textHeight: Float
        get() = textPaint.fontMetrics.descent - textPaint.fontMetrics.ascent

    private val contentHeight: Float
        get() = verticalPadding * 2 + textHeight

    init {
        attrs?.let { a ->
            val ta = context.obtainStyledAttributes(a, R.styleable.StepIndicatorView)
            try {
                currentStep = ta.getInteger(R.styleable.StepIndicatorView_current, 1)
            } finally {
                ta.recycle()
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
        text = "$currentStep/3"
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredHeight = contentHeight.toInt()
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

        // Center the whole block vertically if the view got extra height.
        val top = (height - contentHeight) / 2

        // Number only (e.g. "2/3"), centered — no progress bars.
        val baseline = top + verticalPadding - textPaint.fontMetrics.ascent
        textPaint.color = ContextCompat.getColor(context, R.color.ink)
        canvas.drawText(text, width / 2, baseline, textPaint)
    }
}