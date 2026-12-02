package com.example.athenix_apps.ui.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.widget.FrameLayout

/** Frame that is always square (height = width) so grid cells look like a gallery. */
class SquareFrameLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val borderPaint = Paint().apply {
        color = 0xFFE2D5BE.toInt() // outline_variant
        style = Paint.Style.STROKE
        strokeWidth = 2f
        isAntiAlias = true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(width, width)
    }

    override fun dispatchDraw(canvas: Canvas) {
        // Draw border BEFORE children so it doesn't cover them
        val rect = android.graphics.RectF(1f, 1f, width - 1f, height - 1f)
        canvas.drawRect(rect, borderPaint)
        super.dispatchDraw(canvas)
    }
}
